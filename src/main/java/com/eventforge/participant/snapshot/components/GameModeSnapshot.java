package com.eventforge.participant.snapshot.components;

import org.bukkit.GameMode;

import java.util.Objects;

/**
 * Immutable game mode snapshot for player state persistence.
 */
public record GameModeSnapshot(
        org.bukkit.GameMode gameMode,
        boolean allowFlight,
        boolean flying,
        float walkSpeed,
        float flySpeed
) {

    public GameModeSnapshot {
        Objects.requireNonNull(gameMode, "Game mode cannot be null");
        Objects.requireNonNull(walkSpeed, "Walk speed cannot be null");
        Objects.requireNonNull(flySpeed, "Fly speed cannot be null");
    }

    @Override
    public String toString() {
        return "GameModeSnapshot{gameMode=" + gameMode + ", allowFlight=" + allowFlight + ", flying=" + flying + ", walkSpeed=" + walkSpeed + ", flySpeed=" + flySpeed + "}";
    }
}