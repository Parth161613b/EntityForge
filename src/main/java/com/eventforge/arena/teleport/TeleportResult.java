package com.eventforge.arena.teleport;

import java.util.Objects;
import java.util.UUID;

/**
 * Result of a teleport operation.
 */
public record TeleportResult(
        UUID playerUuid,
        String playerName,
        boolean success,
        String reason
) {

    public TeleportResult {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(playerName, "Player name cannot be null");
        Objects.requireNonNull(reason, "Reason cannot be null");
    }

    public static TeleportResult success(UUID playerUuid, String playerName) {
        return new TeleportResult(playerUuid, playerName, true, "Teleported successfully");
    }

    public static TeleportResult failed(UUID playerUuid, String playerName, String reason) {
        return new TeleportResult(playerUuid, playerName, false, reason);
    }
}