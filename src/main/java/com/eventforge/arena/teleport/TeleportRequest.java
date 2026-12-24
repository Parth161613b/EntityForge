package com.eventforge.arena.teleport;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents a teleport request for a single player.
 */
public record TeleportRequest(
        UUID playerUuid,
        String playerName,
        String arenaId,
        String targetLocationType,
        boolean isConfirmationRequired
) {

    public TeleportRequest {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(playerName, "Player name cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(targetLocationType, "Target location type cannot be null");
    }
}