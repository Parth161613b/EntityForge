package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.*;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable player state snapshot for EventForge event participation.
 * <p>
 * Captures all player state that EventForge manages during an event,
 * including location, inventory, health, hunger, experience, game mode,
 * potion effects, and environmental conditions.
 * <p>
 * Does not hold live Bukkit objects (Player, World, Location, ItemStack,
 * PotionEffect, etc.). All data is stored as immutable value objects
 * safe for serialization and database persistence.
 */
public record PlayerSnapshot(
        PlayerSnapshotId id,
        UUID sessionId,
        UUID playerUuid,
        String playerName,
        int snapshotVersion,
        LocationSnapshot location,
        InventorySnapshot inventory,
        HealthSnapshot health,
        HungerSnapshot hunger,
        ExperienceSnapshot experience,
        GameModeSnapshot gameMode,
        PotionEffectsSnapshot potionEffects,
        EnvironmentSnapshot environment,
        Instant capturedAt,
        SnapshotStatus status
) {

    public static final int CURRENT_VERSION = 1;

    public PlayerSnapshot {
        Objects.requireNonNull(id, "Snapshot ID cannot be null");
        Objects.requireNonNull(sessionId, "Session UUID cannot be null");
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(playerName, "Player name cannot be null");
        Objects.requireNonNull(location, "Location cannot be null");
        Objects.requireNonNull(inventory, "Inventory cannot be null");
        Objects.requireNonNull(health, "Health cannot be null");
        Objects.requireNonNull(hunger, "Hunger cannot be null");
        Objects.requireNonNull(experience, "Experience cannot be null");
        Objects.requireNonNull(gameMode, "Game mode cannot be null");
        Objects.requireNonNull(potionEffects, "Potion effects cannot be null");
        Objects.requireNonNull(environment, "Environment cannot be null");
        Objects.requireNonNull(capturedAt, "Captured at cannot be null");
        Objects.requireNonNull(status, "Status cannot be null");
        if (snapshotVersion < 1 || snapshotVersion > CURRENT_VERSION) {
            throw new IllegalArgumentException("Unsupported snapshot version: " + snapshotVersion);
        }
    }

    /**
     * Returns whether this snapshot has been persisted to the database.
     */
    public boolean isPersisted() {
        return status == SnapshotStatus.PERSISTED;
    }

    /**
     * Returns whether this snapshot is ready for restoration.
     */
    public boolean isReadyForRestore() {
        return status == SnapshotStatus.PERSISTED || status == SnapshotStatus.RESTORE_PENDING;
    }

    /**
     * Returns whether restoration has been completed.
     */
    public boolean isRestored() {
        return status == SnapshotStatus.RESTORED;
    }

    @Override
    public String toString() {
        return "PlayerSnapshot{id=" + id + ", player=" + playerName + "(" + playerUuid + ")"
                + ", session=" + sessionId + ", version=" + snapshotVersion
                + ", status=" + status + "}";
    }
}