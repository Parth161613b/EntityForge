package com.eventforge.command.team;

import com.eventforge.team.Team;
import com.eventforge.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class TeamListSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamListSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "list"; }
    @Override
    public String getPermission() { return "eventforge.team.list"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 0; }
    @Override
    public String getUsage() { return "team list"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        TeamManager mgr = parent.getTeamManager();
        Collection<Team> teams = mgr.getAllTeams();
        if (teams.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "No teams defined.");
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "=== Teams (" + teams.size() + ") ===");
        for (Team team : teams) {
            int onlineCount = 0;
            for (UUID uuid : team.memberUuids()) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) onlineCount++;
            }
            sender.sendMessage(ChatColor.WHITE + "  " + team.id() + " - " + ChatColor.YELLOW + team.displayName()
                    + ChatColor.GRAY + " [" + onlineCount + "/" + team.memberCount() + " online]");
        }
        sender.sendMessage(ChatColor.GOLD + "==================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}