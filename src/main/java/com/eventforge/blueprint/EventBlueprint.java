package com.eventforge.blueprint;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable event blueprint value object.
 * <p>
 * Represents a permanently saved event definition, independent from any
 * live session. Editing a blueprint never modifies an already-running session.
 */
public record EventBlueprint(
        EventBlueprintId id,
        String displayName,
        String description,
        int schemaVersion,
        String arenaId,
        Set<ParticipantMode> allowedModes,
        int minParticipants,
        int maxParticipants,
        boolean requireOnline,
        String teamProviderId,
        TeamSpawnPolicy teamSpawnPolicy,
        long countdownSeconds,
        boolean allowMidSessionJoin,
        boolean allowMidSessionLeave,
        long maxDurationSeconds,
        Map<String, Object> rules,
        Set<String> stages,
        Map<String, Object> completion,
        InventoryPolicy inventoryPolicy,
        Instant createdAt,
        Instant updatedAt
) {

    public EventBlueprint {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(allowedModes, "Allowed modes cannot be null");
        Objects.requireNonNull(teamProviderId, "Team provider ID cannot be null");
        Objects.requireNonNull(teamSpawnPolicy, "Team spawn policy cannot be null");
        Objects.requireNonNull(rules, "Rules cannot be null");
        Objects.requireNonNull(stages, "Stages cannot be null");
        Objects.requireNonNull(completion, "Completion cannot be null");
        Objects.requireNonNull(inventoryPolicy, "Inventory policy cannot be null");
        Objects.requireNonNull(createdAt, "Created at cannot be null");
        Objects.requireNonNull(updatedAt, "Updated at cannot be null");
    }

    public boolean allowsMode(ParticipantMode mode) {
        return allowedModes.contains(mode);
    }

    public boolean requiresOnlineParticipants() {
        return requireOnline;
    }

    public Builder toBuilder() {
        return new Builder(this);
    }

    @Override
    public String toString() {
        return "EventBlueprint{id=" + id + ", displayName='" + displayName + "', arena=" + arenaId + "}";
    }

    public enum ParticipantMode {
        SOLO("solo"),
        TEAM("team");

        private final String yamlKey;

        ParticipantMode(String yamlKey) {
            this.yamlKey = yamlKey;
        }

        public String getYamlKey() {
            return yamlKey;
        }

        public static ParticipantMode fromYamlKey(String key) {
            for (ParticipantMode mode : values()) {
                if (mode.yamlKey.equalsIgnoreCase(key)) {
                    return mode;
                }
            }
            throw new IllegalArgumentException("Unknown participant mode: " + key);
        }
    }

    public enum TeamSpawnPolicy {
        TEAM_THEN_DEFAULT("team_then_default"),
        TEAM_REQUIRED("team_required"),
        DEFAULT("default");

        private final String yamlKey;

        TeamSpawnPolicy(String yamlKey) {
            this.yamlKey = yamlKey;
        }

        public String getYamlKey() {
            return yamlKey;
        }

        public static TeamSpawnPolicy fromYamlKey(String key) {
            for (TeamSpawnPolicy policy : values()) {
                if (policy.yamlKey.equalsIgnoreCase(key)) {
                    return policy;
                }
            }
            throw new IllegalArgumentException("Unknown team spawn policy: " + key);
        }
    }

    public static class Builder {
        private EventBlueprintId id;
        private String displayName;
        private String description = "";
        private int schemaVersion = 1;
        private String arenaId;
        private final Set<ParticipantMode> allowedModes = new java.util.HashSet<>();
        private int minParticipants = 1;
        private int maxParticipants = 12;
        private boolean requireOnline = true;
        private String teamProviderId = "BUILTIN";
        private TeamSpawnPolicy teamSpawnPolicy = TeamSpawnPolicy.TEAM_THEN_DEFAULT;
        private long countdownSeconds = 10;
        private boolean allowMidSessionJoin = false;
        private boolean allowMidSessionLeave = false;
        private long maxDurationSeconds = 900;
        private final Map<String, Object> rules = new java.util.HashMap<>();
        private final Set<String> stages = new java.util.HashSet<>();
        private final Map<String, Object> completion = new java.util.HashMap<>();
        private Instant createdAt;
        private Instant updatedAt;
        private InventoryPolicy inventoryPolicy = InventoryPolicy.PRESERVE;

        public Builder() {
        }

        private Builder(EventBlueprint blueprint) {
            this.id = blueprint.id;
            this.displayName = blueprint.displayName;
            this.description = blueprint.description;
            this.schemaVersion = blueprint.schemaVersion;
            this.arenaId = blueprint.arenaId;
            this.allowedModes.addAll(blueprint.allowedModes);
            this.minParticipants = blueprint.minParticipants;
            this.maxParticipants = blueprint.maxParticipants;
            this.requireOnline = blueprint.requireOnline;
            this.teamProviderId = blueprint.teamProviderId;
            this.teamSpawnPolicy = blueprint.teamSpawnPolicy;
            this.countdownSeconds = blueprint.countdownSeconds;
            this.allowMidSessionJoin = blueprint.allowMidSessionJoin;
            this.allowMidSessionLeave = blueprint.allowMidSessionLeave;
            this.maxDurationSeconds = blueprint.maxDurationSeconds;
            this.rules.putAll(blueprint.rules);
            this.stages.addAll(blueprint.stages);
            this.completion.putAll(blueprint.completion);
            this.createdAt = blueprint.createdAt;
            this.updatedAt = blueprint.updatedAt;
            this.inventoryPolicy = blueprint.inventoryPolicy;
        }

        public Builder id(EventBlueprintId id) {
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

        public Builder schemaVersion(int schemaVersion) {
            this.schemaVersion = schemaVersion;
            return this;
        }

        public Builder arenaId(String arenaId) {
            this.arenaId = arenaId;
            return this;
        }

        public Builder allowedModes(Set<ParticipantMode> modes) {
            this.allowedModes.clear();
            if (modes != null) {
                this.allowedModes.addAll(modes);
            }
            return this;
        }

        public Builder addMode(ParticipantMode mode) {
            this.allowedModes.add(mode);
            return this;
        }

        public Builder minParticipants(int min) {
            this.minParticipants = min;
            return this;
        }

        public Builder maxParticipants(int max) {
            this.maxParticipants = max;
            return this;
        }

        public Builder requireOnline(boolean requireOnline) {
            this.requireOnline = requireOnline;
            return this;
        }

        public Builder teamProviderId(String providerId) {
            this.teamProviderId = providerId;
            return this;
        }

        public Builder teamSpawnPolicy(TeamSpawnPolicy policy) {
            this.teamSpawnPolicy = policy;
            return this;
        }

        public Builder countdownSeconds(long seconds) {
            this.countdownSeconds = seconds;
            return this;
        }

        public Builder allowMidSessionJoin(boolean allow) {
            this.allowMidSessionJoin = allow;
            return this;
        }

        public Builder allowMidSessionLeave(boolean allow) {
            this.allowMidSessionLeave = allow;
            return this;
        }

        public Builder maxDurationSeconds(long seconds) {
            this.maxDurationSeconds = seconds;
            return this;
        }

        public Builder rules(Map<String, Object> rules) {
            if (rules != null) {
                this.rules.putAll(rules);
            }
            return this;
        }

        public Builder stages(Set<String> stages) {
            if (stages != null) {
                this.stages.addAll(stages);
            }
            return this;
        }

        public Builder completion(Map<String, Object> completion) {
            if (completion != null) {
                this.completion.putAll(completion);
            }
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder updatedAt(Instant updatedAt) {
            this.updatedAt = updatedAt;
            return this;
        }

        public Builder inventoryPolicy(InventoryPolicy policy) {
            this.inventoryPolicy = policy != null ? policy : InventoryPolicy.PRESERVE;
            return this;
        }

        public EventBlueprint build() {
            return new EventBlueprint(
                    id, displayName, description,
                    schemaVersion > 0 ? schemaVersion : 1,
                    arenaId,
                    Collections.unmodifiableSet(new java.util.HashSet<>(allowedModes)),
                    Math.max(1, minParticipants),
                    Math.max(minParticipants, maxParticipants),
                    requireOnline,
                    teamProviderId,
                    teamSpawnPolicy != null ? teamSpawnPolicy : TeamSpawnPolicy.TEAM_THEN_DEFAULT,
                    Math.max(0, countdownSeconds),
                    allowMidSessionJoin,
                    allowMidSessionLeave,
                    Math.max(0, maxDurationSeconds),
                    Collections.unmodifiableMap(new java.util.HashMap<>(rules)),
                    Collections.unmodifiableSet(new java.util.HashSet<>(stages)),
                    Collections.unmodifiableMap(new java.util.HashMap<>(completion)),
                    inventoryPolicy,
                    createdAt != null ? createdAt : Instant.now(),
                    updatedAt != null ? updatedAt : Instant.now()
            );
        }
    }
}