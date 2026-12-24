package com.eventforge.core;

/**
 * Lifecycle interface for all services managed by the {@link ServiceRegistry}.
 * <p>
 * Services can declare dependencies on other services. The registry ensures
 * services are initialized in dependency order and shut down in reverse order.
 */
public interface Service {

    /**
     * Unique identifier for this service.
     *
     * @return service identifier
     */
    String getId();

    /**
     * Initialize the service. Called after all dependencies are available.
     *
     * @throws Exception if initialization fails
     */
    void initialize() throws Exception;

    /**
     * Shut down the service. Called during plugin disable or service removal.
     *
     * @throws Exception if shutdown fails
     */
    void shutdown() throws Exception;

    /**
     * Returns the identifiers of services this service depends on.
     *
     * @return set of dependency service IDs
     */
    java.util.Set<String> getDependencies();
}