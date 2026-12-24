package com.eventforge.session;

import com.eventforge.blueprint.InventoryPolicy;
import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.participant.snapshot.PlayerSnapshot;
import com.eventforge.participant.snapshot.PlayerSnapshotId;
import com.eventforge.participant.snapshot.PlayerSnapshotManager;
import com.eventforge.participant.snapshot.PlayerStateApplier;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;

/**
 * Orchestrates participant preparation: snapshot capture, persistence,
 * inventory policy application, and teleport.
 * <p>
 * All Bukkit-dependent operations are injected so the coordinator can be
 * unit-tested without a live Paper server.
 */
public class SessionPreparationCoordinator {

    private final EventForgeLogger logger;
    private final PlayerSnapshotManager snapshotManager;
    private final PlayerRestorationService restorationService;
    private final PlayerLookup playerLookup;
    private final ServerScheduler scheduler;

    public SessionPreparationCoordinator(
            EventForgeLogger logger,
            PlayerSnapshotManager snapshotManager,
            PlayerRestorationService restorationService,
            PlayerLookup playerLookup,
            ServerScheduler scheduler) {
        this.logger = logger;
        this.snapshotManager = snapshotManager;
        this.restorationService = restorationService;
        this.playerLookup = playerLookup;
        this.scheduler = scheduler;
    }

    /**
     * Production constructor that wraps Bukkit APIs.
     */
    public SessionPreparationCoordinator(
            org.bukkit.plugin.java.JavaPlugin plugin,
            EventForgeLogger logger,
            PlayerSnapshotManager snapshotManager,
            PlayerRestorationService restorationService) {
        this.logger = logger;
        this.snapshotManager = snapshotManager;
        this.restorationService = restorationService;
        this.playerLookup = plugin.getServer() != null ? uuid -> plugin.getServer().getPlayer(uuid) : null;
        this.scheduler = runnable -> plugin.getServer().getScheduler().runTask(plugin, runnable);
    }

    public CompletableFuture<Boolean> prepareParticipants(
            List<UUID> participantUuids,
            UUID sessionId,
            InventoryPolicy policy) {

        List<CompletableFuture<PlayerSnapshot>> captureFutures = new ArrayList<>();
        Map<UUID, Player> onlinePlayers = new HashMap<>();
        Map<UUID, PlayerSnapshotId> snapshotIdByUuid = new HashMap<>();

        for (UUID uuid : participantUuids) {
            Player player = playerLookup.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                onlinePlayers.put(uuid, player);
                CompletableFuture<PlayerSnapshot> future =
                        snapshotManager.captureAndPersist(player, sessionId);
                captureFutures.add(future);
            }
        }

        if (captureFutures.isEmpty()) {
            return CompletableFuture.completedFuture(false);
        }

