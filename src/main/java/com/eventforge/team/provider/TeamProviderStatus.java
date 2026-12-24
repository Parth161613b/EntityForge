package com.eventforge.team.provider;

/**
 * Represents the availability status of a TeamProvider.
 */
public enum TeamProviderStatus {

    /** Provider is available and operational. */
    AVAILABLE,

    /** Provider is not available (plugin not installed, disabled, etc.). */
    UNAVAILABLE,

    /** Provider encountered an error during initialization or operation. */
    ERROR,

    /** Provider has not been initialized yet. */
    UNKNOWN
}