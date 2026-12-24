package com.eventforge.session;

import com.eventforge.arena.ArenaId;
import com.eventforge.blueprint.EventBlueprint;
import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.location.StoredLocation;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents a single execution of an event blueprint.
 * <p>
 * A session owns the arena lock, participants, team assignments,
 * stage progress, and completion state.
 */
public class EventSession {

    private final SessionId id;
    private final EventBlueprintId blueprintId;
    private final String blueprintRevision;
    private final ArenaId arenaId;
    private final Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private SessionState state;
    private final Map<UUID, SessionParticipant> participants = new ConcurrentHashMap<>();
    private final Map<UUID, String> teamAssignments = new ConcurrentHashMap<>();
    private String completionMessage;
    private String failureReason;
    private String cancellationReason;

    public EventSession(SessionId id, EventBlueprintId blueprintId,
                        String blueprintRevision, ArenaId arenaId) {
        this.id = id;
        this.blueprintId = blueprintId;
        this.blueprintRevision = blueprintRevision;
        this.arenaId = arenaId;
        this.createdAt = Instant.now();
        this.state = SessionState.CREATED;
    }

    public SessionId getId() {
        return id;
    }

    public EventBlueprintId getBlueprintId() {
        return blueprintId;
    }

    public String getBlueprintRevision() {
        return blueprintRevision;
    }

    public ArenaId getArenaId() {
        return arenaId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public SessionState getState() {
        return state;
    }

    public void setState(SessionState state) {
        this.state = state;
    }

    public Map<UUID, SessionParticipant> getParticipants() {
        return Collections.unmodifiableMap(participants);
    }

    public void addParticipant(SessionParticipant participant) {
        participants.put(participant.playerUuid(), participant);
    }

    public SessionParticipant getParticipant(UUID playerUuid) {
        return participants.get(playerUuid);
    }

    public boolean hasParticipant(UUID playerUuid) {
        return participants.containsKey(playerUuid);
    }

    public int getParticipantCount() {
        return participants.size();
    }

    public Map<UUID, String> getTeamAssignments() {
        Map<UUID, String> copy = new HashMap<>(teamAssignments);
        return Collections.unmodifiableMap(copy);
    }

    public void setTeamAssignment(UUID playerUuid, String teamId) {
        teamAssignments.put(playerUuid, teamId);
    }

    public String getTeamAssignment(UUID playerUuid) {
        return teamAssignments.get(playerUuid);
    }

    public String getCompletionMessage() {
        return completionMessage;
    }

    public void setCompletionMessage(String completionMessage) {
        this.completionMessage = completionMessage;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public boolean isTerminal() {
        return state.isTerminal();
    }

    public boolean isActive() {
        return state.isActive();
    }

    @Override
    public String toString() {
        return "EventSession{id=" + id + ", blueprint=" + blueprintId
                + ", arena=" + arenaId + ", state=" + state
                + ", participants=" + participants.size() + "}";
    }
}