package com.eventforge.participant.snapshot.components;

import java.util.Objects;

/**
 * Immutable hunger snapshot for player state persistence.
 */
public record HungerSnapshot(
        int foodLevel,
        float saturation,
        float exhaustion
) {

    public HungerSnapshot {
        Objects.requireNonNull(foodLevel, "Food level cannot be null");
        Objects.requireNonNull(saturation, "Saturation cannot be null");
        Objects.requireNonNull(exhaustion, "Exhaustion cannot be null");
    }

    @Override
    public String toString() {
        return "HungerSnapshot{foodLevel=" + foodLevel + ", saturation=" + saturation + ", exhaustion=" + exhaustion + "}";
    }
}