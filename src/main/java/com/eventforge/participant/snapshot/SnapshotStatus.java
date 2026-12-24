package com.eventforge.participant.snapshot;

/**
 * Snapshot persistence state lifecycle.
 * <p>
 * States:
 * <ul>
 *   <li>CAPTURED - Snapshot captured from player state, not yet persisted</li>
 *   <li>PERSISTING - Snapshot is being written to database</li>
 *   <li>PERSISTED - Snapshot durably stored</li>
 *   <li>RESTORE_PENDING - Snapshot queued for restoration</li>
 *   <li>RESTORING - Snapshot is being restored to player</li>
 *   <li>RESTORED - Snapshot successfully restored</li>
 *   <li>FAILED - Snapshot persistence or restoration failed</li>
 * </ul>
 */
public enum SnapshotStatus {
    CAPTURED,
    PERSISTING,
    PERSISTED,
    RESTORE_PENDING,
    RESTORING,
    RESTORED,
    FAILED
}