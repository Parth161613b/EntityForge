package com.eventforge.persistence;

import com.eventforge.util.EventForgeLogger;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * Manages SQLite database backups using VACUUM INTO.
 * <p>
 * Backup operations run on a dedicated single-thread executor to avoid
 * blocking the server thread and to prevent concurrent backup conflicts.
 * <p>
 * Uses SQLite's {@code VACUUM INTO} command which creates a consistent,
 * point-in-time copy of the database to a separate file.
 */
public class DatabaseBackupManager implements AutoCloseable {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final DatabaseManager databaseManager;
    private final DatabaseExecutor databaseExecutor;
    private final EventForgeLogger logger;
    private final Path backupDirectory;
    private final int retentionCount;
    private final ExecutorService backupExecutor;
    private final AtomicBoolean maintenanceMode = new AtomicBoolean(false);

    public DatabaseBackupManager(DatabaseManager databaseManager,
                                 DatabaseExecutor databaseExecutor,
                                 EventForgeLogger logger,
                                 Path backupDirectory,
                                 int retentionCount) {
        this.databaseManager = databaseManager;
        this.databaseExecutor = databaseExecutor;
        this.logger = logger;
        this.backupDirectory = backupDirectory;
        this.retentionCount = Math.max(1, retentionCount);

        try {
            Files.createDirectories(backupDirectory);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Failed to create backup directory: " + backupDirectory, ex);
        }

        this.backupExecutor = Executors.newSingleThreadExecutor(
                r -> new Thread(r, "eventforge-db-backup-" + r.hashCode()));

        if (logger != null) {
            logger.info("Database backup manager initialized (directory=" + backupDirectory
                    + ", retention=" + retentionCount + ")");
        }
    }

