package com.eventforge.boss;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents ONE individual spawned boss entity instance.
 * <p>
 * A boss configuration is a reusable definition. A {@link BossInstance}
 * is one actual spawned entity. Multiple instances of the same boss
 * definition can exist simultaneously, each independently trackable.
 * <p>
 * All instance state transitions are controlled by {@link BossManager}.
 * Location getters return defensive copies to prevent external mutation
 * of the internal mutable {@link Location}.
 */
public final class BossInstance {

    /**
     * Lifecycle state of a boss instance.
     */
    public enum State {
        /** Instance is actively spawned in the world. */
        ACTIVE,
        /** Instance's entity has died. */
        DEFEATED,
        /** Instance's entity has been removed from the world. */
        REMOVED,
        /** Instance was cleaned up during plugin shutdown. */
        SHUTDOWN
    }

    private final UUID entityUuid;
    private final BossId bossId;
    private final BossConfig config;
    private volatile org.bukkit.entity.Mob entity;
    private final Location spawnLocation;
    private final Instant spawnTimestamp;
    private volatile State state;

    BossInstance(UUID entityUuid, BossId bossId, BossConfig config,
                 org.bukkit.entity.Mob entity, Location spawnLocation) {
        this.entityUuid = Objects.requireNonNull(entityUuid, "Entity UUID cannot be null");
        this.bossId = Objects.requireNonNull(bossId, "Boss ID cannot be null");
        this.config = Objects.requireNonNull(config, "Boss config cannot be null");
        this.entity = Objects.requireNonNull(entity, "Entity cannot be null");
        // Defensively copy the spawn location
        this.spawnLocation = spawnLocation.clone();
        this.spawnTimestamp = Instant.now();
        this.state = State.ACTIVE;
    }

    /**
     * Returns the unique UUID of the spawned entity.
     * This is the actual entity UUID and never changes.
     */
    public UUID entityUuid() {
        return entityUuid;
    }

    /**
     * Returns the boss ID. Never changes after construction.
     */
    public BossId bossId() {
        return bossId;
    }

    /**
     * Returns the boss configuration used for spawning. Immutable.
     */
    public BossConfig config() {
        return config;
    }

    /**
     * Returns the runtime {@link Mob} entity reference, or null if the
     * entity is no longer valid/loaded.
     * <p>
     * All access to this reference must occur on the server thread.
     */
    public org.bukkit.entity.Mob entity() {
        return entity;
    }

    /**
     * Returns a defensive copy of the spawn location.
     * The returned copy is safe to modify without affecting internal state.
     */
    public Location spawnLocation() {
        return spawnLocation.clone();
    }

    /**
     * Returns the instant when this instance was spawned.
     */
    public Instant spawnTimestamp() {
        return spawnTimestamp;
    }

    /**
     * Returns the current lifecycle state.
     */
    public State state() {
        return state;
    }

    /**
     * Returns true if the instance is in ACTIVE state.
     */
    public boolean isActive() {
        return state == State.ACTIVE;
    }

    /**
     * Marks this instance as DEFEATED (entity died).
     * Only valid transitions from ACTIVE are allowed.
     *
     * @return true if the transition was applied, false if already terminal
     */
    boolean markDefeated() {
        if (state == State.ACTIVE) {
            state = State.DEFEATED;
            this.entity = null;
            return true;
        }
        return false;
    }

    /**
     * Marks this instance as REMOVED (entity removed from world).
     * Only valid transitions from ACTIVE are allowed.
     *
     * @return true if the transition was applied, false if already terminal
     */
    boolean markRemoved() {
        if (state == State.ACTIVE) {
            state = State.REMOVED;
            this.entity = null;
            return true;
        }
        return false;
    }

    /**
     * Marks this instance as SHUTDOWN (plugin disable cleanup).
     * Can be called from any state.
     *
     * @return true if the transition changed state, false if already SHUTDOWN
     */
    boolean markShutdown() {
        if (state != State.SHUTDOWN) {
            state = State.SHUTDOWN;
            this.entity = null;
            return true;
        }
        return false;
    }

    /**
     * Updates the internal entity reference.
     * Called only by BossManager on the server thread.
     */
    void setEntity(org.bukkit.entity.Mob entity) {
        this.entity = entity;
    }

    /**
     * Returns true if the referenced entity is still valid (not dead/removed).
     */
    public boolean isEntityValid() {
        return entity != null && entity.isValid();
    }

    @Override
    public String toString() {
        return "BossInstance{" +
                "entityUuid=" + entityUuid +
                ", bossId=" + bossId +
                ", state=" + state +
                '}';
    }
}