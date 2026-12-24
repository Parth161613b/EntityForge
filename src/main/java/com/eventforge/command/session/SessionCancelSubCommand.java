package com.eventforge.command.session;

import com.eventforge.session.SessionId;
import com.eventforge.session.SessionManager;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.UUID;

public class SessionCancelSubCommand implements SubCommand {
    private final EventForgeCommand parent;

    public SessionCancelSubCommand(EventForgeCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "cancel"; }

    @Override
    public String getPermission() { return "eventforge.cancel"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 1; }

    @Override
    public String getUsage() { return "cancel <session_id>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef cancel <session_id>");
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
        boolean success = parent.getSessionManager().cancelSession(sessionId, "Cancelled by " + sender.getName());
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Session cancelled: " + sessionId);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to cancel session: " + sessionId);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}