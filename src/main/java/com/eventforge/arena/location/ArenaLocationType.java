package com.eventforge.arena.location;

/**
 * Types of locations that can be configured within an arena.
 */
public enum ArenaLocationType {

    LOBBY("lobby"),
    DEFAULT("default-spawn"),
    TEAM("team-spawn"),
    MOB("mob-spawn"),
    BOSS("boss"),
    SPECTATOR("spectator"),
    EXIT("exit"),
    CELEBRATION("celebration");

    private final String yamlKey;

    ArenaLocationType(String yamlKey) {
        this.yamlKey = yamlKey;
    }

    public String getYamlKey() {
        return yamlKey;
    }

    public static ArenaLocationType fromYamlKey(String key) {
        for (ArenaLocationType type : values()) {
            if (type.yamlKey.equalsIgnoreCase(key)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown arena location type: " + key);
    }
}