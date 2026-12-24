package com.eventforge.config;

import java.util.Map;

/**
 * Holder for all EventForge configuration values.
 * <p>
 * Populated by {@link ConfigLoader} from config.yml. Provides typed accessors
 * for configuration sections.
 */
public class PluginConfig {

    private final Map<String, Object> raw;
    private final String locale;
    private final boolean debugMode;
    private final int globalSessionLimit;
    private final int disconnectGracePeriodSeconds;
    private final boolean multiverseEnabled;
    private final String multiverseMode;

    public PluginConfig(Map<String, Object> raw,
                        String locale,
                        boolean debugMode,
                        int globalSessionLimit,
                        int disconnectGracePeriodSeconds,
                        boolean multiverseEnabled,
                        String multiverseMode) {
        this.raw = raw;
        this.locale = locale;
        this.debugMode = debugMode;
        this.globalSessionLimit = globalSessionLimit;
        this.disconnectGracePeriodSeconds = disconnectGracePeriodSeconds;
        this.multiverseEnabled = multiverseEnabled;
        this.multiverseMode = multiverseMode;
    }

    public Map<String, Object> getRaw() {
        return raw;
    }

    public String getLocale() {
        return locale;
    }

    public boolean isDebugMode() {
        return debugMode;
    }

    public int getGlobalSessionLimit() {
        return globalSessionLimit;
    }

    public int getDisconnectGracePeriodSeconds() {
        return disconnectGracePeriodSeconds;
    }

    public boolean isMultiverseEnabled() {
        return multiverseEnabled;
    }

    public String getMultiverseMode() {
        return multiverseMode;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getArenaConfig() {
        Object obj = raw.get("arena");
        return obj instanceof Map ? (Map<String, Object>) obj : Map.of();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getEventConfig() {
        Object obj = raw.get("event");
        return obj instanceof Map ? (Map<String, Object>) obj : Map.of();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getMobConfig() {
        Object obj = raw.get("mobs");
        return obj instanceof Map ? (Map<String, Object>) obj : Map.of();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getRewardConfig() {
        Object obj = raw.get("rewards");
        return obj instanceof Map ? (Map<String, Object>) obj : Map.of();
    }

    @Override
    public String toString() {
        return "PluginConfig{locale='" + locale + "', debugMode=" + debugMode
                + ", globalSessionLimit=" + globalSessionLimit
                + ", disconnectGracePeriodSeconds=" + disconnectGracePeriodSeconds
                + ", multiverseEnabled=" + multiverseEnabled
                + ", multiverseMode='" + multiverseMode + "'}";
    }
}