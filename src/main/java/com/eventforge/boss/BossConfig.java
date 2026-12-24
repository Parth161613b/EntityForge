package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable boss configuration value object.
 * <p>
 * Represents a validated boss definition loaded from a YAML file in
 * {@code plugins/EventForge/Boss/}. This model contains no live Bukkit
 * objects and is safe to use on any thread.
 */
public record BossConfig(
        int schemaVersion,
        BossId id,
        boolean enabled,
        String displayName,
        boolean showName,
        String description,
        EntityType entityType,
        double maxHealth,
        List<BossAttribute> attributes
) {

    public BossConfig {
        Objects.requireNonNull(id, "Boss ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");
        Objects.requireNonNull(description, "Description cannot be null");
        Objects.requireNonNull(entityType, "Entity type cannot be null");
        Objects.requireNonNull(attributes, "Attributes cannot be null");
        if (maxHealth <= 0 || Double.isNaN(maxHealth) || Double.isInfinite(maxHealth)) {
            throw new IllegalArgumentException("Max health must be a positive finite number");
        }
        attributes = Collections.unmodifiableList(new java.util.ArrayList<>(attributes));
    }

    /**
     * Returns whether this boss definition is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Returns whether the boss display name should be visible.
     */
    public boolean isShowName() {
        return showName;
    }
}
