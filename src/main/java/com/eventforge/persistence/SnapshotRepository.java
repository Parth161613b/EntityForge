package com.eventforge.persistence;

import com.eventforge.participant.snapshot.PlayerSnapshot;
import com.eventforge.participant.snapshot.PlayerSnapshotId;

import java.util.Optional;

/**
 * Repository for persisting and loading player snapshots.
 * <p>
 * All database operations are expected to be called from a background
 * executor, never from the main server thread.
 */
public interface SnapshotRepository {

    /**
     * Save a player snapshot to durable storage.
     *
     * @param snapshotId the snapshot ID
     * @param snapshot   the snapshot to save
     * @param payload    the serialized snapshot data
     */
    void saveSnapshot(PlayerSnapshotId snapshotId, PlayerSnapshot snapshot, byte[] payload);

    /**
     * Load a serialized snapshot payload by ID.
     *
     * @param snapshotId the snapshot ID
     * @return the payload bytes, or null if not found
     */
    byte[] loadSnapshot(PlayerSnapshotId snapshotId);

    /**
     * Check whether a snapshot exists.
     *
     * @param snapshotId the snapshot ID
     * @return true if the snapshot exists
     */
    boolean snapshotExists(PlayerSnapshotId snapshotId);

    /**
     * Update the restoration status of a snapshot.
     *
     * @param snapshotId the snapshot ID
     * @param status     the new status
     */
    void updateRestorationStatus(PlayerSnapshotId snapshotId, String status);
}