package com.eventforge.persistence;

import com.eventforge.util.EventForgeLogger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;

public class DatabaseMigrator {

    private static final int CURRENT_SCHEMA_VERSION = 3;
    private static final String META_TABLE = "schema_meta";
    private static final String VERSION_KEY = "schema_version";

    private final DatabaseManager databaseManager;
    private final EventForgeLogger logger;

    public DatabaseMigrator(DatabaseManager databaseManager, EventForgeLogger logger) {
        this.databaseManager = databaseManager;
        this.logger = logger;
    }

    public void migrate() throws SQLException {
        Connection conn = databaseManager.getConnection();
        createMetaTable(conn);
        int currentVersion = getSchemaVersion(conn);
        logInfo("Current schema version: " + currentVersion + ", target: " + CURRENT_SCHEMA_VERSION);
        if (currentVersion >= CURRENT_SCHEMA_VERSION) {
            logInfo("Schema is up to date");
            return;
        }
        try {
            conn.setAutoCommit(false);
            if (currentVersion < 1) {
                applyMigration001(conn);
                setSchemaVersion(conn, 1);
            }
            if (currentVersion < 2) {
                applyMigration002(conn);
                setSchemaVersion(conn, 2);
            }
            if (currentVersion < 3) {
                applyMigration003(conn);
                setSchemaVersion(conn, 3);
            }
            conn.commit();
            logInfo("Schema migrated to version " + CURRENT_SCHEMA_VERSION);
        } catch (SQLException ex) {
            conn.rollback();
            logSevere("Migration failed, rolled back", ex);
            throw ex;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    private void createMetaTable(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE IF NOT EXISTS " + META_TABLE + " (key TEXT PRIMARY KEY, value TEXT NOT NULL)")) {
            stmt.executeUpdate();
        }
    }

    private int getSchemaVersion(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT value FROM " + META_TABLE + " WHERE key = ?")) {
            stmt.setString(1, VERSION_KEY);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt("value");
            }
        }
        return 0;
    }

    private void setSchemaVersion(Connection conn, int version) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "INSERT OR REPLACE INTO " + META_TABLE + " (key, value) VALUES (?, ?)")) {
            stmt.setString(1, VERSION_KEY);
            stmt.setString(2, Integer.toString(version));
            stmt.executeUpdate();
        }
    }

    private void logInfo(String message) {
        if (logger != null) logger.info(message);
    }

    private void logSevere(String message, Throwable ex) {
        if (logger != null) logger.log(Level.SEVERE, message, ex);
    }

    private void applyMigration001(Connection conn) throws SQLException {
        createEventSessionsTable(conn);
        createPlayerSnapshotsTable(conn);
        createSessionParticipantsTable(conn);
        createPendingRestorationsTable(conn);
        createIndexes(conn);
        logInfo("Applied migration 001: initial schema");
    }

    private void applyMigration002(Connection conn) throws SQLException {
        // Add updated_at, failure_category, failure_details columns to pending_restorations
        try (PreparedStatement stmt = conn.prepareStatement(
                "ALTER TABLE pending_restorations ADD COLUMN updated_at INTEGER")) {
            stmt.executeUpdate();
        } catch (SQLException ex) {
            // Column may already exist
            if (ex.getMessage() != null && ex.getMessage().contains("duplicate column")) {
                logInfo("Column updated_at already exists in pending_restorations");
            } else {
                throw ex;
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "ALTER TABLE pending_restorations ADD COLUMN failure_category TEXT")) {
            stmt.executeUpdate();
        } catch (SQLException ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("duplicate column")) {
                logInfo("Column failure_category already exists in pending_restorations");
            } else {
                throw ex;
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "ALTER TABLE pending_restorations ADD COLUMN failure_details TEXT")) {
            stmt.executeUpdate();
        } catch (SQLException ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("duplicate column")) {
                logInfo("Column failure_details already exists in pending_restorations");
            } else {
                throw ex;
            }
        }
        logInfo("Applied migration 002: pending_restorations enhancements");
    }

    private void applyMigration003(Connection conn) throws SQLException {
        // Change PRIMARY KEY from player_uuid to composite (player_uuid, session_id)
        // SQLite does not support ALTER TABLE to modify constraints, so we rebuild the table
        // Transaction is managed by migrate() caller

        // Create new table with composite primary key
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE pending_restorations_new (" +
                        "player_uuid TEXT NOT NULL," +
                        "session_id TEXT NOT NULL," +
                        "snapshot_id TEXT NOT NULL," +
                        "status TEXT NOT NULL DEFAULT 'PENDING'," +
                        "created_at INTEGER NOT NULL," +
                        "updated_at INTEGER," +
                        "failure_category TEXT," +
                        "failure_details TEXT," +
                        "PRIMARY KEY (player_uuid, session_id)," +
                        "FOREIGN KEY (snapshot_id) REFERENCES player_snapshots(snapshot_id)" +
                        ")")) {
            stmt.executeUpdate();
        }

        // Copy existing data (INSERT OR IGNORE to handle any duplicates from old PK)
        try (PreparedStatement stmt = conn.prepareStatement(
                "INSERT OR IGNORE INTO pending_restorations_new " +
                        "(player_uuid, session_id, snapshot_id, status, created_at, updated_at, failure_category, failure_details) " +
                        "SELECT player_uuid, session_id, snapshot_id, status, created_at, updated_at, failure_category, failure_details " +
                        "FROM pending_restorations")) {
            stmt.executeUpdate();
        }

        // Drop old table and rename
        try (PreparedStatement stmt = conn.prepareStatement("DROP TABLE pending_restorations")) {
            stmt.executeUpdate();
        }
        try (PreparedStatement stmt = conn.prepareStatement("ALTER TABLE pending_restorations_new RENAME TO pending_restorations")) {
            stmt.executeUpdate();
        }

        // Recreate index on player_uuid for lookups by player
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE INDEX IF NOT EXISTS idx_pending_restorations_player " +
                        "ON pending_restorations(player_uuid)")) {
            stmt.executeUpdate();
        }

        logInfo("Applied migration 003: pending_restorations composite primary key");
    }

    private void createEventSessionsTable(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE IF NOT EXISTS event_sessions (" +
                        "session_id TEXT PRIMARY KEY," +
                        "blueprint_id TEXT NOT NULL," +
                        "arena_id TEXT NOT NULL," +
                        "state TEXT NOT NULL," +
                        "created_at INTEGER NOT NULL," +
                        "updated_at INTEGER NOT NULL," +
                        "failure_reason TEXT" +
                        ")")) {
            stmt.executeUpdate();
        }
    }

    private void createPlayerSnapshotsTable(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE IF NOT EXISTS player_snapshots (" +
                        "snapshot_id TEXT PRIMARY KEY," +
                        "session_id TEXT NOT NULL," +
                        "player_uuid TEXT NOT NULL," +
                        "snapshot_version INTEGER NOT NULL," +
                        "snapshot_payload BLOB NOT NULL," +
                        "created_at INTEGER NOT NULL," +
                        "updated_at INTEGER NOT NULL," +
                        "restoration_status TEXT NOT NULL DEFAULT 'CAPTURED'," +
                        "FOREIGN KEY (session_id) REFERENCES event_sessions(session_id)" +
                        ")")) {
            stmt.executeUpdate();
        }
    }

    private void createSessionParticipantsTable(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE IF NOT EXISTS session_participants (" +
                        "session_id TEXT NOT NULL," +
                        "player_uuid TEXT NOT NULL," +
                        "team_id TEXT," +
                        "original_world_uuid TEXT," +
                        "original_location_data TEXT," +
                        "restoration_status TEXT NOT NULL DEFAULT 'CAPTURED'," +
                        "PRIMARY KEY (session_id, player_uuid)," +
                        "FOREIGN KEY (session_id) REFERENCES event_sessions(session_id)" +
                        ")")) {
            stmt.executeUpdate();
        }
    }

    private void createPendingRestorationsTable(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE TABLE IF NOT EXISTS pending_restorations (" +
                        "player_uuid TEXT PRIMARY KEY," +
                        "session_id TEXT NOT NULL," +
                        "snapshot_id TEXT NOT NULL," +
                        "status TEXT NOT NULL DEFAULT 'PENDING'," +
                        "created_at INTEGER NOT NULL," +
                        "FOREIGN KEY (snapshot_id) REFERENCES player_snapshots(snapshot_id)" +
                        ")")) {
            stmt.executeUpdate();
        }
    }

    private void createIndexes(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE INDEX IF NOT EXISTS idx_player_snapshots_session " +
                        "ON player_snapshots(session_id)")) {
            stmt.executeUpdate();
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE INDEX IF NOT EXISTS idx_player_snapshots_player " +
                        "ON player_snapshots(player_uuid)")) {
            stmt.executeUpdate();
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE INDEX IF NOT EXISTS idx_session_participants_player " +
                        "ON session_participants(player_uuid)")) {
            stmt.executeUpdate();
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "CREATE INDEX IF NOT EXISTS idx_pending_restorations_player " +
                        "ON pending_restorations(player_uuid)")) {
            stmt.executeUpdate();
        }
    }
}