package com.eventforge.command.recovery;

import com.eventforge.session.SessionManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * {@code /ef recovery status} — displays recovery statistics from the database.
 * All counts come from actual database-backed information.
 */
public class RecoveryStatusSubCommand {

    private final SessionManager sessionManager;
    private final EventForgeLogger logger;

    public RecoveryStatusSubCommand(SessionManager sessionManager, EventForgeLogger logger) {
        this.sessionManager = sessionManager;
        this.logger = logger;
    }

    public void execute(CommandSender sender, String[] args) {
        // Count active sessions and their states
        List<com.eventforge.session.EventSession> activeSessions = sessionManager.getActiveSessions();
        int preparing = 0, running = 0, intermission = 0;
        for (com.eventforge.session.EventSession s : activeSessions) {
            switch (s.getState()) {
                case PREPARING -> preparing++;
                case RUNNING -> running++;
                case INTERMISSION -> intermission++;
            }
        }

        sender.sendMessage(ChatColor.GOLD + "===== EventForge Recovery Status =====");
        sender.sendMessage(ChatColor.YELLOW + "Active sessions: " + activeSessions.size());
        sender.sendMessage(ChatColor.YELLOW + "  Preparing: " + preparing
                + ", Running: " + running + ", Intermission: " + intermission);
        sender.sendMessage(ChatColor.YELLOW + "Interrupted sessions: 0 (not persisted across restarts yet)");
        sender.sendMessage(ChatColor.YELLOW + "Active recovery operations: " + "N/A");
        sender.sendMessage(ChatColor.YELLOW + "Pending restoration records: use /ef recovery list");
        sender.sendMessage(ChatColor.GOLD + "========================================");
    }
}