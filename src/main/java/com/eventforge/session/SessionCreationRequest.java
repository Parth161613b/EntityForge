package com.eventforge.session;

import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.arena.ArenaId;

import java.util.Objects;
import java.util.UUID;

/**
 * Request to start an event session.
 * <p>
 * Contains all information needed to create and start a session,
 * including the blueprint, arena, and selected participants.
 */
public record SessionCreationRequest(
        EventBlueprintId blueprintId,
        ArenaId arenaId,
        SessionParticipantType participantType,
        String targetId,
        UUID targetUuid,
        String targetName,
        String teamId
) {

    public SessionCreationRequest {
        Objects.requireNonNull(blueprintId, "Blueprint ID cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(participantType, "Participant type cannot be null");
        Objects.requireNonNull(targetId, "Target ID cannot be null");
        Objects.requireNonNull(targetUuid, "Target UUID cannot be null");
        Objects.requireNonNull(targetName, "Target name cannot be null");
    }

    public boolean isSolo() {
        return participantType == SessionParticipantType.SOLO;
    }

    public boolean isTeam() {
        return participantType == SessionParticipantType.TEAM;
    }
}