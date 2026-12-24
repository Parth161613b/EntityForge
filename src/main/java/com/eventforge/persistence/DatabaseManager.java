package com.eventforge.persistence;

import org.bukkit.plugin.java.JavaPlugin;
import com.eventforge.util.EventForgeLogger;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;

/**
 * Manages SQLite database connections for EventForge.
 * <p>
 * Provides connection lifecycle management including initialization,
 * schema migration, and graceful shutdown. All database access is
 * expected to occur through DatabaseExecutor, never directly on
 * the server thread.
 */
public class DatabaseManager implements AutoCloseable {

    private final JavaPlugin plugin;
    private final DatabaseConfig config;
    private final EventForgeLogger logger;
    private volatile Connection connection;

    public DatabaseManager(JavaPlugin plugin, DatabaseConfig config, EventForgeLogger logger) {
        this.plugin = plugin;
        this.config = config;
        this.logger = logger;
    }

    /**
     * Initializes the database: creates the data directory, loads the
     * SQLite JDBC driver, opens a connection, and runs migrations.
     */
    public void initialize() throws SQLException {
        // Ensure data directory exists
        File dbFile = new File(config.databasePath());
        File parentDir = dbFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }

        // Load SQLite JDBC driver
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new SQLException("SQLite JDBC driver not found: " + ex.getMessage(), ex);
        }

        // Open connection
        String url = "jdbc:sqlite:" + config.databasePath();
        connection = DriverManager.getConnection(url);
        connection.setAutoCommit(true);

        logger.info("SQLite database opened: " + config.databasePath());

        // Run migrations
        DatabaseMigrator migrator = new DatabaseMigrator(this, logger);
        migrator.migrate();
    }

    /**
     * Returns the active database connection.
     */
    public Connection getConnection() {
        return connection;
    }

    public Connection createFreshConnection() throws SQLException {
        return DriverManager.getConnection(getJdbcUrl());
    }

    /**
     * Returns the JDBC URL for the database.
     */
    public String getJdbcUrl() {
        return "jdbc:sqlite:" + config.databasePath();
    }

    @Override
    public void close() {
        if (connection != null) {
            try {
                connection.close();
                logger.info("SQLite database closed");
            } catch (SQLException ex) {
                logger.log(Level.WARNING, "Error closing database connection", ex);
            } finally {
                connection = null;
            }
        }
    }
}