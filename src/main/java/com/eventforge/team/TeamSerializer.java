package com.eventforge.team;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.UUID;

/**
 * Serializes and deserializes Team instances to/from YAML configuration.
 */
public class TeamSerializer {

    private static final int SCHEMA_VERSION = 1;

    public Team deserialize(File file) throws IOException {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        String idStr = config.getString("id");
        if (idStr == null || idStr.isBlank()) {
            throw new IOException("Team file missing 'id' field: " + file.getName());
        }

        TeamId id = TeamId.of(idStr);
        String displayName = config.getString("display-name", id.value());
        String description = config.getString("description", "");

        Set<UUID> memberUuids = new HashSet<>();
        List<?> membersList = config.getList("members", Collections.emptyList());
        for (Object obj : membersList) {
            if (obj instanceof String uuidStr) {
                try {
                    memberUuids.add(UUID.fromString(uuidStr.trim()));
                } catch (IllegalArgumentException ex) {
                    // Skip invalid UUIDs
                }
            }
        }

        Instant createdAt = Instant.ofEpochMilli(config.getLong("created-at", System.currentTimeMillis()));
        Instant modifiedAt = Instant.ofEpochMilli(config.getLong("modified-at", System.currentTimeMillis()));

        return new Team.Builder()
                .id(id)
                .displayName(displayName)
                .description(description)
                .memberUuids(memberUuids)
                .createdAt(createdAt)
                .modifiedAt(modifiedAt)
                .build();
    }

    public void serialize(Team team, File file) throws IOException {
        YamlConfiguration config = new YamlConfiguration();

        config.set("schema-version", SCHEMA_VERSION);
        config.set("id", team.id().value());
        config.set("display-name", team.displayName());
        config.set("description", team.description());
        config.set("created-at", team.createdAt().toEpochMilli());
        config.set("modified-at", team.modifiedAt().toEpochMilli());

        List<String> memberList = new ArrayList<>(team.memberUuids().stream()
                .map(UUID::toString)
                .sorted()
                .toList());
        config.set("members", memberList);

        config.save(file);
    }
}