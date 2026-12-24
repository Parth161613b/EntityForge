package com.eventforge.team;

import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Immutable team value object.
 * <p>
 * Represents a complete team definition including ID, display name,
 * description, and UUID-based member collection.
 */
public record Team(
        TeamId id,
        String displayName,
        String description,
        Set<UUID> memberUuids,
        Instant createdAt,
        Instant modifiedAt
) {

    public Team {
        Objects.requireNonNull(id, "Team ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");
        Objects.requireNonNull(createdAt, "Created at cannot be null");
        Objects.requireNonNull(modifiedAt, "Modified at cannot be null");
    }

    /**
     * Returns the number of members in this team.
     */
    public int memberCount() {
        return memberUuids.size();
    }

    /**
     * Returns whether the given player UUID is a member of this team.
     */
    public boolean hasMember(UUID playerUuid) {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        return memberUuids.contains(playerUuid);
    }

    /**
     * Converts this team to an immutable TeamSnapshot with member names.
     */
    public TeamSnapshot toSnapshot(java.util.Map<UUID, String> memberNames) {
        java.util.List<TeamMember> members = memberUuids.stream()
                .map(uuid -> new TeamMember(uuid,
                        memberNames != null ? memberNames.get(uuid) : null))
                .collect(java.util.stream.Collectors.toUnmodifiableList());
        return new TeamSnapshot(id, displayName, description, members, createdAt, modifiedAt);
    }

    /**
     * Creates a builder for this team to produce a modified copy.
     */
    public Builder toBuilder() {
        return new Builder(this);
    }

    @Override
    public String toString() {
        return "Team{id=" + id + ", displayName='" + displayName + "', members=" + memberCount() + "}";
    }

    /**
     * Builder for creating or modifying Team instances.
     */
    public static class Builder {
        private TeamId id;
        private String displayName;
        private String description = "";
        private final Set<UUID> memberUuids = new HashSet<>();
        private Instant createdAt;
        private Instant modifiedAt;

        public Builder() {
        }

        public Builder(Team team) {
            this.id = team.id;
            this.displayName = team.displayName;
            this.description = team.description;
            this.memberUuids.addAll(team.memberUuids);
            this.createdAt = team.createdAt;
            this.modifiedAt = team.modifiedAt;
        }

        public Builder id(TeamId id) {
            this.id = id;
            return this;
        }

        public Builder displayName(String displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder memberUuids(Set<UUID> memberUuids) {
            this.memberUuids.clear();
            if (memberUuids != null) {
                this.memberUuids.addAll(memberUuids);
            }
            return this;
        }

        public Builder addMember(UUID uuid) {
            this.memberUuids.add(uuid);
            return this;
        }

        public Builder removeMember(UUID uuid) {
            this.memberUuids.remove(uuid);
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder modifiedAt(Instant modifiedAt) {
            this.modifiedAt = modifiedAt;
            return this;
        }

        public Team build() {
            String desc = description != null ? description : "";
            Set<UUID> members = memberUuids == null
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(new HashSet<>(memberUuids));
            return new Team(
                    id, displayName, desc,
                    members,
                    createdAt != null ? createdAt : Instant.now(),
                    modifiedAt != null ? modifiedAt : Instant.now()
            );
        }
    }
}