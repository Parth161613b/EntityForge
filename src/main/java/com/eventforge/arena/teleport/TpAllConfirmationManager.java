package com.eventforge.arena.teleport;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages tpall confirmation operations.
 * <p>
 * When the eligible target count exceeds a threshold, the issuer must
 * confirm the operation with /ef tpall <arena> confirm.
 * <p>
 * Confirmations are bound to the issuer UUID, target arena ID, and the
 * exact eligible target set, with a short expiration time.
 */
public class TpAllConfirmationManager {

    private final int confirmationThreshold;
    private final long confirmationTimeoutSeconds;
    private final Map<String, PendingConfirmation> pendingConfirmations = new ConcurrentHashMap<>();

    public TpAllConfirmationManager(int confirmationThreshold, long confirmationTimeoutSeconds) {
        this.confirmationThreshold = confirmationThreshold;
        this.confirmationTimeoutSeconds = confirmationTimeoutSeconds;
    }

    /**
     * Checks whether confirmation is required for the given target count.
     */
    public boolean isConfirmationRequired(int eligibleTargetCount) {
        return eligibleTargetCount >= confirmationThreshold;
    }

    /**
     * Creates a pending confirmation for a tpall operation.
     *
     * @return a confirmation token that must be presented with /ef tpall <arena> confirm
     */
    public String createConfirmation(String issuerUuid, String arenaId,
                                     Set<String> targetPlayerUuids) {
        Objects.requireNonNull(issuerUuid, "Issuer UUID cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(targetPlayerUuids, "Target player UUIDs cannot be null");

        String token = UUID.randomUUID().toString();
        PendingConfirmation confirmation = new PendingConfirmation(
                issuerUuid, arenaId, targetPlayerUuids, Instant.now()
        );
        pendingConfirmations.put(token, confirmation);
        return token;
    }

    /**
     * Validates a confirmation token and returns the pending confirmation if valid.
     * Removes the confirmation after validation (one-time use).
     *
     * @return the pending confirmation if valid, or null if invalid/expired
     */
    public PendingConfirmation consumeConfirmation(String token, String issuerUuid, String arenaId) {
        Objects.requireNonNull(token, "Token cannot be null");
        Objects.requireNonNull(issuerUuid, "Issuer UUID cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        PendingConfirmation confirmation = pendingConfirmations.remove(token);
        if (confirmation == null) {
            return null;
        }

        // Check issuer matches
        if (!confirmation.issuerUuid().equals(issuerUuid)) {
            return null;
        }

        // Check arena matches
        if (!confirmation.arenaId().equals(arenaId)) {
            return null;
        }

        // Check expiration
        Instant expiry = confirmation.requestedAt().plusSeconds(confirmationTimeoutSeconds);
        if (Instant.now().isAfter(expiry)) {
            return null;
        }

        return confirmation;
    }

    /**
     * Returns whether the given target set matches the confirmed set.
     */
    public boolean targetSetMatches(PendingConfirmation confirmation, Set<String> currentTargets) {
        Objects.requireNonNull(confirmation, "Confirmation cannot be null");
        Objects.requireNonNull(currentTargets, "Current targets cannot be null");
        return confirmation.targetPlayerUuids().equals(currentTargets);
    }

    /**
     * Cleans up expired confirmations.
     */
    public void cleanupExpired() {
        Instant now = Instant.now();
        pendingConfirmations.entrySet().removeIf(entry -> {
            Instant expiry = entry.getValue().requestedAt().plusSeconds(confirmationTimeoutSeconds);
            return now.isAfter(expiry);
        });
    }

    /**
     * Returns the number of pending confirmations.
     */
    public int pendingCount() {
        return pendingConfirmations.size();
    }

    /**
     * Clears all pending confirmations (called during shutdown).
     */
    public void clearAll() {
        pendingConfirmations.clear();
    }

    /**
     * Represents a pending tpall confirmation.
     */
    public record PendingConfirmation(
            String issuerUuid,
            String arenaId,
            Set<String> targetPlayerUuids,
            Instant requestedAt
    ) {
        public PendingConfirmation {
            Objects.requireNonNull(issuerUuid, "Issuer UUID cannot be null");
            Objects.requireNonNull(arenaId, "Arena ID cannot be null");
            Objects.requireNonNull(targetPlayerUuids, "Target player UUIDs cannot be null");
            Objects.requireNonNull(requestedAt, "Requested at cannot be null");
        }
    }
}