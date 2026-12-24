package com.eventforge.command.team;

import com.eventforge.team.TeamManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class TeamProviderSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamProviderSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "provider"; }
    @Override
    public String getPermission() { return "eventforge.team.provider"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 0; }
    @Override
    public String getUsage() { return "team provider"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        TeamManager mgr = parent.getTeamManager();
        var registry = mgr.getProviderRegistry();
        String activeId = registry.getActiveProviderId();
        var active = registry.getProvider(activeId);
        sender.sendMessage(ChatColor.GOLD + "=== Team Provider Status ===");
        sender.sendMessage(ChatColor.WHITE + "Active: " + ChatColor.YELLOW + activeId);
        if (active != null) {
            sender.sendMessage(ChatColor.WHITE + "Name: " + ChatColor.YELLOW + active.getProviderName());
            String status = active.isAvailable() ? ChatColor.GREEN + "Available" : ChatColor.RED + "Unavailable";
            sender.sendMessage(ChatColor.WHITE + "Status: " + status);
        }
        sender.sendMessage(ChatColor.GOLD + "============================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}