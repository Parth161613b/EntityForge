package com.eventforge.command.team;

import com.eventforge.team.Team;
import com.eventforge.team.TeamId;
import com.eventforge.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public class TeamInfoSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamInfoSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "info"; }
    @Override
    public String getPermission() { return "eventforge.team.info"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "team info <team_name>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef team info <team_name>");
            return;
        }
        TeamId id = parent.parseTeamId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid team ID: " + args[0]);
            return;
        }
        TeamManager mgr = parent.getTeamManager();
        Team team = mgr.getTeam(id);
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found: " + id);
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "=== Team: " + id + " ===");
        sender.sendMessage(ChatColor.WHITE + "Display name: " + ChatColor.YELLOW + team.displayName());
        sender.sendMessage(ChatColor.WHITE + "Description: " + ChatColor.YELLOW + (team.description().isEmpty() ? "(none)" : team.description()));
        sender.sendMessage(ChatColor.WHITE + "Members: " + ChatColor.YELLOW + team.memberCount());
        for (UUID uuid : team.memberUuids()) {
            Player p = Bukkit.getPlayer(uuid);
            String status = (p != null && p.isOnline()) ? ChatColor.GREEN + "Online" : ChatColor.GRAY + "Offline";
            String name = (p != null) ? p.getName() : uuid.toString();
            sender.sendMessage(ChatColor.WHITE + "    - " + name + ChatColor.GRAY + " (" + uuid + ") " + status);
        }
        sender.sendMessage(ChatColor.GOLD + "========================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}