package com.eventforge.recovery;

import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.participant.snapshot.PlayerSnapshotId;
import com.eventforge.persistence.PendingRestorationsRepository;
import com.eventforge.util.EventForgeLogger;
import com.eventforge.session.ServerScheduler;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

/**
 * Listens for player join events and triggers automatic recovery restoration
 * when a player has an unresolved pending restoration record.
 * <p>
 * Flow:
 * <ol>
 *   <li>Receive the joining player's UUID.</li>
 *   <li>Query unresolved recovery records asynchronously (never on server thread).</li>
 *   <li>If exactly one valid pending record exists, start automatic restoration.</li>
 *   <li>If multiple unresolved records exist, report a recovery conflict and keep all records.</li>
 *   <li>If no unresolved records, take no action.</li>
 * </ol>
 * <p>
 * All database operations execute asynchronously via the recovery coordinator.
 * All live player mutations are delegated to {@link PlayerRestorationService},
 * which performs them on the Paper server thread.
 */
public class PlayerJoinRecoveryListener implements Listener {

    private final RecoveryCoordinator recoveryCoordinator;
    private final EventForgeLogger logger;
    private final JavaPlugin plugin;
    private final ServerScheduler scheduler;

    public PlayerJoinRecoveryListener(RecoveryCoordinator recoveryCoordinator,
                                      EventForgeLogger logger,
                                      JavaPlugin plugin,
                                      ServerScheduler scheduler) {
        this.recoveryCoordinator = recoveryCoordinator;
        this.logger = logger;
        this.plugin = plugin;
        this.scheduler = scheduler;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID playerUuid = event.getPlayer().getUniqueId();

        // Query unresolved recovery records asynchronously — never block the server thread
        scheduler.runTask(() -> {
            try {
                List<RecoveryRecord> unresolved = recoveryCoordinator.detectConflict(playerUuid);

                if (unresolved.isEmpty()) {
                    // No recovery needed for this player
                    return;
                }

                if (unresolved.size() > 1) {
                    // Multiple unresolved records — conflict, do not auto-select
                    logger.warning(
                            "Player " + playerUuid + " has " + unresolved.size()
                                    + " unresolved recovery records across different sessions. "
                                    + "Administrative intervention required.");
                    scheduler.runTask(() -> {
                        Player player = Bukkit.getPlayer(playerUuid);
                        if (player != null) {
                            player.sendMessage(
                                    "§cEventForge: Multiple pending session recoveries detected. "
                                            + "Please contact an administrator with /ef recovery list.");
                        }
                    });
                    return;
                }

                // Exactly one unresolved record — proceed with automatic restoration
                RecoveryRecord record = unresolved.get(0);
                logger.info(
                        "Starting automatic reconnect recovery for player " + playerUuid
                                + " in session " + record.sessionId());

                PlayerSnapshotId snapshotId = new PlayerSnapshotId(record.snapshotId());

                // Start restoration — this runs restorationService.restorePlayer() which
                // handles DB work async and player mutation on the server thread
                recoveryCoordinator.startRestoration(
                        playerUuid, record.sessionId(), snapshotId)
                        .whenComplete((result, ex) -> {
                            UUID finalPlayerUuid = playerUuid;
                            scheduler.runTask(() -> {
                                Player player = Bukkit.getPlayer(finalPlayerUuid);
                                if (player == null || !player.isOnline()) {
                                    return;
                                }
                                if (ex != null || result == null || !result.isSuccessful()) {
                                    player.sendMessage(
                                            "§cEventForge: Automatic restoration failed. "
                                                    + "Please contact an administrator.");
                                } else {
                                    player.sendMessage(
                                            "§aEventForge: Your previous session state has been restored.");
                                }
                            });
                        });
            } catch (Exception ex) {
                logger.log(java.util.logging.Level.SEVERE,
                        "Error during automatic recovery for player " + playerUuid, ex);
            }
        });
    }
}