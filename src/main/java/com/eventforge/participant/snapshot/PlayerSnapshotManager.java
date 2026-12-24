package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.*;
import com.eventforge.persistence.SnapshotRepository;
import com.eventforge.util.EventForgeLogger;
import com.eventforge.participant.snapshot.PlayerSnapshotValidator.SnapshotValidationResult;
import com.eventforge.participant.snapshot.PlayerSnapshotValidator.SnapshotValidationIssue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

public class PlayerSnapshotManager implements AutoCloseable {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final PlayerSnapshotCaptureService captureService;
    private final PlayerSnapshotSerializer serializer;
    private final PlayerSnapshotValidator validator;
    private final SnapshotRepository repository;

    private final Map<PlayerSnapshotId, PlayerSnapshot> pendingSnapshots = new ConcurrentHashMap<>();
    private final ExecutorService persistenceExecutor;

    public PlayerSnapshotManager(JavaPlugin plugin, EventForgeLogger logger,
                                 PlayerSnapshotCaptureService captureService,
                                 PlayerSnapshotSerializer serializer,
                                 PlayerSnapshotValidator validator,
                                 SnapshotRepository repository) {
        this.plugin = plugin;
        this.logger = logger;
        this.captureService = captureService;
        this.serializer = serializer;
        this.validator = validator;
        this.repository = repository;

        this.persistenceExecutor = Executors.newFixedThreadPool(2,
                r -> new Thread(r, "eventforge-snapshot-persistence-" + r.hashCode()));
        logger.info("Player snapshot manager initialized");
    }

    public CompletableFuture<PlayerSnapshot> captureAndPersist(Player player, UUID sessionId) {
        Objects.requireNonNull(player, "Player cannot be null");
        Objects.requireNonNull(sessionId, "Session UUID cannot be null");

        PlayerSnapshot captured = captureService.capture(player, sessionId);

        SnapshotValidationResult validation = validator.validate(captured);
        if (!validation.isValid()) {
            String errors = validation.getErrors().stream()
                    .map(SnapshotValidationIssue::toString)
                    .collect(java.util.stream.Collectors.joining(", "));
            logger.severe("Snapshot validation failed for " + player.getName() + ": " + errors);
            throw new IllegalStateException("Snapshot validation failed: " + errors);
        }

        PlayerSnapshot snapshot = new PlayerSnapshot(
                captured.id(), captured.sessionId(), captured.playerUuid(), captured.playerName(),
                captured.snapshotVersion(), captured.location(), captured.inventory(),
                captured.health(), captured.hunger(), captured.experience(),
                captured.gameMode(), captured.potionEffects(), captured.environment(),
                captured.capturedAt(), SnapshotStatus.PERSISTING
        );
        pendingSnapshots.put(snapshot.id(), snapshot);

        CompletableFuture<PlayerSnapshot> future = CompletableFuture.supplyAsync(() -> {
            try {
                byte[] payload = serializer.serialize(snapshot);
                repository.saveSnapshot(snapshot.id(), snapshot, payload);
                return snapshot;
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Failed to persist snapshot for " + player.getName(), ex);
                return snapshot;
            }
        }, persistenceExecutor).thenApply(persisted -> {
            PlayerSnapshot updated = new PlayerSnapshot(
                    persisted.id(), persisted.sessionId(), persisted.playerUuid(), persisted.playerName(),
                    persisted.snapshotVersion(), persisted.location(), persisted.inventory(),
                    persisted.health(), persisted.hunger(), persisted.experience(),
                    persisted.gameMode(), persisted.potionEffects(), persisted.environment(),
                    persisted.capturedAt(), SnapshotStatus.PERSISTED
            );
            pendingSnapshots.put(updated.id(), updated);
            return updated;
        }).exceptionally(ex -> {
            logger.log(Level.SEVERE, "Snapshot persistence failed for " + player.getName(), ex);
            PlayerSnapshot failed = new PlayerSnapshot(
                    captured.id(), captured.sessionId(), captured.playerUuid(), captured.playerName(),
                    captured.snapshotVersion(), captured.location(), captured.inventory(),
                    captured.health(), captured.hunger(), captured.experience(),
                    captured.gameMode(), captured.potionEffects(), captured.environment(),
                    captured.capturedAt(), SnapshotStatus.FAILED
            );
            pendingSnapshots.put(failed.id(), failed);
            return failed;
        });

        return future;
    }

    public CompletableFuture<PlayerSnapshot> loadSnapshot(PlayerSnapshotId snapshotId) {
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");

        PlayerSnapshot pending = pendingSnapshots.get(snapshotId);
        if (pending != null && (pending.status() == SnapshotStatus.PERSISTED || pending.status() == SnapshotStatus.RESTORED)) {
            return CompletableFuture.completedFuture(pending);
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                byte[] payload = repository.loadSnapshot(snapshotId);
                if (payload == null) {
                    return null;
                }
                return serializer.deserialize(payload);
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Failed to load snapshot " + snapshotId, ex);
                return null;
            }
        }, persistenceExecutor);
    }

    public void markRestorePending(PlayerSnapshotId snapshotId) {
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");
        PlayerSnapshot snapshot = pendingSnapshots.get(snapshotId);
        if (snapshot != null) {
            PlayerSnapshot updated = new PlayerSnapshot(
                    snapshot.id(), snapshot.sessionId(), snapshot.playerUuid(), snapshot.playerName(),
                    snapshot.snapshotVersion(), snapshot.location(), snapshot.inventory(),
                    snapshot.health(), snapshot.hunger(), snapshot.experience(),
                    snapshot.gameMode(), snapshot.potionEffects(), snapshot.environment(),
                    snapshot.capturedAt(), SnapshotStatus.RESTORE_PENDING
            );
            pendingSnapshots.put(snapshot.id(), updated);
        }
    }

    public void markRestored(PlayerSnapshotId snapshotId) {
        Objects.requireNonNull(snapshotId, "Snapshot ID cannot be null");
        PlayerSnapshot snapshot = pendingSnapshots.get(snapshotId);
        if (snapshot != null) {
            PlayerSnapshot updated = new PlayerSnapshot(
                    snapshot.id(), snapshot.sessionId(), snapshot.playerUuid(), snapshot.playerName(),
                    snapshot.snapshotVersion(), snapshot.location(), snapshot.inventory(),
                    snapshot.health(), snapshot.hunger(), snapshot.experience(),
                    snapshot.gameMode(), snapshot.potionEffects(), snapshot.environment(),
                    snapshot.capturedAt(), SnapshotStatus.RESTORED
            );
            pendingSnapshots.put(snapshot.id(), updated);
        }
    }

    public int pendingCount() {
        return pendingSnapshots.size();
    }

    @Override
    public void close() {
        persistenceExecutor.shutdown();
        try {
            if (!persistenceExecutor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                persistenceExecutor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            persistenceExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        pendingSnapshots.clear();
    }
}