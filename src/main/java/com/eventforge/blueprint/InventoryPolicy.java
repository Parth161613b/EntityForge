package com.eventforge.blueprint;

import java.util.Objects;

/**
 * Inventory policy for EventForge event participation.
 * <p>
 * Determines how a player's inventory is handled when they enter an event.
 * <ul>
 *   <li>{@link #PRESERVE}: Leave the player's inventory unchanged on entry.
 *       The original state is still snapshotted and restored after the event.</li>
 *   <li>{@link #CLEAR}: Clear storage contents, armor, and offhand on entry.
 *       The ender chest is NOT cleared. The original snapshot is still
 *       preserved and restored after the event.</li>
 * </ul>
 * <p>
 * The policy belongs to the event blueprint. {@link #PRESERVE} is the
 * default for blueprints that do not specify a policy.
 */
public enum InventoryPolicy {

    PRESERVE("preserve"),
    CLEAR("clear");

    private final String yamlKey;

    InventoryPolicy(String yamlKey) {
        this.yamlKey = yamlKey;
    }

    public String getYamlKey() {
        return yamlKey;
    }

    public static InventoryPolicy fromYamlKey(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Inventory policy key cannot be null");
        }
        for (InventoryPolicy policy : values()) {
            if (policy.yamlKey.equalsIgnoreCase(key.trim())) {
                return policy;
            }
        }
        throw new IllegalArgumentException(
                "Unknown inventory policy: '" + key + "'. Valid values: preserve, clear");
    }

    public static InventoryPolicy defaultPolicy() {
        return PRESERVE;
    }
}
