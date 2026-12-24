package com.eventforge.command.recovery;

import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.session.SessionManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * {@code /ef recovery retry <player>} — retries recovery for a player.
 * Requires exactly one unambiguous pending record.
 * <p>
 * {@code /ef recovery retry <player> <session-id>} — retries a specific
 * player/session recovery record.
 */
public class RecoveryRetrySubCommand {

    private final SessionManager sessionManager;
    private final PlayerRestorationService restorationService;
    private final EventForgeLogger logger;
    private final JavaPlugin plugin;

    public RecoveryRetrySubCommand(SessionManager sessionManager,
                                   PlayerRestorationService restorationService,
                                   EventForgeLogger logger,
                                   JavaPlugin plugin) {
        this.sessionManager = sessionManager;
        this.restorationService = restorationService;
        this.logger = logger;
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef recovery retry <player> [session-id]");
            return;
        }

        UUID playerUuid;
        try {
            playerUuid = UUID.fromString(args[0]);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(ChatColor.RED + "Invalid player UUID: " + args[0]);
            return;
        }

        UUID sessionId = null;
        if (args.length >= 2) {
            try {
                sessionId = UUID.fromString(args[1]);
            } catch (IllegalArgumentException ex) {
                sender.sendMessage(ChatColor.RED + "Invalid session UUID: " + args[1]);
                return;
            }
        }

        com.eventforge.session.EventSession session = sessionManager.getSessionForPlayer(playerUuid);
        if (session == null) {
            sender.sendMessage(ChatColor.RED + "Player " + playerUuid
                    + " is not in an active session.");
            return;
        }

        if (sessionId != null && !session.getId().equals(sessionId)) {
            sender.sendMessage(ChatColor.RED + "Player is not in session " + sessionId);
            return;
        }

        com.eventforge.session.SessionParticipant participant = session.getParticipant(playerUuid);
        if (participant == null || !participant.hasSnapshot()) {
            sender.sendMessage(ChatColor.RED + "No snapshot found for player " + playerUuid
                    + " in session " + session.getId());
            return;
        }

        com.eventforge.participant.snapshot.PlayerSnapshotId snapshotId = participant.snapshotId();

        // Start restoration asynchronously — never block the command thread
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            restorationService.restorePlayer(playerUuid, snapshotId)
                    .thenAccept(result -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (result.isSuccessful()) {
                                sender.sendMessage(
                                        ChatColor.GREEN + "Restoration succeeded for " + playerUuid);
                            } else {
                                sender.sendMessage(
                                        ChatColor.RED + "Restoration failed for " + playerUuid
                                                + ": " + (result.errorMessage() != null
                                        ? result.errorMessage() : "unknown"));
                            }
                        });
                    })
                    .exceptionally(ex -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            sender.sendMessage(
                                    ChatColor.RED + "Restoration error for " + playerUuid + ": "
                                            + (ex.getMessage() != null ? ex.getMessage() : ex.toString()));
                        });
                        return null;
                    });
        });

        sender.sendMessage(ChatColor.YELLOW + "Recovery retry initiated for " + playerUuid);
    }
}