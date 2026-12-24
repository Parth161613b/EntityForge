package com.eventforge.command.session;

import com.eventforge.session.SessionId;
import com.eventforge.session.SessionManager;
import com.eventforge.session.SessionParticipantType;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

public class SessionStartSubCommand implements SubCommand {
    private final EventForgeCommand parent;

    public SessionStartSubCommand(EventForgeCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "start"; }

    @Override
    public String getPermission() { return "eventforge.start"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 3; }

    @Override
    public String getUsage() { return "start <event> tp|teamtp <username|team>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef start <event> tp <username>");
            sender.sendMessage(ChatColor.RED + "       /ef start <event> teamtp <team>");
            return;
        }
        String eventIdStr = args[0];
        String mode = args[1].toLowerCase();
        String target = args[2];

        SessionManager sessionManager = parent.getSessionManager();
        SessionParticipantType pType;
        UUID uuid;
        String name;

        switch (mode) {
            case "tp" -> {
                pType = SessionParticipantType.SOLO;
                try {
                    uuid = UUID.fromString(target);
                } catch (IllegalArgumentException ex) {
                    sender.sendMessage(ChatColor.RED + "Invalid player UUID: " + target);
                    return;
                }
                name = target;
            }
            case "teamtp" -> {
                pType = SessionParticipantType.TEAM;
                uuid = null;
                name = target;
            }
            default -> {
                sender.sendMessage(ChatColor.RED + "Unknown mode: " + mode + ". Use tp or teamtp.");
                return;
            }
        }

        try {
            var eventId = com.eventforge.blueprint.EventBlueprintId.of(eventIdStr);
            sessionManager.startSolo(eventId, com.eventforge.arena.ArenaId.of(""), uuid, name)
                .thenAccept(session -> {
                    Bukkit.getScheduler().runTask(parent.getPlugin(), () -> {
                        sender.sendMessage(ChatColor.GREEN + "Session started: " + session.getId());
                    });
                })
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(parent.getPlugin(), () -> {
                        String msg = ex.getMessage();
                        if (ex.getCause() != null) {
                            msg = ex.getCause().getMessage();
                        }
                        sender.sendMessage(ChatColor.RED + "Failed to start session: " + msg);
                    });
                    return null;
                });
        } catch (Exception ex) {
            sender.sendMessage(ChatColor.RED + "Failed to start session: " + ex.getMessage());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}