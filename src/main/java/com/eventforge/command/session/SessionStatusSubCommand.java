package com.eventforge.command.session;

import com.eventforge.session.SessionId;
import com.eventforge.session.SessionManager;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.UUID;

public class SessionStatusSubCommand implements SubCommand {
    private final EventForgeCommand parent;

    public SessionStatusSubCommand(EventForgeCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "status"; }

    @Override
    public String getPermission() { return "eventforge.status"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 0; }

    @Override
    public String getUsage() { return "status [session_id]"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        SessionManager sessionManager = parent.getSessionManager();
        if (args.length == 0) {
            var sessions = sessionManager.getActiveSessions();
            sender.sendMessage(ChatColor.GOLD + "Active Sessions (" + sessions.size() + "):");
            for (var session : sessions) {
                sender.sendMessage(ChatColor.WHITE + "  " + session.getId() + " - " + session.getState()
                        + " - " + session.getParticipantCount() + " participants");
            }
            return;
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(args[0]);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(ChatColor.RED + "Invalid session ID: " + args[0]);
            return;
        }
        SessionId sessionId = new SessionId(uuid);
        var session = sessionManager.getSession(sessionId);
        if (session == null) {
            sender.sendMessage(ChatColor.RED + "Session not found: " + sessionId);
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "Session: " + sessionId);
        sender.sendMessage(ChatColor.WHITE + "  State: " + session.getState());
        sender.sendMessage(ChatColor.WHITE + "  Blueprint: " + session.getBlueprintId());
        sender.sendMessage(ChatColor.WHITE + "  Arena: " + session.getArenaId());
        sender.sendMessage(ChatColor.WHITE + "  Participants: " + session.getParticipantCount());
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}