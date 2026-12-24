package com.eventforge.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

/**
 * Thread-safe in-memory registry for validated {@link BossConfig} definitions.
 * <p>
 * Provides lookup by boss ID, listing of registered definitions, duplicate
 * registration protection, and immutable collection exposure.
 */
public class BossConfigRegistry {

    private final java.util.Map<BossId, BossConfig> configs = new ConcurrentHashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * Registers a validated boss configuration.
     *
     * @param config the boss config to register
     * @return true if registered, false if a config with the same ID already exists
     */
    public boolean register(BossConfig config) {
        Objects.requireNonNull(config, "Boss config cannot be null");
        Objects.requireNonNull(config.id(), "Boss ID cannot be null");

        lock.writeLock().lock();
        try {
            if (configs.containsKey(config.id())) {
                return false;
            }
            configs.put(config.id(), config);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Retrieves a boss configuration by ID.
     *
     * @param id the boss ID
     * @return the config, or null if not found
     */
    public BossConfig get(BossId id) {
        Objects.requireNonNull(id, "Boss ID cannot be null");
        lock.readLock().lock();
        try {
            return configs.get(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Checks whether a boss ID is registered.
     *
     * @param id the boss ID
     * @return true if registered
     */
    public boolean contains(BossId id) {
        Objects.requireNonNull(id, "Boss ID cannot be null");
        lock.readLock().lock();
        try {
            return configs.containsKey(id);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns all registered boss configurations as an immutable list copy.
     *
     * @return immutable list of all configs
     */
    public List<BossConfig> getAll() {
        lock.readLock().lock();
        try {
            return java.util.Collections.unmodifiableList(new ArrayList<>(configs.values()));
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns all enabled boss configurations.
     *
     * @return immutable list of enabled configs
     */
    public List<BossConfig> getEnabled() {
        lock.readLock().lock();
        try {
            return java.util.Collections.unmodifiableList(
                    configs.values().stream()
                            .filter(BossConfig::enabled)
                            .collect(Collectors.toList())
            );
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns the total number of registered configurations.
     */
    public int size() {
        lock.readLock().lock();
        try {
            return configs.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns the number of enabled configurations.
     */
    public int enabledCount() {
        lock.readLock().lock();
        try {
            return (int) configs.values().stream().filter(BossConfig::enabled).count();
        } finally {
            lock.readLock().unlock();
        }
    }
}
