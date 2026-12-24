package com.eventforge.arena.persistence;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.geometry.ArenaBounds;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.UUID;

/**
 * Serializes and deserializes Arena instances to/from YAML configuration.
 * <p>
 * Handles conversion between immutable value objects and Bukkit YAML
 * configuration sections without holding live Bukkit objects.
 */
public class ArenaSerializer {

    private static final int SCHEMA_VERSION = 1;

    public Arena deserialize(File file) throws IOException {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        String idStr = config.getString("id");
        if (idStr == null || idStr.isBlank()) {
            throw new IOException("Arena file missing 'id' field: " + file.getName());
        }

        ArenaId id = ArenaId.of(idStr);
        String displayName = config.getString("display-name", id.value());

        ConfigurationSection worldSection = config.getConfigurationSection("world");
        UUID worldUuid;
        String worldName;
        if (worldSection != null) {
            String uuidStr = worldSection.getString("uuid");
            worldName = worldSection.getString("name", "unknown");
            worldUuid = uuidStr != null ? UUID.fromString(uuidStr) : null;
        } else {
            worldUuid = null;
            worldName = "unknown";
        }
        WorldReference world = new WorldReference(worldUuid, worldName);

        ArenaBounds bounds = deserializeBounds(config, world);
        Map<ArenaLocationType, StoredLocation> locations = deserializeLocations(config);
        int schemaVersion = config.getInt("schema-version", 1);
        Instant createdAt = Instant.ofEpochMilli(config.getLong("created-at", System.currentTimeMillis()));
        Instant updatedAt = Instant.ofEpochMilli(config.getLong("updated-at", System.currentTimeMillis()));

        return new Arena.Builder()
                .id(id)
                .displayName(displayName)
                .world(world)
                .bounds(bounds)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .schemaVersion(schemaVersion)
                .build();
    }

    private ArenaBounds deserializeBounds(YamlConfiguration config, WorldReference world) {
        ConfigurationSection boundsSection = config.getConfigurationSection("bounds");
        if (boundsSection == null) {
            return null;
        }
        ConfigurationSection pos1 = boundsSection.getConfigurationSection("pos1");
        ConfigurationSection pos2 = boundsSection.getConfigurationSection("pos2");
        if (pos1 == null || pos2 == null) {
            return null;
        }
        try {
            int x1 = pos1.getInt("x");
            int y1 = pos1.getInt("y");
            int z1 = pos1.getInt("z");
            int x2 = pos2.getInt("x");
            int y2 = pos2.getInt("y");
            int z2 = pos2.getInt("z");
            return new ArenaBounds(world, x1, y1, z1, x2, y2, z2);
        } catch (Exception ex) {
            return null;
        }
    }

    private Map<ArenaLocationType, StoredLocation> deserializeLocations(YamlConfiguration config) {
        Map<ArenaLocationType, StoredLocation> locations = new HashMap<>();
        ConfigurationSection locationsSection = config.getConfigurationSection("locations");
        if (locationsSection == null) {
            return locations;
        }
        for (String key : locationsSection.getKeys(false)) {
            ConfigurationSection locSection = locationsSection.getConfigurationSection(key);
            if (locSection != null) {
                try {
                    ArenaLocationType type = ArenaLocationType.fromYamlKey(key);
                    StoredLocation loc = deserializeLocation(locSection);
                    if (loc != null) {
                        locations.put(type, loc);
                    }
                } catch (IllegalArgumentException ex) {
                    // Skip unknown location types
                }
            }
        }
        return locations;
    }

    private StoredLocation deserializeLocation(ConfigurationSection section) {
        String uuidStr = section.getString("world-uuid");
        String worldName = section.getString("world-name", "unknown");
        UUID worldUuid = uuidStr != null ? UUID.fromString(uuidStr) : null;
        double x = section.getDouble("x");
        double y = section.getDouble("y");
        double z = section.getDouble("z");
        float yaw = (float) section.getDouble("yaw", 0);
        float pitch = (float) section.getDouble("pitch", 0);
        return new StoredLocation(worldUuid, worldName, x, y, z, yaw, pitch);
    }

    public void serialize(Arena arena, File file) throws IOException {
        YamlConfiguration config = new YamlConfiguration();

        config.set("schema-version", SCHEMA_VERSION);
        config.set("id", arena.id().value());
        config.set("display-name", arena.displayName());
        config.set("created-at", arena.createdAt().toEpochMilli());
        config.set("updated-at", arena.updatedAt().toEpochMilli());

        config.set("world.uuid", arena.world().uuid().toString());
        config.set("world.name", arena.world().name());

        if (arena.bounds() != null) {
            ArenaBounds bounds = arena.bounds();
            config.set("bounds.pos1.x", bounds.minX());
            config.set("bounds.pos1.y", bounds.minY());
            config.set("bounds.pos1.z", bounds.minZ());
            config.set("bounds.pos2.x", bounds.maxX());
            config.set("bounds.pos2.y", bounds.maxY());
            config.set("bounds.pos2.z", bounds.maxZ());
        }

        for (var entry : arena.locations().entrySet()) {
            ArenaLocationType type = entry.getKey();
            StoredLocation loc = entry.getValue();
            String prefix = "locations." + type.getYamlKey();
            config.set(prefix + ".world-uuid", loc.worldUuid().toString());
            config.set(prefix + ".world-name", loc.worldName());
            config.set(prefix + ".x", loc.x());
            config.set(prefix + ".y", loc.y());
            config.set(prefix + ".z", loc.z());
            config.set(prefix + ".yaw", loc.yaw());
            config.set(prefix + ".pitch", loc.pitch());
        }

        config.save(file);
    }
}