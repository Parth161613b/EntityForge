package com.eventforge.blueprint;

import com.eventforge.arena.ArenaId;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.UUID;

public class EventBlueprintSerializer {

    private static final int SCHEMA_VERSION = 1;

    public EventBlueprint deserialize(File file) throws IOException {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        String idStr = config.getString("id");
        if (idStr == null || idStr.isBlank()) {
            throw new IOException("Blueprint file missing 'id' field: " + file.getName());
        }

        EventBlueprintId id = EventBlueprintId.of(idStr);
        String displayName = config.getString("display-name", id.value());
        String description = config.getString("description", "");
        int schemaVersion = config.getInt("schema-version", 1);
        String arenaId = config.getString("arena");

        Set<EventBlueprint.ParticipantMode> modes = deserializeModes(config);
        int minParticipants = config.getInt("participants.minimum", 1);
        int maxParticipants = config.getInt("participants.maximum", 12);
        boolean requireOnline = config.getBoolean("participants.require-online", true);

        String teamProviderId = config.getString("team.provider", "BUILTIN");
        EventBlueprint.TeamSpawnPolicy teamSpawnPolicy = deserializeTeamSpawnPolicy(config);

        InventoryPolicy inventoryPolicy = deserializeInventoryPolicy(config);

        long countdownSeconds = config.getLong("execution.countdown-seconds", 10);
        boolean allowMidSessionJoin = config.getBoolean("execution.allow-mid-session-join", false);
        boolean allowMidSessionLeave = config.getBoolean("execution.allow-mid-session-leave", false);
        long maxDurationSeconds = config.getLong("execution.max-duration-seconds", 900);

        Map<String, Object> rules = deserializeRules(config);
        Set<String> stages = deserializeStages(config);
        Map<String, Object> completion = deserializeCompletion(config);

        Instant createdAt = Instant.ofEpochMilli(config.getLong("created-at", System.currentTimeMillis()));
        Instant updatedAt = Instant.ofEpochMilli(config.getLong("updated-at", System.currentTimeMillis()));

        return new EventBlueprint.Builder()
                .id(id)
                .displayName(displayName)
                .description(description)
                .schemaVersion(schemaVersion)
                .arenaId(arenaId)
                .allowedModes(modes)
                .minParticipants(minParticipants)
                .maxParticipants(maxParticipants)
                .requireOnline(requireOnline)
                .teamProviderId(teamProviderId)
                .teamSpawnPolicy(teamSpawnPolicy)
                .countdownSeconds(countdownSeconds)
                .allowMidSessionJoin(allowMidSessionJoin)
                .allowMidSessionLeave(allowMidSessionLeave)
                .maxDurationSeconds(maxDurationSeconds)
                .rules(rules)
                .stages(stages)
                .completion(completion)
                .inventoryPolicy(inventoryPolicy)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }

    private Set<EventBlueprint.ParticipantMode> deserializeModes(YamlConfiguration config) {
        Set<EventBlueprint.ParticipantMode> modes = new HashSet<>();
        ConfigurationSection modesSection = config.getConfigurationSection("participants.allowed-modes");
        if (modesSection != null) {
            for (String key : modesSection.getKeys(false)) {
                try {
                    modes.add(EventBlueprint.ParticipantMode.fromYamlKey(key));
                } catch (IllegalArgumentException ex) {
                }
            }
        }
        if (modes.isEmpty()) {
            modes.add(EventBlueprint.ParticipantMode.SOLO);
        }
        return modes;
    }

    private EventBlueprint.TeamSpawnPolicy deserializeTeamSpawnPolicy(YamlConfiguration config) {
        try {
            return EventBlueprint.TeamSpawnPolicy.fromYamlKey(
                    config.getString("team.spawn-policy", "team_then_default"));
        } catch (IllegalArgumentException ex) {
            return EventBlueprint.TeamSpawnPolicy.TEAM_THEN_DEFAULT;
        }
    }

    private InventoryPolicy deserializeInventoryPolicy(YamlConfiguration config) {
        String key = config.getString("inventory-policy", "preserve");
        try {
            return InventoryPolicy.fromYamlKey(key);
        } catch (IllegalArgumentException ex) {
            return InventoryPolicy.PRESERVE;
        }
    }

    private Map<String, Object> deserializeRules(YamlConfiguration config) {
        Map<String, Object> rules = new HashMap<>();
        ConfigurationSection rulesSection = config.getConfigurationSection("rules");
        if (rulesSection != null) {
            for (String key : rulesSection.getKeys(false)) {
                rules.put(key, rulesSection.get(key));
            }
        }
        return rules;
    }

    private Set<String> deserializeStages(YamlConfiguration config) {
        Set<String> stages = new HashSet<>();
        List<?> stagesList = config.getList("stages", Collections.emptyList());
        for (Object obj : stagesList) {
            if (obj instanceof String s) {
                stages.add(s);
            }
        }
        return stages;
    }

    private Map<String, Object> deserializeCompletion(YamlConfiguration config) {
        Map<String, Object> completion = new HashMap<>();
        ConfigurationSection completionSection = config.getConfigurationSection("completion");
        if (completionSection != null) {
            for (String key : completionSection.getKeys(false)) {
                completion.put(key, completionSection.get(key));
            }
        }
        return completion;
    }

    public void serialize(EventBlueprint blueprint, File file) throws IOException {
        YamlConfiguration config = new YamlConfiguration();

        config.set("schema-version", SCHEMA_VERSION);
        config.set("id", blueprint.id().value());
        config.set("display-name", blueprint.displayName());
        config.set("description", blueprint.description());
        config.set("created-at", blueprint.createdAt().toEpochMilli());
        config.set("updated-at", blueprint.updatedAt().toEpochMilli());

        if (blueprint.arenaId() != null) {
            config.set("arena", blueprint.arenaId());
        }

        List<String> modeKeys = new ArrayList<>();
        for (EventBlueprint.ParticipantMode mode : blueprint.allowedModes()) {
            modeKeys.add(mode.getYamlKey());
        }
        config.set("participants.allowed-modes", modeKeys);
        config.set("participants.minimum", blueprint.minParticipants());
        config.set("participants.maximum", blueprint.maxParticipants());
        config.set("participants.require-online", blueprint.requiresOnlineParticipants());

        config.set("team.provider", blueprint.teamProviderId());
        config.set("team.spawn-policy", blueprint.teamSpawnPolicy().getYamlKey());

        config.set("inventory-policy", blueprint.inventoryPolicy().getYamlKey());

        config.set("execution.countdown-seconds", blueprint.countdownSeconds());
        config.set("execution.allow-mid-session-join", blueprint.allowMidSessionJoin());
        config.set("execution.allow-mid-session-leave", blueprint.allowMidSessionLeave());
        config.set("execution.max-duration-seconds", blueprint.maxDurationSeconds());

        if (!blueprint.rules().isEmpty()) {
            for (Map.Entry<String, Object> entry : blueprint.rules().entrySet()) {
                config.set("rules." + entry.getKey(), entry.getValue());
            }
        }

        List<String> stageList = new ArrayList<>(blueprint.stages());
        config.set("stages", stageList);

        if (!blueprint.completion().isEmpty()) {
            for (Map.Entry<String, Object> entry : blueprint.completion().entrySet()) {
                config.set("completion." + entry.getKey(), entry.getValue());
            }
        }

        config.save(file);
    }
}