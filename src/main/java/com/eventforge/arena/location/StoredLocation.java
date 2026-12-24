package com.eventforge.arena.location;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable stored location value object.
 * <p>
 * Stores world UUID (authoritative), world name (diagnostics), and
 * block/floating coordinates with yaw and pitch.
 * <p>
 * Does not hold live Bukkit Location or World objects.
 */
public record StoredLocation(
        UUID worldUuid,
        String worldName,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {

    public StoredLocation {
        Objects.requireNonNull(worldUuid, "World UUID cannot be null");
        Objects.requireNonNull(worldName, "World name cannot be null");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite");
        }
    }

    /**
     * Checks whether coordinates are within valid Minecraft world bounds.
     */
    public boolean isWithinWorldBounds() {
        return y >= -64 && y <= 320;
    }

    @Override
    public String toString() {
        return "StoredLocation{world=" + worldName + "(" + worldUuid + ")"
                + ", x=" + x + ", y=" + y + ", z=" + z
                + ", yaw=" + yaw + ", pitch=" + pitch + "}";
    }
}