package com.eventforge.recovery;

import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.participant.snapshot.PlayerSnapshotId;
import com.eventforge.persistence.PendingRestorationsRepository;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Orchestrates durable recovery commitments and restoration for event
 * participants.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Create {@link RecoveryRecord} commitments before any participant
 *       state is modified (durable recovery intent).</li>
 *   <li>Track recovery status transitions: PENDING → RESTORING → RESTORED/FAILED.</li>
 *   <li>Provide lookup for automatic reconnect recovery
 *       ({@link #findByPlayer(UUID)}).</li>
 *   <li>Detect and report conflicts when a player has multiple unresolved
 *       records from different sessions.</li>
 *   <li>Protect against concurrent restoration per player.</li>
 * </ul>
 * <p>
 * All database operations are delegated to {@link PendingRestorationsRepository}
 * (which uses {@link com.eventforge.persistence.DatabaseExecutor} internally)
 * and never execute on the Paper server thread. All live player mutations are
 * delegated to {@link PlayerRestorationService}, which performs them on the
 * server thread via the Bukkit scheduler.
 */
public class RecoveryCoordinator implements AutoCloseable {

    private final PendingRestorationsRepository repository;
    private final PlayerRestorationService restorationService;
    private final EventForgeLogger logger;
    private final JavaPlugin plugin;

    // Tracks in-flight recovery operations by player UUID to prevent concurrency
    private final Map<UUID, CompletableFuture<Void>> activeRecoveries = new ConcurrentHashMap<>();

    public RecoveryCoordinator(PendingRestorationsRepository repository,
                               PlayerRestorationService restorationService,
                               EventForgeLogger logger,
                               JavaPlugin plugin) {
        this.repository = repository;
        this.restorationService = restorationService;
        this.logger = logger;
        this.plugin = plugin;
    }

    public CompletableFuture<List<RecoveryRecord>> createCommitments(
            UUID sessionId, Map<UUID, PlayerSnapshotId> snapshotIds) {

        List<CompletableFuture<RecoveryRecord>> futures = new ArrayList<>();
        for (Map.Entry<UUID, PlayerSnapshotId> entry : snapshotIds.entrySet()) {
            UUID playerUuid = entry.getKey();
            PlayerSnapshotId snapshotId = entry.getValue();
            futures.add(createCommitment(sessionId, playerUuid, snapshotId));
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(v -> futures.stream()
                        .map(CompletableFuture::join)
                        .collect(Collectors.toList()));
    }

    private CompletableFuture<RecoveryRecord> createCommitment(
            UUID sessionId, UUID playerUuid, PlayerSnapshotId snapshotId) {

        return CompletableFuture.supplyAsync(() -> {
            // Idempotent: INSERT OR REPLACE handles duplicate commitments
            repository.createPendingRestoration(
                    playerUuid, sessionId, snapshotId.value(), "PENDING");
            return RecoveryRecord.pending(playerUuid, sessionId, snapshotId.value());
        }, r -> plugin.getServer().getScheduler().runTaskAsynchronously(plugin, r));
    }

    public List<RecoveryRecord> findByPlayer(UUID playerUuid) {
        return repository.findPendingRestorationsByPlayer(playerUuid).stream()
                .map(this::toRecoveryRecord)
                .collect(Collectors.toList());
    }

    public List<RecoveryRecord> findByStatus(RecoveryStatus status) {
        return repository.findPendingRestorationsByStatus(status.name()).stream()
                .map(this::toRecoveryRecord)
                .collect(Collectors.toList());
    }

    public int countUnresolved() {
        return repository.findPendingRestorationsByStatus("PENDING").size()
                + repository.findPendingRestorationsByStatus("RESTORING").size();
    }

    public boolean hasUnresolvedRecovery(UUID playerUuid) {
        List<RecoveryRecord> records = findByPlayer(playerUuid);
        return records.stream().anyMatch(RecoveryRecord::isUnresolved);
    }

    public List<RecoveryRecord> detectConflict(UUID playerUuid) {
        return findByPlayer(playerUuid).stream()
                .filter(RecoveryRecord::isUnresolved)
                .collect(Collectors.toList());
    }

    public CompletableFuture<PlayerRestorationService.RestorationResult> startRestoration(
            UUID playerUuid, UUID sessionId, PlayerSnapshotId snapshotId) {

        CompletableFuture<Void> existing = activeRecoveries.get(playerUuid);
        if (existing != null && !existing.isDone()) {
            CompletableFuture<PlayerRestorationService.RestorationResult> f =
                    new CompletableFuture<>();
            f.completeExceptionally(new IllegalStateException(
                    "Recovery already in progress for player " + playerUuid));
            return f;
        }

        repository.updatePendingRestorationStatus(
                playerUuid, sessionId, "RESTORING", "RESTORING", "Restoration started");

        CompletableFuture<Void> recoveryFuture = new CompletableFuture<>();
        activeRecoveries.put(playerUuid, recoveryFuture);

        CompletableFuture<PlayerRestorationService.RestorationResult> result =
                restorationService.restorePlayer(playerUuid, snapshotId);

        result.whenComplete((res, ex) -> {
            activeRecoveries.remove(playerUuid, recoveryFuture);
            recoveryFuture.complete(null);

            if (res != null && res.isSuccessful()) {
                repository.updatePendingRestorationStatus(
                        playerUuid, sessionId, "RESTORED", null, null);
            } else {
                String errorMsg = (ex != null ? ex.getMessage()
                        : (res != null ? res.errorMessage() : "Restoration failed"));
                repository.updatePendingRestorationStatus(
                        playerUuid, sessionId, "FAILED",
                        "APPLICATION_FAILED", errorMsg);
            }
        });

        return result;
    }

    public int activeRecoveryCount() {
        return activeRecoveries.size();
    }

    /**
     * Reconcile abandoned {@code RESTORING} records left behind by a crashed
     * or restarted process. Since the previous process no longer exists, its
     * in-memory restoration operation is gone. These records are transitioned
     * back to {@code PENDING} so they can be retried on player reconnect or
     * by administrative recovery commands.
     * <p>
     * Uses an atomic conditional SQL UPDATE so only records still in
     * {@code RESTORING} are changed; records already resolved
     * ({@code RESTORED}/{@code FAILED}) are untouched.
     *
     * @return number of records reconciled
     */
    public int reconcileStaleRestoringRecords() {
        int reconciled = repository.reconcileStaleRestoringRecords();
        if (reconciled > 0 && logger != null) {
            logger.info("Startup reconciliation: " + reconciled
                    + " abandoned RESTORING record(s) returned to PENDING");
        }
        return reconciled;
    }

    /**
     * Reconcile abandoned {@code RESTORING} records for a specific player.
     *
     * @param playerUuid the player UUID
     * @return number of records reconciled for this player
     */
    public int reconcileStaleRestoringRecords(UUID playerUuid) {
        int reconciled = repository.reconcileStaleRestoringRecords(playerUuid);
        if (reconciled > 0 && logger != null) {
            logger.info("Startup reconciliation for player " + playerUuid + ": " + reconciled
                    + " abandoned RESTORING record(s) returned to PENDING");
        }
        return reconciled;
    }

    @Override
    public void close() {
        activeRecoveries.clear();
        if (logger != null) {
            logger.info("Recovery coordinator shut down");
        }
    }

    private RecoveryRecord toRecoveryRecord(
            PendingRestorationsRepository.PendingRestorationRecord prr) {
        return new RecoveryRecord(
                prr.playerUuid(),
                prr.sessionId(),
                prr.snapshotId(),
                RecoveryStatus.valueOf(prr.status()),
                Instant.ofEpochMilli(prr.createdAt()),
                Instant.ofEpochMilli(prr.updatedAt()),
                prr.failureCategory(),
                prr.failureDetails()
        );
    }
}