package com.eventforge.command.team;

import com.eventforge.team.provider.TeamProvider;
import com.eventforge.team.provider.TeamProviderRegistry;
import com.eventforge.team.TeamManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class TeamProvidersSubCommand implements TeamCommand.TeamSubCommand {
    private final TeamCommand parent;

    public TeamProvidersSubCommand(TeamCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "providers"; }
    @Override
    public String getPermission() { return "eventforge.team.providers"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 0; }
    @Override
    public String getUsage() { return "team providers"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        TeamManager mgr = parent.getTeamManager();
        TeamProviderRegistry registry = mgr.getProviderRegistry();
        sender.sendMessage(ChatColor.GOLD + "=== Team Providers ===");
        sender.sendMessage(ChatColor.WHITE + "Active provider: " + ChatColor.YELLOW + registry.getActiveProviderId());
        for (TeamProvider provider : registry.getProviders()) {
            String status = provider.isAvailable() ? ChatColor.GREEN + "AVAILABLE" : ChatColor.RED + "UNAVAILABLE";
            sender.sendMessage(ChatColor.WHITE + "  " + provider.getProviderId() + " - " + provider.getProviderName()
                    + ChatColor.GRAY + " [" + status + "]");
        }
        sender.sendMessage(ChatColor.GOLD + "======================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}