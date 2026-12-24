package com.eventforge.blueprint;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory blueprint registry.
 */
public class EventBlueprintRegistry {

    private final Map<EventBlueprintId, EventBlueprint> blueprints = new ConcurrentHashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    public boolean register(EventBlueprint blueprint) {
        Objects.requireNonNull(blueprint, "Blueprint cannot be null");
        Objects.requireNonNull(blueprint.id(), "Blueprint ID cannot be null");

        lock.writeLock().lock();
        try {
            if (blueprints.containsKey(blueprint.id())) {
                return false;
            }
            blueprints.put(blueprint.id(), blueprint);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean update(EventBlueprint blueprint) {
        Objects.requireNonNull(blueprint, "Blueprint cannot be null");
        Objects.requireNonNull(blueprint.id(), "Blueprint ID cannot be null");

        lock.writeLock().lock();
        try {
            if (!blueprints.containsKey(blueprint.id())) {
                return false;
            }
            blueprints.put(blueprint.id(), blueprint);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean remove(EventBlueprintId id) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");

        lock.writeLock().lock();
        try {
            return blueprints.remove(id) != null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public EventBlueprint get(EventBlueprintId id) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        lock.readLock().lock();
        try {
            return blueprints.get(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean contains(EventBlueprintId id) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        lock.readLock().lock();
        try {
            return blueprints.containsKey(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<EventBlueprint> getAll() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(blueprints.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    public int size() {
        lock.readLock().lock();
        try {
            return blueprints.size();
        } finally {
            lock.readLock().unlock();
        }
    }
}