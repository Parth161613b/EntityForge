package com.eventforge.session;

import com.eventforge.arena.location.StoredLocation;
import com.eventforge.participant.snapshot.PlayerSnapshotId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a participant in an event session.
 * <p>
 * Stores the participant's original state snapshot and current session state.
 */
public record SessionParticipant(
        UUID playerUuid,
        String playerName,
        SessionParticipantType type,
        String teamId,
        StoredLocation originalLocation,
        StoredLocation eventLocation,
        Instant snapshotTime,
        boolean online,
        boolean restored,
        PlayerSnapshotId snapshotId
) {

    public SessionParticipant {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(playerName, "Player name cannot be null");
        Objects.requireNonNull(type, "Participant type cannot be null");
        Objects.requireNonNull(originalLocation, "Original location cannot be null");
        Objects.requireNonNull(snapshotTime, "Snapshot time cannot be null");
    }

    /**
     * Convenience constructor without snapshot ID (for pre-Phase 5B.2 code).
     * Snapshot ID defaults to null.
     */
    public SessionParticipant(
            UUID playerUuid,
            String playerName,
            SessionParticipantType type,
            String teamId,
            StoredLocation originalLocation,
            StoredLocation eventLocation,
            Instant snapshotTime,
            boolean online,
            boolean restored
    ) {
        this(playerUuid, playerName, type, teamId, originalLocation, eventLocation,
             snapshotTime, online, restored, null);
    }

    public boolean isTeamMember() {
        return type == SessionParticipantType.TEAM;
    }

    public boolean isSolo() {
        return type == SessionParticipantType.SOLO;
    }

    public boolean hasSnapshot() {
        return snapshotId != null;
    }
}