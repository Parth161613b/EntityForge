package com.eventforge.arena.service;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.geometry.ArenaBounds;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;
import com.eventforge.arena.persistence.ArenaRepository;
import com.eventforge.arena.validation.ArenaValidator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.logging.Level;

/**
 * High-level arena management service.
 * <p>
 * Coordinates between the in-memory registry, persistent repository,
 * validator, and world resolver.
 */
public class ArenaManager {

    private final JavaPlugin plugin;
    private final ArenaRegistry registry;
    private final ArenaRepository repository;
    private final ArenaValidator validator;
    private final ArenaWorldResolver worldResolver;

    public ArenaManager(JavaPlugin plugin, ArenaRegistry registry,
                        ArenaRepository repository, ArenaValidator validator,
                        ArenaWorldResolver worldResolver) {
        this.plugin = plugin;
        this.registry = registry;
        this.repository = repository;
        this.validator = validator;
        this.worldResolver = worldResolver;
    }

    public boolean createArena(ArenaId id, String displayName) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");

        if (registry.contains(id)) {
            return false;
        }

        WorldReference defaultWorld = new WorldReference(
                java.util.UUID.randomUUID(), "unknown"
        );

        Arena arena = new Arena.Builder()
                .id(id)
                .displayName(displayName)
                .world(defaultWorld)
                .build();

        try {
            repository.save(arena);
            registry.register(arena);
            plugin.getLogger().info("[EventForge] Created arena: " + id);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "[EventForge] Failed to create arena: " + id, ex);
            return false;
        }
    }

    public boolean deleteArena(ArenaId id) {
        Objects.requireNonNull(id, "Arena ID cannot be null");

        if (!registry.contains(id)) {
            return false;
        }

        try {
            repository.delete(id);
            registry.remove(id);
            plugin.getLogger().info("[EventForge] Deleted arena: " + id);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "[EventForge] Failed to delete arena: " + id, ex);
            return false;
        }
    }

    public boolean setWorld(ArenaId id, WorldReference world) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(world, "World cannot be null");

        Arena arena = registry.get(id);
        if (arena == null) {
            return false;
        }

        Arena updated = new Arena.Builder()
                .id(arena.id())
                .displayName(arena.displayName())
                .world(world)
                .bounds(arena.bounds())
                .locations(arena.locations())
                .createdAt(arena.createdAt())
                .updatedAt(java.time.Instant.now())
                .schemaVersion(arena.schemaVersion())
                .build();

        return saveArena(updated);
    }

    public boolean setBounds(ArenaId id, WorldReference world,
                             int x1, int y1, int z1, int x2, int y2, int z2) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(world, "World cannot be null");

        Arena arena = registry.get(id);
        if (arena == null) {
            return false;
        }

        ArenaBounds bounds = new ArenaBounds(world, x1, y1, z1, x2, y2, z2);

        Arena updated = new Arena.Builder()
                .id(arena.id())
                .displayName(arena.displayName())
                .world(world)
                .bounds(bounds)
                .locations(arena.locations())
                .createdAt(arena.createdAt())
                .updatedAt(java.time.Instant.now())
                .schemaVersion(arena.schemaVersion())
                .build();

        return saveArena(updated);
    }

    public boolean setLocation(ArenaId id, ArenaLocationType type, StoredLocation location) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(type, "Location type cannot be null");
        Objects.requireNonNull(location, "Location cannot be null");

        Arena arena = registry.get(id);
        if (arena == null) {
            return false;
        }

        Map<ArenaLocationType, StoredLocation> newLocations = new java.util.HashMap<>(arena.locations());
        newLocations.put(type, location);

        Arena updated = new Arena.Builder()
                .id(arena.id())
                .displayName(arena.displayName())
                .world(arena.world())
                .bounds(arena.bounds())
                .locations(newLocations)
                .createdAt(arena.createdAt())
                .updatedAt(java.time.Instant.now())
                .schemaVersion(arena.schemaVersion())
                .build();

        return saveArena(updated);
    }

    public boolean removeLocation(ArenaId id, ArenaLocationType type) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(type, "Location type cannot be null");

        Arena arena = registry.get(id);
        if (arena == null) {
            return false;
        }

        Map<ArenaLocationType, StoredLocation> newLocations = new java.util.HashMap<>(arena.locations());
        newLocations.remove(type);

        Arena updated = new Arena.Builder()
                .id(arena.id())
                .displayName(arena.displayName())
                .world(arena.world())
                .bounds(arena.bounds())
                .locations(newLocations)
                .createdAt(arena.createdAt())
                .updatedAt(java.time.Instant.now())
                .schemaVersion(arena.schemaVersion())
                .build();

        return saveArena(updated);
    }

    public com.eventforge.arena.validation.ArenaValidationResult validateArena(ArenaId id) {
        Objects.requireNonNull(id, "Arena ID cannot be null");

        Arena arena = registry.get(id);
        if (arena == null) {
            com.eventforge.arena.validation.ArenaValidationResult result =
                    new com.eventforge.arena.validation.ArenaValidationResult();
            result.add(com.eventforge.arena.validation.ArenaValidationIssue.Severity.ERROR,
                    "ARENA_NOT_FOUND", "Arena not found: " + id, "id");
            return result;
        }

        return validator.validate(arena, registry.getAll());
    }

    public List<Arena> getAllArenas() {
        return registry.getAll();
    }

    public Arena getArena(ArenaId id) {
        return registry.get(id);
    }

    public boolean containsArena(ArenaId id) {
        return registry.contains(id);
    }

    public void loadAll() {
        repository.loadAll();
        for (Arena arena : repository.getAllArenas()) {
            registry.register(arena);
        }
        plugin.getLogger().info("[EventForge] Loaded " + registry.size() + " arena(s)");
    }

    private boolean saveArena(Arena arena) {
        try {
            repository.save(arena);
            registry.update(arena);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "[EventForge] Failed to save arena: " + arena.id(), ex);
            return false;
        }
    }
}