    /**
     * Creates a timestamped backup of the database using {@code VACUUM INTO}.
     * <p>
     * The backup runs asynchronously on the backup executor.
     * Database reads and writes may continue during backup creation;
     * {@code VACUUM INTO} reads the current committed state of the database
     * file and produces a consistent point-in-time copy.
     *
     * @return completable future that completes when the backup is finished
     */
    public CompletableFuture<BackupResult> createBackup() {
        return CompletableFuture.supplyAsync(() -> {
            String timestamp = Instant.now().atZone(ZoneId.systemDefault())
                    .format(TIMESTAMP_FORMAT);
            Path backupFile = backupDirectory.resolve(
                    "eventforge-backup-" + timestamp + ".db");

            Connection conn = null;
            boolean closeConn = false;
            try {
                conn = databaseManager.createFreshConnection();
                closeConn = true;

                try (Statement stmt = conn.createStatement()) {
                    String sql = "VACUUM INTO '" + backupFile.toString().replace("'", "''") + "'";
                    stmt.execute(sql);
                }

                // Verify the backup file was created and is non-empty
                if (!Files.exists(backupFile) || Files.size(backupFile) == 0) {
                    throw new IOException("Backup file was not created or is empty: " + backupFile);
                }

                enforceRetention();

                if (logger != null) {
                    logger.info("Database backup created: " + backupFile
                            + " (" + Files.size(backupFile) + " bytes)");
                }
                return new BackupResult(true, backupFile, null);

            } catch (Exception ex) {
                if (logger != null) {
                    logger.log(Level.SEVERE, "Database backup failed", ex);
                }
                try {
                    Files.deleteIfExists(backupFile);
                } catch (IOException ignored) {
                }
                return new BackupResult(false, backupFile, ex);
            } finally {
                if (conn != null && closeConn) {
                    try {
                        conn.close();
                    } catch (SQLException ignored) {
                    }
                }
            }
        }, backupExecutor);
    }
    public void restoreFromBackup(Path backupFile) throws IOException, SQLException {
        if (!Files.exists(backupFile)) {
            throw new IOException("Backup file not found: " + backupFile);
        }
        if (!Files.isReadable(backupFile)) {
            throw new IOException("Backup file is not readable: " + backupFile);
        }

        // Enter maintenance mode to prevent new database operations during restore
        if (!maintenanceMode.compareAndSet(false, true)) {
            throw new IOException("Database is already in maintenance mode");
        }

        try {
            // Shut down the database executor first to stop all in-flight operations
            databaseExecutor.close();

            String dbUrl = databaseManager.getJdbcUrl();
            Path liveDbFile = new File(dbUrl.substring("jdbc:sqlite:".length())).toPath();
            Path bakFile = liveDbFile.resolveSibling(liveDbFile.getFileName() + ".bak");
            Path tempFile = liveDbFile.resolveSibling(liveDbFile.getFileName() + ".tmp");

            // Close the database manager connection. Per-operation connections from
            // DatabaseExecutor are already closed by executor.close().
            databaseManager.close();

            // Step 1: Copy backup to temp file beside active database
            Files.deleteIfExists(tempFile);
            Files.copy(backupFile, tempFile, StandardCopyOption.REPLACE_EXISTING);

            // Step 2: Validate temp database with SQLite integrity check
            try {
                Connection validationConn = DriverManager.getConnection(
                        "jdbc:sqlite:" + tempFile.toAbsolutePath());
                try {
                    try (Statement stmt = validationConn.createStatement()) {
                        stmt.execute("PRAGMA integrity_check");
                    }
                } finally {
                    validationConn.close();
                }
            } catch (SQLException ex) {
                Files.deleteIfExists(tempFile);
                throw new IOException("Backup validation failed (integrity check): " + ex.getMessage(), ex);
            }

            // Step 3: Preserve original database as .bak
            if (Files.exists(liveDbFile)) {
                Files.deleteIfExists(bakFile);
                Files.move(liveDbFile, bakFile, StandardCopyOption.REPLACE_EXISTING);
            }

            // Step 4: Replace active database with validated temp file
            try {
                Files.move(tempFile, liveDbFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                try {
                    Files.deleteIfExists(liveDbFile);
                    if (Files.exists(bakFile)) {
                        Files.move(bakFile, liveDbFile, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException restoreEx) {
                    throw new IOException(
                            "Database replacement failed and original could not be restored: "
                                    + ex.getMessage() + "; restore error: " + restoreEx.getMessage(),
                            ex);
                }
                throw new IOException("Database replacement failed: " + ex.getMessage(), ex);
            }

            // Step 5: Clean up WAL/SHM sidecar files
            Path walFile = liveDbFile.resolveSibling(liveDbFile.getFileName() + "-wal");
            Path shmFile = liveDbFile.resolveSibling(liveDbFile.getFileName() + "-shm");
            Files.deleteIfExists(walFile);
            Files.deleteIfExists(shmFile);

            // Step 6: Remove .bak only after successful replacement
            Files.deleteIfExists(bakFile);

            if (logger != null) {
                logger.info("Database restored from backup: " + backupFile);
            }

        } finally {
            maintenanceMode.set(false);
        }
    }

    /**
     * Checks whether the database is currently in maintenance mode
     * (a backup or restore operation is in progress).
     */
    public boolean isMaintenanceMode() {
        return maintenanceMode.get();
    }

    /**
     * Lists all available backup files, sorted by name (newest first).
     * Backup filenames contain timestamps so name sorting is equivalent to
     * time sorting.
     */
    public List<Path> listBackups() {
        List<Path> backups = new ArrayList<>();
        try {
            File dir = backupDirectory.toFile();
            if (!dir.exists() || !dir.isDirectory()) {
                return backups;
            }
            File[] files = dir.listFiles(
                    (d, name) -> name.startsWith("eventforge-backup-") && name.endsWith(".db"));
            if (files != null) {
                for (File f : files) {
                    backups.add(f.toPath());
                }
            }
            // Sort by filename (embedded timestamp) newest first
            backups.sort((a, b) -> b.getFileName().compareTo(a.getFileName()));
        } catch (Exception ex) {
            if (logger != null) {
                logger.log(Level.WARNING, "Failed to list backups", ex);
            }
        }
        return backups;
    }

    /**
     * Deletes a specific backup file.
     */
    public boolean deleteBackup(Path backupFile) throws IOException {
        return Files.deleteIfExists(backupFile);
    }

    private void enforceRetention() {
        List<Path> backups = listBackups();
        while (backups.size() > retentionCount) {
            Path oldest = backups.remove(backups.size() - 1);
            try {
                Files.deleteIfExists(oldest);
                if (logger != null) {
                    logger.info("Deleted expired backup: " + oldest);
                }
            } catch (IOException ex) {
                if (logger != null) {
                    logger.log(Level.WARNING, "Failed to delete expired backup: " + oldest, ex);
                }
            }
        }
    }

    @Override
    public void close() {
        backupExecutor.shutdown();
        try {
            if (!backupExecutor.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                backupExecutor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            backupExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Result of a backup operation.
     */
    public record BackupResult(boolean success, Path backupFile, Throwable error) {
        public boolean isSuccessful() {
            return success;
        }
    }
}