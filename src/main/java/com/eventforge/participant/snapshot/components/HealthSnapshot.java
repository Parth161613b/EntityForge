package com.eventforge.participant.snapshot.components;

import java.util.Objects;

/**
 * Immutable health snapshot for player state persistence.
 */
public record HealthSnapshot(
        double health,
        double absorption
) {

    public HealthSnapshot {
        Objects.requireNonNull(health, "Health cannot be null");
        Objects.requireNonNull(absorption, "Absorption cannot be null");
        if (health < 0) {
            throw new IllegalArgumentException("Health cannot be negative");
        }
        if (absorption < 0) {
            throw new IllegalArgumentException("Absorption cannot be negative");
        }
    }

    @Override
    public String toString() {
        return "HealthSnapshot{health=" + health + ", absorption=" + absorption + "}";
    }
}