        return CompletableFuture.allOf(captureFutures.toArray(new CompletableFuture[0]))
            .thenCompose(v -> {
                // Build snapshot ID mapping from completed capture futures
                int index = 0;
                for (UUID uuid : onlinePlayers.keySet()) {
                    CompletableFuture<PlayerSnapshot> future = captureFutures.get(index);
                    index++;
                    PlayerSnapshot snapshot = future.getNow(null);
                    if (snapshot != null) {
                        snapshotIdByUuid.put(uuid, snapshot.id());
                    }
                }

                CompletableFuture<Boolean> result = new CompletableFuture<>();
                scheduler.runTask(() -> {
                    try {
                        result.complete(applyPolicyAndTeleport(
                                participantUuids, onlinePlayers, snapshotIdByUuid, policy));
                    } catch (Exception ex) {
                        result.completeExceptionally(ex);
                    }
                });
                return result;
            });
    }

    private boolean applyPolicyAndTeleport(
            List<UUID> participantUuids,
            Map<UUID, Player> onlinePlayers,
            Map<UUID, PlayerSnapshotId> snapshotIdByUuid,
            InventoryPolicy policy) {

        List<UUID> successfullyTeleported = new ArrayList<>();

        for (UUID uuid : participantUuids) {
            Player player = onlinePlayers.get(uuid);
            if (player == null || !player.isOnline()) {
                logger.warning("Participant went offline before teleport: " + uuid);
                rollbackParticipants(successfullyTeleported, snapshotIdByUuid);
                return false;
            }

            if (!player.getUniqueId().equals(uuid)) {
                logger.warning("Player UUID mismatch for " + uuid + ": " + player.getUniqueId());
                rollbackParticipants(successfullyTeleported, snapshotIdByUuid);
                return false;
            }

            // Apply inventory policy before teleport
            applyInventoryPolicy(player, policy);

            // Attempt teleport
            boolean teleported;
            try {
                teleported = player.teleport(new org.bukkit.Location(
                        player.getWorld(), 0, 0, 0, 0, 0));
            } catch (Exception ex) {
                logger.log(Level.WARNING, "Teleport failed for " + uuid, ex);
                teleported = false;
            }

            if (!teleported) {
                logger.warning("Teleport rejected for participant " + uuid);
                rollbackParticipants(successfullyTeleported, snapshotIdByUuid);
                return false;
            }

            successfullyTeleported.add(uuid);
        }

        return true;
    }

    private void applyInventoryPolicy(Player player, InventoryPolicy policy) {
        if (policy == InventoryPolicy.PRESERVE) {
            return;
        }

        if (policy == InventoryPolicy.CLEAR) {
            PlayerInventory inv = player.getInventory();
            if (inv == null) return;
            inv.clear();
            inv.setItemInOffHand(null);
        }
    }

    private void rollbackParticipants(List<UUID> teleportedUuids,
                                      Map<UUID, PlayerSnapshotId> snapshotIdByUuid) {
        if (teleportedUuids.isEmpty()) {
            return;
        }

        for (UUID uuid : teleportedUuids) {
            PlayerSnapshotId snapshotId = snapshotIdByUuid.get(uuid);
            if (snapshotId == null) {
                logger.warning("No snapshot ID for participant " + uuid
                        + " - cannot attempt restoration");
                continue;
            }
            Player player = playerLookup.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                continue;
            }
            logger.warning("Participant " + uuid + " needs restoration after failed preparation");
            restorationService.restorePlayer(uuid, snapshotId)
                    .exceptionally(ex -> {
                        logger.log(Level.SEVERE,
                                "Restoration failed during rollback for " + uuid, ex);
                        return null;
                    });
        }
    }

    public CompletableFuture<Map<UUID, PlayerRestorationService.RestorationResult>> restoreParticipants(
            List<UUID> participantUuids,
            UUID sessionId,
            Map<UUID, PlayerSnapshotId> snapshotIds) {

        List<CompletableFuture<PlayerRestorationService.RestorationResult>> futures = new ArrayList<>();

        for (UUID uuid : participantUuids) {
            PlayerSnapshotId snapshotId = snapshotIds.get(uuid);
            if (snapshotId == null) {
                logger.warning("No snapshot ID for participant " + uuid + " in session " + sessionId);
                continue;
            }

            CompletableFuture<PlayerRestorationService.RestorationResult> future =
                    restorationService.restorePlayer(uuid, snapshotId);
            futures.add(future);
        }

        return CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0])
        ).thenApply(v -> {
            Map<UUID, PlayerRestorationService.RestorationResult> results = new HashMap<>();
            for (int i = 0; i < participantUuids.size(); i++) {
                UUID uuid = participantUuids.get(i);
                try {
                    results.put(uuid, futures.get(i).getNow(null));
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Restoration future failed for " + uuid, ex);
                    results.put(uuid, PlayerRestorationService.RestorationResult.failed(
                            uuid,
                            snapshotIds.get(uuid),
                            com.eventforge.participant.snapshot.PlayerRestorationService.RestorationError.DATABASE_ERROR,
                            "Restoration future failed: " + ex.getMessage(),
                            ex,
                            PlayerStateApplier.RollbackOutcome.NOT_ATTEMPTED
                    ));
                }
            }
            return results;
        });
    }

    public record PreparationResult(
            boolean success,
            List<UUID> failedParticipants,
            String failureReason
    ) {
    }
}