package com.eventforge.util;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Structured logging wrapper for EventForge.
 * <p>
 * Prefixes all log messages with the plugin name and provides
 * consistent log levels across the plugin.
 */
public class EventForgeLogger {

    private static final String PLUGIN_PREFIX = "[EventForge] ";
    private final Logger logger;
    private boolean debugEnabled;

    public EventForgeLogger(JavaPlugin plugin) {
        this.logger = plugin.getLogger();
        this.debugEnabled = false; // will be updated when config is loaded
    }

    public EventForgeLogger(JavaPlugin plugin, boolean debugEnabled) {
        this.logger = plugin.getLogger();
        this.debugEnabled = debugEnabled;
    }

    /**
     * Creates a logger backed by a raw {@link java.util.logging.Logger}.
     * Used primarily for unit tests where a {@link JavaPlugin} is not available.
     */
    public EventForgeLogger(java.util.logging.Logger logger) {
        this.logger = logger;
        this.debugEnabled = false;
    }

    public void setDebugEnabled(boolean debugEnabled) {
        this.debugEnabled = debugEnabled;
    }

    public void info(String message) {
        logger.info(PLUGIN_PREFIX + message);
    }

    public void warning(String message) {
        logger.warning(PLUGIN_PREFIX + message);
    }

    public void severe(String message) {
        logger.severe(PLUGIN_PREFIX + message);
    }

    public void fine(String message) {
        if (debugEnabled) {
            logger.fine(PLUGIN_PREFIX + message);
        }
    }

    public void log(Level level, String message, Throwable throwable) {
        logger.log(level, PLUGIN_PREFIX + message, throwable);
    }

    public void debug(String message) {
        if (debugEnabled) {
            logger.fine(PLUGIN_PREFIX + "[DEBUG] " + message);
        }
    }
}