package com.eventforge.core;

import com.eventforge.util.EventForgeLogger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Central registry for EventForge services.
 * <p>
 * Manages service lifecycle: registration, retrieval, and shutdown.
 * All service access is thread-safe.
 */
public class ServiceRegistry {

    private final Map<String, Object> services = new ConcurrentHashMap<>();
    private final Map<String, Class<?>> serviceTypes = new ConcurrentHashMap<>();
    private final EventForgeLogger logger;
    private boolean shutdown = false;

    public ServiceRegistry() {
        this.logger = null;
    }

    public ServiceRegistry(EventForgeLogger logger) {
        this.logger = logger;
    }

    /**
     * Registers a service instance.
     *
     * @param type   service class
     * @param service service instance
     * @param <S>    service type
     */
    public <S> void register(Class<S> type, S service) {
        if (shutdown) {
            throw new IllegalStateException("Cannot register service: registry is shutting down");
        }
        String id = type.getName();
        services.put(id, service);
        serviceTypes.put(id, type);
        if (logger != null) {
            logger.fine("Service registered: " + id + " (" + type.getName() + ")");
        }
    }

    /**
     * Retrieves a registered service by type.
     *
     * @param type service class
     * @param <S>  service type
     * @return the service instance
     * @throws IllegalStateException if service is not registered
     */
    @SuppressWarnings("unchecked")
    public <S> S get(Class<S> type) {
        String id = type.getName();
        Object service = services.get(id);
        if (service == null) {
            throw new IllegalStateException("Service not registered: " + type.getName());
        }
        return type.cast(service);
    }

    /**
     * Retrieves a registered service by ID (class name).
     *
     * @param id service identifier (class name)
     * @return the service instance
     * @throws IllegalStateException if service is not found
     */
    public Object getById(String id) {
        Object service = services.get(id);
        if (service == null) {
            throw new IllegalStateException("Service not found: " + id);
        }
        return service;
    }

    /**
     * Shuts down all services.
     * Idempotent: safe to call multiple times.
     */
    public void shutdownAll() {
        if (shutdown) {
            return;
        }
        shutdown = true;

        for (Map.Entry<String, Object> entry : services.entrySet()) {
            String id = entry.getKey();
            Object service = entry.getValue();
            try {
                if (logger != null) {
                    logger.fine("Shutting down service: " + id);
                }
                if (service instanceof AutoCloseable closeable) {
                    closeable.close();
                }
            } catch (Exception ex) {
                if (logger != null) {
                    logger.log(Level.WARNING, "Error shutting down service: " + id, ex);
                } else {
                    java.util.logging.Logger.getGlobal().log(Level.WARNING, "Error shutting down service: " + id, ex);
                }
            }
        }
        services.clear();
        serviceTypes.clear();
    }

    /**
     * Returns the number of registered services.
     *
     * @return service count
     */
    public int size() {
        return services.size();
    }

    /**
     * Returns whether the registry is shut down.
     *
     * @return true if shut down
     */
    public boolean isShutdown() {
        return shutdown;
    }

    /**
     * Checks if a service of the given type is registered.
     *
     * @param type service class
     * @return true if registered
     */
    public boolean isRegistered(Class<?> type) {
        return services.containsKey(type.getName());
    }
}