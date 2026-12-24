package com.eventforge.session;

/**
 * Event session state machine states.
 * <p>
 * Lifecycle: CREATED -> VALIDATING -> PREPARING -> RUNNING ->
 * COMPLETING -> COMPLETED (or CANCELLED / FAILED / RECOVERY_PENDING)
 */
public enum SessionState {
    CREATED,
    VALIDATING,
    PREPARING,
    RUNNING,
    INTERMISSION,
    COMPLETING,
    COMPLETED,
    FAILED,
    CANCELLED,
    RECOVERY_PENDING;

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == FAILED;
    }

    public boolean isActive() {
        return this == RUNNING || this == INTERMISSION || this == PREPARING;
    }
}