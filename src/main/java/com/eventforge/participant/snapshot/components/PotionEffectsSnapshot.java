package com.eventforge.participant.snapshot.components;

import java.util.*;
import java.util.Objects;

/**
 * Immutable potion effects snapshot for player state persistence.
 * <p>
 * Stores all active potion effects with their type, duration, amplifier,
 * ambient flag, and particle/icon visibility.
 */
public record PotionEffectsSnapshot(
        List<PotionEffectData> effects
) {

    public PotionEffectsSnapshot {
        Objects.requireNonNull(effects, "Effects cannot be null");
    }

    public int effectCount() {
        return effects.size();
    }

    /**
     * Represents a single potion effect in a snapshot.
     */
    public record PotionEffectData(
            String effectType,
            int duration,
            int amplifier,
            boolean ambient,
            boolean hasParticles,
            boolean hasIcon
    ) {
        public PotionEffectData {
            Objects.requireNonNull(effectType, "Effect type cannot be null");
        }
    }

    @Override
    public String toString() {
        return "PotionEffectsSnapshot{effects=" + effects.size() + "}";
    }
}