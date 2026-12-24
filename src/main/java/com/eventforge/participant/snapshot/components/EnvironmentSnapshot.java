package com.eventforge.participant.snapshot.components;

import java.util.Objects;

/**
 * Immutable environment snapshot for player state persistence.
 * <p>
 * Stores temporary environmental conditions such as fire ticks,
 * freeze ticks, and fall distance that EventForge may modify.
 */
public record EnvironmentSnapshot(
        int fireTicks,
        int freezeTicks,
        float fallDistance
) {

    public EnvironmentSnapshot {
        Objects.requireNonNull(fireTicks, "Fire ticks cannot be null");
        Objects.requireNonNull(freezeTicks, "Freeze ticks cannot be null");
        Objects.requireNonNull(fallDistance, "Fall distance cannot be null");
    }

    @Override
    public String toString() {
        return "EnvironmentSnapshot{fireTicks=" + fireTicks + ", freezeTicks=" + freezeTicks + ", fallDistance=" + fallDistance + "}";
    }
}