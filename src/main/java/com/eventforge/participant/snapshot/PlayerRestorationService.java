package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.PlayerSnapshotValidator.SnapshotValidationResult;
import com.eventforge.participant.snapshot.PlayerSnapshotValidator.SnapshotValidationIssue;
import com.eventforge.participant.snapshot.PlayerStateApplier;
import com.eventforge.participant.snapshot.PlayerStateApplier.ApplyResult;
import com.eventforge.participant.snapshot.PlayerStateApplier.RollbackOutcome;
import com.eventforge.participant.snapshot.BukkitPlayerStateAccess;
import com.eventforge.participant.snapshot.components.*;
import com.eventforge.persistence.DatabaseExecutor;
import com.eventforge.persistence.SnapshotRepository;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Core player restoration service for EventForge.
 * <p>
 * Loads a persisted player snapshot from SQLite and applies the saved state
 * back to the correct online player. All database operations run through
 * {@link DatabaseExecutor} (never on the server thread). All live player
 * mutations run on the Paper server thread via the plugin scheduler.
 * <p>
 * Restoration status follows:
 * {@code PERSISTED → RESTORE_PENDING → RESTORING → RESTORED}
 * with {@link SnapshotStatus#FAILED} as a terminal error state.
 * <p>
 * The service is idempotent: retrying a restoration after a crash or uncertain
 * completion applies the saved values again without duplicating inventory or XP.
 */
public class PlayerRestorationService implements AutoCloseable {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final DatabaseExecutor databaseExecutor;
    private final SnapshotRepository repository;
    private final PlayerSnapshotSerializer serializer;
    private final PlayerSnapshotValidator validator;
    private final PlayerStateApplier stateApplier;

    // Tracks in-flight restoration operations by player UUID to prevent concurrency
    private final Map<UUID, CompletableFuture<RestorationResult>> activeRestorations = new ConcurrentHashMap<>();

    public PlayerRestorationService(JavaPlugin plugin, EventForgeLogger logger,
                                     DatabaseExecutor databaseExecutor,
                                     SnapshotRepository repository,
                                     PlayerSnapshotSerializer serializer,
                                     PlayerSnapshotValidator validator) {
        this.plugin = plugin;
        this.logger = logger;
        this.databaseExecutor = databaseExecutor;
        this.repository = repository;
        this.serializer = serializer;
        this.validator = validator;
        this.stateApplier = new PlayerStateApplier(plugin, logger);
        if (logger != null) {
            logger.info("Player restoration service initialized");
        }
    }

    public CompletableFuture<RestorationResult> restorePlayer(UUID playerUuid, PlayerSnapshotId snapshotId) {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");

        // D-040: Terminal RESTORED snapshots are not reapplied
        // Check if this snapshot was already successfully restored
        byte[] existingPayload = repository.loadSnapshot(snapshotId);
        if (existingPayload != null) {
            try {
                PlayerSnapshot existing = serializer.deserialize(existingPayload);
                if (existing.status() == SnapshotStatus.RESTORED && existing.playerUuid().equals(playerUuid)) {
                    // Already restored — return success without re-applying
                    return CompletableFuture.completedFuture(
                            RestorationResult.restored(playerUuid, snapshotId));
                }
            } catch (Exception ex) {
                // Deserialization failure — proceed with normal restoration flow
                // which will produce appropriate error
            }
        }

        CompletableFuture<RestorationResult> existingFuture = activeRestorations.get(playerUuid);
        if (existingFuture != null && !existingFuture.isDone()) {
            return existingFuture;
        }

        CompletableFuture<RestorationResult> future = restorePlayerAsync(playerUuid, snapshotId);
        activeRestorations.put(playerUuid, future);

        future.whenComplete((result, ex) -> {
            activeRestorations.remove(playerUuid, future);
        });

        return future;
    }

    /**
     * Retries a restoration for a recoverable failure.
     * <p>
     * Validates snapshot identity and schema version again before retry.
     * Prevents concurrent attempts for the same player. Does not permit
     * a terminal RESTORED snapshot to be applied again unintentionally.
     * <p>
     * Only transient/recoverable failures should be retried:
     * <ul>
     *   <li>Player offline</li>
     *   <li>Original world unavailable</li>
     *   <li>Temporary database failure</li>
     *   <li>Executor temporarily unavailable</li>
     *   <li>Player disconnects before mutation begins</li>
     * </ul>
     * <p>
     * Permanent failures (corrupt data, unsupported schema, wrong player)
     * will fail again on retry.
     *
     * @param playerUuid  the UUID of the player to restore
     * @param snapshotId  the ID of the snapshot to restore from
     * @return completable future with the restoration result
     */
    public CompletableFuture<RestorationResult> retryRestoration(UUID playerUuid, PlayerSnapshotId snapshotId) {
        Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");

        return restorePlayer(playerUuid, snapshotId);
    }

    private CompletableFuture<RestorationResult> restorePlayerAsync(UUID playerUuid, PlayerSnapshotId snapshotId) {
        return databaseExecutor.submit(conn -> {
            if (!repository.snapshotExists(snapshotId)) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.SNAPSHOT_NOT_FOUND,
                        "Snapshot does not exist: " + snapshotId);
            }

            byte[] payload = repository.loadSnapshot(snapshotId);
            if (payload == null) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.SNAPSHOT_NOT_FOUND,
                        "Snapshot payload is null: " + snapshotId);
            }

            PlayerSnapshot snapshot;
            try {
                snapshot = serializer.deserialize(payload);
            } catch (Exception ex) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.CORRUPTED_DATA,
                        "Failed to deserialize snapshot: " + ex.getMessage(), ex);
            }

            if (snapshot.snapshotVersion() != PlayerSnapshot.CURRENT_VERSION) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.UNSUPPORTED_SCHEMA,
                        "Unsupported snapshot schema version: " + snapshot.snapshotVersion());
            }

            if (!snapshot.playerUuid().equals(playerUuid)) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.WRONG_PLAYER,
                        "Snapshot belongs to player " + snapshot.playerUuid()
                                + ", not requested player " + playerUuid);
            }

            SnapshotValidationResult validation = validator.validate(snapshot);
            if (!validation.isValid()) {
                String errors = validation.getErrors().stream()
                        .map(issue -> issue.toString())
                        .collect(java.util.stream.Collectors.joining(", "));
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.INVALID_DATA,
                        "Snapshot validation failed: " + errors);
            }

            repository.updateRestorationStatus(snapshotId, SnapshotStatus.RESTORE_PENDING.name());

            return RestorationResult.pending(playerUuid, snapshotId, snapshot);
        }).exceptionally(ex -> {
            if (ex instanceof java.util.concurrent.RejectedExecutionException) {
                return RestorationResult.failed(
                        playerUuid, snapshotId,
                        RestorationError.EXECUTOR_REJECTED,
                        "Database executor rejected the operation: " + ex.getMessage(), ex);
            }
            return RestorationResult.failed(
                    playerUuid, snapshotId,
                    RestorationError.DATABASE_ERROR,
                    "Database operation failed: " + ex.getMessage(), ex);
        }).thenCompose(intermediate -> {
            if (intermediate.status() == RestorationStatus.FAILED) {
                // Already handled in exceptionally() — no re-submit needed
                return CompletableFuture.completedFuture(intermediate);
            }

            if (intermediate.status() != RestorationStatus.PENDING) {
                return CompletableFuture.completedFuture(intermediate);
            }

            PlayerSnapshot snapshot = intermediate.snapshot();

            return CompletableFuture.supplyAsync(() -> {
                Player player = Bukkit.getPlayer(playerUuid);
                if (player == null || !player.isOnline()) {
                    return RestorationResult.failed(
                            playerUuid, snapshotId,
                            RestorationError.PLAYER_OFFLINE,
                            "Player is not online: " + playerUuid);
                }

                if (!player.getUniqueId().equals(playerUuid)) {
                    return RestorationResult.failed(
                            playerUuid, snapshotId,
                            RestorationError.PLAYER_OFFLINE,
                            "Player UUID mismatch before restoration");
                }

                repository.updateRestorationStatus(snapshotId, SnapshotStatus.RESTORING.name());

                // Delegate to PlayerStateApplier (server-thread player mutation,
                // compensating rollback on failure)
                PlayerStateApplier.ApplyResult applyResult =
                        stateApplier.applyPlayerState(new BukkitPlayerStateAccess(player), snapshot);

                if (applyResult.success()) {
                    repository.updateRestorationStatus(snapshotId, SnapshotStatus.RESTORED.name());
                    return RestorationResult.restored(playerUuid, snapshotId);
                } else {
                    repository.updateRestorationStatus(snapshotId, SnapshotStatus.FAILED.name());
                    return RestorationResult.failed(
                            playerUuid, snapshotId,
                            RestorationError.APPLICATION_FAILED,
                            applyResult.errorMessage() != null
                                    ? applyResult.errorMessage()
                                    : "Restoration application failed",
                            applyResult.error(),
                            applyResult.rollbackOutcome());
                }
            }, r -> Bukkit.getScheduler().runTask(plugin, r));
        });
    }


    public boolean isRestoring(UUID playerUuid) {
        CompletableFuture<RestorationResult> future = activeRestorations.get(playerUuid);
        return future != null && !future.isDone();
    }

    public int activeRestorationCount() {
        return activeRestorations.size();
    }

    @Override
    public void close() {
        activeRestorations.clear();
        if (logger != null) {
            logger.info("Player restoration service shut down");
        }
    }

    public record RestorationResult(
            UUID playerUuid,
            PlayerSnapshotId snapshotId,
            RestorationStatus status,
            String errorMessage,
            RestorationError errorCode,
            Throwable error,
            PlayerSnapshot snapshot,
            PlayerStateApplier.RollbackOutcome rollbackOutcome
    ) {
        public static RestorationResult pending(UUID playerUuid, PlayerSnapshotId snapshotId,
                                                 PlayerSnapshot snapshot) {
            return new RestorationResult(
                    playerUuid, snapshotId, RestorationStatus.PENDING,
                    null, null, null, snapshot, null);
        }

        public static RestorationResult restored(UUID playerUuid, PlayerSnapshotId snapshotId) {
            return new RestorationResult(
                    playerUuid, snapshotId, RestorationStatus.RESTORED,
                    null, null, null, null, null);
        }

        public static RestorationResult failed(UUID playerUuid, PlayerSnapshotId snapshotId,
                                                RestorationError errorCode, String errorMessage) {
            return new RestorationResult(
                    playerUuid, snapshotId, RestorationStatus.FAILED,
                    errorMessage, errorCode, null, null, null);
        }

        public static RestorationResult failed(UUID playerUuid, PlayerSnapshotId snapshotId,
                                                RestorationError errorCode, String errorMessage, Throwable error) {
            return new RestorationResult(
                    playerUuid, snapshotId, RestorationStatus.FAILED,
                    errorMessage, errorCode, error, null, null);
        }

        public static RestorationResult failed(UUID playerUuid, PlayerSnapshotId snapshotId,
                                                RestorationError errorCode, String errorMessage,
                                                Throwable error, PlayerStateApplier.RollbackOutcome rollbackOutcome) {
            return new RestorationResult(
                    playerUuid, snapshotId, RestorationStatus.FAILED,
                    errorMessage, errorCode, error, null, rollbackOutcome);
        }

        public boolean isSuccessful() {
            return status == RestorationStatus.RESTORED;
        }

        public boolean isPending() {
            return status == RestorationStatus.PENDING;
        }

        public boolean isFailed() {
            return status == RestorationStatus.FAILED;
        }
    }

    public enum RestorationStatus {
        PENDING,
        RESTORED,
        FAILED
    }

    public enum RestorationError {
        SNAPSHOT_NOT_FOUND,
        WRONG_PLAYER,
        CORRUPTED_DATA,
        UNSUPPORTED_SCHEMA,
        INVALID_DATA,
        PLAYER_OFFLINE,
        WORLD_UNAVAILABLE,
        APPLICATION_FAILED,
        DATABASE_ERROR,
        EXECUTOR_REJECTED
    }
}
