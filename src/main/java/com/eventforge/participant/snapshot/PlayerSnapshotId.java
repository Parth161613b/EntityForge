package com.eventforge.participant.snapshot;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable identifier for a player snapshot.
 */
public record PlayerSnapshotId(UUID value) {

    public PlayerSnapshotId {
        Objects.requireNonNull(value, "Snapshot UUID cannot be null");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}