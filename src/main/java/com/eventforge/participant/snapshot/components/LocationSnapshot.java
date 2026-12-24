package com.eventforge.participant.snapshot.components;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable location snapshot for player state persistence.
 * <p>
 * Stores world UUID and name, coordinates, and orientation.
 * Does not hold live Bukkit World or Location objects.
 */
public record LocationSnapshot(
        UUID worldUuid,
        String worldName,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {

    public LocationSnapshot {
        Objects.requireNonNull(worldUuid, "World UUID cannot be null");
        Objects.requireNonNull(worldName, "World name cannot be null");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite");
        }
    }

    public boolean isWithinWorldBounds() {
        return y >= -64 && y <= 320;
    }

    @Override
    public String toString() {
        return "LocationSnapshot{world=" + worldName + "(" + worldUuid + ")"
                + ", x=" + x + ", y=" + y + ", z=" + z
                + ", yaw=" + yaw + ", pitch=" + pitch + "}";
    }
}