package com.eventforge.persistence;

/**
 * Configuration for the SQLite database.
 */
public record DatabaseConfig(
        String databasePath,
        int connectionTimeoutSeconds,
        int maxConnections
) {

    public static final String DEFAULT_DATABASE_PATH = "plugins/EventForge/data/eventforge.db";
    public static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 30;
    public static final int DEFAULT_MAX_CONNECTIONS = 5;

    public DatabaseConfig {
        databasePath = databasePath != null ? databasePath : DEFAULT_DATABASE_PATH;
        connectionTimeoutSeconds = connectionTimeoutSeconds > 0 ? connectionTimeoutSeconds : DEFAULT_CONNECTION_TIMEOUT_SECONDS;
        maxConnections = maxConnections > 0 ? maxConnections : DEFAULT_MAX_CONNECTIONS;
    }

    public static DatabaseConfig defaults() {
        return new DatabaseConfig(
                DEFAULT_DATABASE_PATH,
                DEFAULT_CONNECTION_TIMEOUT_SECONDS,
                DEFAULT_MAX_CONNECTIONS
        );
    }
}