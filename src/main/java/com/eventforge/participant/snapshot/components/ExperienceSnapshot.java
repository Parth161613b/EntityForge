package com.eventforge.participant.snapshot.components;

import java.util.Objects;

/**
 * Immutable experience snapshot for player state persistence.
 */
public record ExperienceSnapshot(
        int level,
        float progress,
        int totalExperience
) {

    public ExperienceSnapshot {
        Objects.requireNonNull(level, "Level cannot be null");
        Objects.requireNonNull(progress, "Progress cannot be null");
        Objects.requireNonNull(totalExperience, "Total experience cannot be null");
    }

    @Override
    public String toString() {
        return "ExperienceSnapshot{level=" + level + ", progress=" + progress + ", totalExperience=" + totalExperience + "}";
    }
}