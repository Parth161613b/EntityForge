package com.eventforge.command.team;

import com.eventforge.team.TeamId;
import com.eventforge.team.TeamManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class TeamDisbandSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamDisbandSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "disband"; }
    @Override
    public String getPermission() { return "eventforge.team.disband"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "team disband <team_name>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef team disband <team_name>");
            return;
        }
        TeamId id = parent.parseTeamId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid team ID: " + args[0]);
            return;
        }
        TeamManager mgr = parent.getTeamManager();
        boolean success = mgr.disbandTeam(id.value());
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Team disbanded: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to disband team: " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}