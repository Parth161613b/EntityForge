package com.eventforge.team.provider;

import com.eventforge.team.TeamSnapshot;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Registry for team providers.
 * <p>
 * Manages provider registration, lookup, and active provider selection.
 * Supports BUILTIN, explicit external provider ID, and AUTO selection.
 */
public class TeamProviderRegistry {

    private final Map<String, TeamProvider> providers = new ConcurrentHashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private String activeProviderId = "BUILTIN";
    private final Set<String> providerPriority = new java.util.LinkedHashSet<>();

    public boolean registerProvider(TeamProvider provider) {
        java.util.Objects.requireNonNull(provider, "Provider cannot be null");
        java.util.Objects.requireNonNull(provider.getProviderId(), "Provider ID cannot be null");

        lock.writeLock().lock();
        try {
            if (providers.containsKey(provider.getProviderId())) {
                return false;
            }
            providers.put(provider.getProviderId(), provider);

            if (providers.size() == 1 && "BUILTIN".equals(provider.getProviderId())) {
                activeProviderId = "BUILTIN";
            }
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean unregisterProvider(String providerId) {
        java.util.Objects.requireNonNull(providerId, "Provider ID cannot be null");

        lock.writeLock().lock();
        try {
            TeamProvider removed = providers.remove(providerId);
            if (removed == null) {
                return false;
            }

            if (providerId.equals(activeProviderId)) {
                activeProviderId = providers.containsKey("BUILTIN") ? "BUILTIN"
                        : (providers.isEmpty() ? null : providers.keySet().iterator().next());
            }
            providerPriority.remove(providerId);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public TeamProvider getProvider(String providerId) {
        java.util.Objects.requireNonNull(providerId, "Provider ID cannot be null");
        lock.readLock().lock();
        try {
            return providers.get(providerId);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Collection<TeamProvider> getProviders() {
        lock.readLock().lock();
        try {
            return Collections.unmodifiableCollection(new ArrayList<>(providers.values()));
        } finally {
            lock.readLock().unlock();
        }
    }

    public String getActiveProviderId() {
        lock.readLock().lock();
        try {
            return activeProviderId;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void setActiveProvider(String providerId) {
        java.util.Objects.requireNonNull(providerId, "Provider ID cannot be null");
        lock.writeLock().lock();
        try {
            if (!providers.containsKey(providerId)) {
                throw new IllegalArgumentException("Provider not registered: " + providerId);
            }
            activeProviderId = providerId;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public TeamProvider getActiveProvider() {
        lock.readLock().lock();
        try {
            if (activeProviderId == null) {
                return null;
            }
            return providers.get(activeProviderId);
        } finally {
            lock.readLock().unlock();
        }
    }

    public void setProviderPriority(List<String> priority) {
        java.util.Objects.requireNonNull(priority, "Priority list cannot be null");
        lock.writeLock().lock();
        try {
            providerPriority.clear();
            providerPriority.addAll(priority);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String selectAutoProvider() {
        lock.readLock().lock();
        try {
            List<String> available = providers.entrySet().stream()
                    .filter(e -> e.getValue().isAvailable())
                    .map(Map.Entry::getKey)
                    .toList();

            if (available.isEmpty()) {
                return null;
            }

            if (available.size() == 1) {
                return available.get(0);
            }

            for (String preferred : providerPriority) {
                if (available.contains(preferred)) {
                    return preferred;
                }
            }

            if (available.contains("BUILTIN")) {
                return "BUILTIN";
            }

            return available.get(0);
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean isRegistered(String providerId) {
        java.util.Objects.requireNonNull(providerId, "Provider ID cannot be null");
        lock.readLock().lock();
        try {
            return providers.containsKey(providerId);
        } finally {
            lock.readLock().unlock();
        }
    }
}