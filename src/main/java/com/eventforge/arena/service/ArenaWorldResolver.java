package com.eventforge.arena.service;

import com.eventforge.arena.location.WorldReference;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.UUID;

/**
 * Resolves Bukkit worlds from WorldReference (UUID + name).
 * <p>
 * World UUID is the authoritative identity. World name is used for
 * diagnostics only.
 * <p>
 * This class is designed so a later Multiverse adapter can be added
 * without changing core code.
 */
public class ArenaWorldResolver {

    private final JavaPlugin plugin;

    public ArenaWorldResolver(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Resolves a WorldReference to a Bukkit World.
     *
     * @return the World if found and loaded, or null
     */
    public World resolve(WorldReference reference) {
        Objects.requireNonNull(reference, "World reference cannot be null");

        // Try UUID first (authoritative)
        if (reference.uuid() != null) {
            World world = Bukkit.getWorld(reference.uuid());
            if (world != null) {
                return world;
            }
        }

        // Fall back to name lookup
        World worldByName = Bukkit.getWorld(reference.name());
        if (worldByName != null) {
            return worldByName;
        }

        return null;
    }

    /**
     * Checks whether a world reference points to a loaded world.
     */
    public boolean isWorldLoaded(WorldReference reference) {
        return resolve(reference) != null;
    }

    /**
     * Returns the UUID of a loaded world by name, or null.
     */
    public UUID getWorldUuid(String worldName) {
        World world = Bukkit.getWorld(worldName);
        return world != null ? world.getUID() : null;
    }
}