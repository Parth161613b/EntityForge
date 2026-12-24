package com.eventforge.arena.service;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.geometry.ArenaBounds;
import com.eventforge.arena.geometry.ArenaOverlapDetector;
import com.eventforge.arena.validation.ArenaValidator;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory arena registry.
 * <p>
 * Manages arena definitions with read-write locking for concurrent access.
 * Read operations are concurrent; write operations are exclusive.
 */
public class ArenaRegistry {

    private final Map<ArenaId, Arena> arenas = new ConcurrentHashMap<>();
    private final ArenaOverlapDetector overlapDetector = new ArenaOverlapDetector();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final ArenaValidator validator;

    public ArenaRegistry(ArenaValidator validator) {
        this.validator = validator;
    }

    /**
     * Registers an arena. Returns true if the arena was added (new ID).
     * Returns false if an arena with the same ID already exists.
     */
    public boolean register(Arena arena) {
        Objects.requireNonNull(arena, "Arena cannot be null");
        Objects.requireNonNull(arena.id(), "Arena ID cannot be null");

        lock.writeLock().lock();
        try {
            if (arenas.containsKey(arena.id())) {
                return false;
            }
            arenas.put(arena.id(), arena);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Updates an existing arena. Returns true if updated, false if not found.
     */
    public boolean update(Arena arena) {
        Objects.requireNonNull(arena, "Arena cannot be null");
        Objects.requireNonNull(arena.id(), "Arena ID cannot be null");

        lock.writeLock().lock();
        try {
            if (!arenas.containsKey(arena.id())) {
                return false;
            }
            arenas.put(arena.id(), arena);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Removes an arena by ID. Returns true if removed.
     */
    public boolean remove(ArenaId id) {
        Objects.requireNonNull(id, "Arena ID cannot be null");

        lock.writeLock().lock();
        try {
            return arenas.remove(id) != null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Returns an arena by ID, or null if not found.
     */
    public Arena get(ArenaId id) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        lock.readLock().lock();
        try {
            return arenas.get(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns whether an arena with the given ID exists.
     */
    public boolean contains(ArenaId id) {
        Objects.requireNonNull(id, "Arena ID cannot be null");
        lock.readLock().lock();
        try {
            return arenas.containsKey(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns all arenas.
     */
    public List<Arena> getAll() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(arenas.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns the number of registered arenas.
     */
    public int size() {
        lock.readLock().lock();
        try {
            return arenas.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Checks whether the given bounds overlap with any registered arena
     * (excluding the arena with the given ID, if provided).
     */
    public Set<ArenaId> findOverlapping(ArenaId excludeId, com.eventforge.arena.geometry.ArenaBounds bounds) {
        lock.readLock().lock();
        try {
            return overlapDetector.findOverlaps(bounds, new ArrayList<>(arenas.values()))
                    .stream()
                    .map(ArenaId::of)
                    .filter(id -> excludeId == null || !id.equals(excludeId))
                    .collect(java.util.stream.Collectors.toSet());
        } finally {
            lock.readLock().unlock();
        }
    }
}