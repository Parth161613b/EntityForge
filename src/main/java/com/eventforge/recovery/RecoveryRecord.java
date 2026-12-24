package com.eventforge.recovery;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A durable recovery commitment for a participant whose state may be modified
 * during an event session.
 * <p>
 * Identity is composite: {@code (player_uuid, session_id)}. This prevents a
 * player's pending restoration record from being silently overwritten when
 * that player participates in multiple sessions.
 * <p>
 * Every record also references the correct {@code snapshot_id} so that the
 * original player state can be retrieved and restored.
 */
public record RecoveryRecord(
        UUID playerUuid,
        UUID sessionId,
        UUID snapshotId,
        RecoveryStatus status,
        Instant createdAt,
        Instant updatedAt,
        String failureCategory,
        String failureDetails
) {

    public RecoveryRecord {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(sessionId, "Session ID cannot be null");
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");
        Objects.requireNonNull(status, "Status cannot be null");
        Objects.requireNonNull(createdAt, "Created at cannot be null");
    }

    /**
     * Create a new PENDING recovery commitment.
     */
    public static RecoveryRecord pending(UUID playerUuid, UUID sessionId, UUID snapshotId) {
        Instant now = Instant.now();
        return new RecoveryRecord(
                playerUuid, sessionId, snapshotId,
                RecoveryStatus.PENDING, now, now,
                null, null
        );
    }

    /**
     * Create a copy with status transitioned to RESTORING.
     */
    public RecoveryRecord restoring() {
        return new RecoveryRecord(
                playerUuid, sessionId, snapshotId,
                RecoveryStatus.RESTORING, createdAt, Instant.now(),
                failureCategory, failureDetails
        );
    }

    /**
     * Create a copy with status transitioned to RESTORED.
     */
    public RecoveryRecord restored() {
        return new RecoveryRecord(
                playerUuid, sessionId, snapshotId,
                RecoveryStatus.RESTORED, createdAt, Instant.now(),
                failureCategory, failureDetails
        );
    }

    /**
     * Create a copy with status transitioned to FAILED, recording the failure
     * category and details for diagnostics.
     */
    public RecoveryRecord failed(String failureCategory, String failureDetails) {
        return new RecoveryRecord(
                playerUuid, sessionId, snapshotId,
                RecoveryStatus.FAILED, createdAt, Instant.now(),
                failureCategory, failureDetails
        );
    }

    /**
     * Whether this record represents an unresolved recovery that still
     * requires attention (PENDING or RESTORING).
     */
    public boolean isUnresolved() {
        return status == RecoveryStatus.PENDING || status == RecoveryStatus.RESTORING;
    }
}