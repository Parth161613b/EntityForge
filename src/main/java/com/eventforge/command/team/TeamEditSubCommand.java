package com.eventforge.command.team;

import com.eventforge.team.TeamId;
import com.eventforge.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public class TeamEditSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamEditSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "edit"; }
    @Override
    public String getPermission() { return "eventforge.team.edit"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 3; }
    @Override
    public String getUsage() { return "team edit <team_name> add|remove <username>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef team edit <team_name> add|remove <username>");
            return;
        }
        TeamId id = parent.parseTeamId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid team ID: " + args[0]);
            return;
        }
        String action = args[1].toLowerCase();
        String username = args[2];

        TeamManager mgr = parent.getTeamManager();
        if (!mgr.containsTeam(id)) {
            sender.sendMessage(ChatColor.RED + "Team not found: " + id);
            return;
        }

        UUID playerUuid = Bukkit.getOfflinePlayer(username).getUniqueId();
        if (playerUuid == null) {
            sender.sendMessage(ChatColor.RED + "Could not resolve player: " + username);
            return;
        }

        switch (action) {
            case "add" -> {
                boolean added = mgr.addMember(id.value(), playerUuid, username);
                if (added) {
                    sender.sendMessage(ChatColor.GREEN + "Added " + username + " to team " + id);
                } else {
                    sender.sendMessage(ChatColor.RED + "Failed to add " + username + " to team " + id
                            + ChatColor.YELLOW + " (player may already be in another team)");
                }
            }
            case "remove" -> {
                boolean removed = mgr.removeMember(id.value(), playerUuid);
                if (removed) {
                    sender.sendMessage(ChatColor.GREEN + "Removed " + username + " from team " + id);
                } else {
                    sender.sendMessage(ChatColor.RED + "Failed to remove " + username + " from team " + id
                            + ChatColor.YELLOW + " (player may not be a member)");
                }
            }
            default -> sender.sendMessage(ChatColor.RED + "Unknown action: " + action + ". Use add or remove.");
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("add", "remove");
        }
        return List.of();
    }
}