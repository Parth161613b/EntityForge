package com.eventforge.session;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.geometry.ArenaOverlapDetector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Manages arena locks for event sessions.
 * <p>
 * Ensures that two physically overlapping arenas cannot run events
 * simultaneously, and enforces the global session limit.
 */
public class ArenaLockManager {

    private final ConfigProvider configProvider;
    private final ArenaManager arenaManager;
    private final ArenaOverlapDetector overlapDetector;

    private final Map<ArenaId, String> arenaLocks = new ConcurrentHashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    public ArenaLockManager(ConfigProvider configProvider, ArenaManager arenaManager) {
        this.configProvider = configProvider;
        this.arenaManager = arenaManager;
        this.overlapDetector = new ArenaOverlapDetector();
    }

    /**
     * Attempts to acquire an arena lock for a session.
     * <p>
     * Checks: arena exists, not already locked, no overlapping arena
     * is locked, and global session limit is not exceeded.
     *
     * @return true if the lock was acquired, false otherwise
     */
    public boolean acquireLock(ArenaId arenaId, com.eventforge.blueprint.EventBlueprintId blueprintId) {
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(blueprintId, "Blueprint ID cannot be null");

        lock.writeLock().lock();
        try {
            // Check if already locked
            if (arenaLocks.containsKey(arenaId)) {
                return false;
            }

            // Check for overlapping locked arenas
            com.eventforge.arena.Arena arena = arenaManager.getArena(arenaId);
            if (arena == null || arena.bounds() == null) {
                return false;
            }

            List<com.eventforge.arena.Arena> allArenas = arenaManager.getAllArenas();
            for (com.eventforge.arena.Arena other : allArenas) {
                if (other.id().equals(arenaId)) continue;
                if (other.bounds() == null) continue;
                if (arena.bounds().intersects(other.bounds())) {
                    if (arenaLocks.containsKey(other.id())) {
                        return false;
                    }
                }
            }

            // Check global session limit
            int globalLimit = configProvider.getGlobalSessionLimit();
            if (arenaLocks.size() >= globalLimit) {
                return false;
            }

            arenaLocks.put(arenaId, blueprintId.value() != null ? blueprintId.value() : arenaId.value());
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Releases an arena lock.
     */
    public boolean releaseLock(ArenaId arenaId) {
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        lock.writeLock().lock();
        try {
            return arenaLocks.remove(arenaId) != null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Returns the session ID holding the lock on an arena, or null if unlocked.
     */
    public String getLockOwner(ArenaId arenaId) {
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        lock.readLock().lock();
        try {
            return arenaLocks.get(arenaId);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns whether an arena is currently locked.
     */
    public boolean isLocked(ArenaId arenaId) {
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        lock.readLock().lock();
        try {
            return arenaLocks.containsKey(arenaId);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Returns all currently locked arena IDs.
     */
    public Set<ArenaId> getLockedArenas() {
        lock.readLock().lock();
        try {
            return Collections.unmodifiableSet(new HashSet<>(arenaLocks.keySet()));
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Reconciles locks after a crash or restart.
     * Removes locks for arenas that no longer have active sessions.
     */
    public void reconcileLocks(Collection<SessionId> activeSessionIds) {
        lock.writeLock().lock();
        try {
            Set<ArenaId> toRemove = new HashSet<>();
            for (Map.Entry<ArenaId, String> entry : arenaLocks.entrySet()) {
                boolean sessionActive = activeSessionIds.stream()
                        .anyMatch(s -> s.toString().equals(entry.getValue()));
                if (!sessionActive) {
                    toRemove.add(entry.getKey());
                }
            }
            toRemove.forEach(arenaLocks::remove);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Releases all locks (called during shutdown).
     */
    public void releaseAllLocks() {
        lock.writeLock().lock();
        try {
            arenaLocks.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public int getLockedCount() {
        lock.readLock().lock();
        try {
            return arenaLocks.size();
        } finally {
            lock.readLock().unlock();
        }
    }
}