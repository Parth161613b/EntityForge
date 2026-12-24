package com.eventforge.recovery;

/**
 * Recovery record status lifecycle.
 * <p>
 * A new recovery commitment starts as {@link #PENDING}. When a restoration
 * attempt begins, it transitions to {@link #RESTORING}. A successful
 * restoration is durably recorded as {@link #RESTORED}. A failed restoration
 * remains recoverable as {@link #FAILED}.
 * <p>
 * Transitions are intentional and explicit — status is never silently
 * overwritten. A {@code RESTORING} record that survives a process restart
 * must be reconciled before it can be retried.
 */
public enum RecoveryStatus {
    /**
     * Restoration is required but has not yet been attempted.
     */
    PENDING,
    /**
     * A restoration attempt has started but not yet completed.
     * Records left in this state after a crash require reconciliation.
     */
    RESTORING,
    /**
     * Restoration succeeded and the result was durably recorded.
     */
    RESTORED,
    /**
     * Restoration encountered an error and requires recovery or investigation.
     */
    FAILED
}