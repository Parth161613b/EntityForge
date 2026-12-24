package com.eventforge.command.team;

import com.eventforge.team.TeamId;
import com.eventforge.team.TeamManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class TeamCreateSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamCreateSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "create"; }
    @Override
    public String getPermission() { return "eventforge.team.create"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "team create <team_name>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef team create <team_name>");
            return;
        }
        TeamId id = parent.parseTeamId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid team ID: " + args[0]);
            return;
        }
        String displayName = args[0];
        TeamManager mgr = parent.getTeamManager();
        if (mgr.containsTeam(id)) {
            sender.sendMessage(ChatColor.RED + "Team already exists: " + id);
            return;
        }
        boolean success = mgr.createTeam(id.value(), displayName);
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Team created: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to create team: " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}