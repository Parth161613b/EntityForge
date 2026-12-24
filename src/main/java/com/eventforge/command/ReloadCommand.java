package com.eventforge.command;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * /ef reload subcommand - reloads configuration from disk.
 * <p>
 * Safe configuration-only reload. Does not affect active sessions.
 */
public class ReloadCommand implements SubCommand {

    private final EventForgeCommand parent;

    public ReloadCommand(EventForgeCommand parent) {
        this.parent = parent;
    }

    @Override
    public String getName() {
        return "reload";
    }

    @Override
    public String getPermission() {
        return "eventforge.reload";
    }

    @Override
    public boolean isPlayerOnly() {
        return false;
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public String getUsage() {
        return "reload";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        try {
            var configLoader = parent.getPlugin().getConfigLoader();
            var newConfig = configLoader.reload();
            parent.getPlugin().getLogger().info("Configuration reloaded by " + sender.getName());
            sender.sendMessage(ChatColor.GREEN + "Configuration reloaded successfully.");
            sender.sendMessage(ChatColor.WHITE + "Global session limit: " + newConfig.getGlobalSessionLimit());
            sender.sendMessage(ChatColor.WHITE + "Debug mode: " + newConfig.isDebugMode());
        } catch (Exception ex) {
            parent.getLogger().log(java.util.logging.Level.SEVERE, "Failed to reload configuration", ex);
            sender.sendMessage(ChatColor.RED + "Failed to reload configuration. Check server logs.");
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}