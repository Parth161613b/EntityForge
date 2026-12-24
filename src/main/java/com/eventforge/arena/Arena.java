package com.eventforge.arena;

import com.eventforge.arena.geometry.ArenaBounds;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable arena value object.
 * <p>
 * Represents a complete arena definition including boundaries, spawn
 * locations, and metadata. All locations are stored as immutable
 * value objects, not live Bukkit objects.
 */
public record Arena(
        ArenaId id,
        String displayName,
        WorldReference world,
        ArenaBounds bounds,
        Map<ArenaLocationType, StoredLocation> locations,
        Instant createdAt,
        Instant updatedAt,
        int schemaVersion
) {

    public Arena {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");
        Objects.requireNonNull(world, "World reference cannot be null");
        // Record components are final; validate only, do not reassign
        // Default values handled by builder
    }

    public Optional<StoredLocation> lobby() {
        return Optional.ofNullable(locations.get(ArenaLocationType.LOBBY));
    }

    public Optional<StoredLocation> defaultSpawn() {
        return Optional.ofNullable(locations.get(ArenaLocationType.DEFAULT));
    }

    public Optional<StoredLocation> exit() {
        return Optional.ofNullable(locations.get(ArenaLocationType.EXIT));
    }

    public Optional<StoredLocation> spectator() {
        return Optional.ofNullable(locations.get(ArenaLocationType.SPECTATOR));
    }

    public Optional<StoredLocation> boss() {
        return Optional.ofNullable(locations.get(ArenaLocationType.BOSS));
    }

    public Optional<StoredLocation> celebration() {
        return Optional.ofNullable(locations.get(ArenaLocationType.CELEBRATION));
    }

    public boolean hasBounds() {
        return bounds != null;
    }

    public boolean hasLobby() {
        return locations.containsKey(ArenaLocationType.LOBBY);
    }

    public boolean hasDefaultSpawn() {
        return locations.containsKey(ArenaLocationType.DEFAULT);
    }

    public static class Builder {
        private ArenaId id;
        private String displayName;
        private WorldReference world;
        private ArenaBounds bounds;
        private final Map<ArenaLocationType, StoredLocation> locations = new java.util.HashMap<>();
        private Instant createdAt;
        private Instant updatedAt;
        private int schemaVersion = 1;

        public Builder id(ArenaId id) {
            this.id = id;
            return this;
        }

        public Builder displayName(String displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder world(WorldReference world) {
            this.world = world;
            return this;
        }

        public Builder bounds(ArenaBounds bounds) {
            this.bounds = bounds;
            return this;
        }

        public Builder location(ArenaLocationType type, StoredLocation location) {
            this.locations.put(type, location);
            return this;
        }

        public Builder locations(Map<ArenaLocationType, StoredLocation> locationMap) {
            this.locations.putAll(locationMap);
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

        public Builder schemaVersion(int schemaVersion) {
            this.schemaVersion = schemaVersion;
            return this;
        }

        public Arena build() {
            Map<ArenaLocationType, StoredLocation> locs = locations.isEmpty()
                    ? Collections.emptyMap()
                    : Collections.unmodifiableMap(new java.util.HashMap<>(locations));
            return new Arena(id, displayName, world, bounds,
                    locs,
                    createdAt != null ? createdAt : Instant.now(),
                    updatedAt != null ? updatedAt : Instant.now(),
                    schemaVersion > 0 ? schemaVersion : 1);
        }
    }
}