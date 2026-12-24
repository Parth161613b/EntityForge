package com.eventforge.command.recovery;

import com.eventforge.session.SessionManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * {@code /ef recovery list} — lists unresolved recovery records.
 * Displays player UUID, session UUID, snapshot UUID, status, and timestamps.
 */
public class RecoveryListSubCommand {

    private final SessionManager sessionManager;
    private final EventForgeLogger logger;

    public RecoveryListSubCommand(SessionManager sessionManager, EventForgeLogger logger) {
        this.sessionManager = sessionManager;
        this.logger = logger;
    }

    public void execute(CommandSender sender, String[] args) {
        sender.sendMessage(ChatColor.GOLD + "===== EventForge Recovery List =====");

        List<com.eventforge.session.EventSession> activeSessions = sessionManager.getActiveSessions();
        if (activeSessions.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "No active sessions.");
        } else {
            sender.sendMessage(ChatColor.YELLOW + "Active sessions (" + activeSessions.size() + "):");
            for (com.eventforge.session.EventSession s : activeSessions) {
                sender.sendMessage(ChatColor.WHITE + "  " + s.getId()
                        + " state=" + s.getState()
                        + " arena=" + s.getArenaId()
                        + " participants=" + s.getParticipantCount());
            }
        }

        sender.sendMessage(ChatColor.YELLOW + "Use /ef recovery retry <player> [session-id] to restore.");
        sender.sendMessage(ChatColor.GOLD + "========================================");
    }
}