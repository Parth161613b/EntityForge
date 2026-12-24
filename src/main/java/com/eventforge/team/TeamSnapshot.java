package com.eventforge.team;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Immutable snapshot of a team's state at a point in time.
 * <p>
 * Used by the TeamProvider API to expose team data without exposing
 * mutable internal state.
 */
public record TeamSnapshot(
        TeamId id,
        String displayName,
        String description,
        List<TeamMember> members,
        Instant createdAt,
        Instant modifiedAt
) {

    public TeamSnapshot {
        Objects.requireNonNull(id, "Team ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");
        Objects.requireNonNull(createdAt, "Created at cannot be null");
        Objects.requireNonNull(modifiedAt, "Modified at cannot be null");
    }

    /**
     * Returns the number of members in this snapshot.
     */
    public int memberCount() {
        return members.size();
    }

    /**
     * Returns whether the given player UUID is a member of this team.
     */
    public boolean hasMember(UUID playerUuid) {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        return members.stream().anyMatch(m -> m.uuid().equals(playerUuid));
    }

    /**
     * Returns the member UUIDs as an immutable set.
     */
    public java.util.Set<UUID> memberUuids() {
        return members.stream()
                .map(TeamMember::uuid)
                .collect(Collectors.collectingAndThen(
                        java.util.stream.Collectors.toSet(),
                        Collections::unmodifiableSet
                ));
    }

    @Override
    public String toString() {
        return "TeamSnapshot{id=" + id + ", displayName='" + displayName + "', members=" + memberCount() + "}";
    }
}