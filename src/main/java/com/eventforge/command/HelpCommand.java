package com.eventforge.command;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * /ef help subcommand - displays available commands and usage.
 */
public class HelpCommand implements SubCommand {

    private final EventForgeCommand parent;

    public HelpCommand(EventForgeCommand parent) {
        this.parent = parent;
    }

    @Override
    public String getName() {
        return "help";
    }

    @Override
    public String getPermission() {
        return null; // no permission required for help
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
        return "help";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        sender.sendMessage(ChatColor.GOLD + "===== EventForge v" + parent.getPlugin().getDescription().getVersion() + " =====");
        sender.sendMessage(ChatColor.YELLOW + "/ef help" + ChatColor.WHITE + " - Show this help message");
        sender.sendMessage(ChatColor.YELLOW + "/ef version" + ChatColor.WHITE + " - Show plugin version");
        sender.sendMessage(ChatColor.YELLOW + "/ef reload" + ChatColor.WHITE + " - Reload configuration (admin only)");
        sender.sendMessage(ChatColor.GRAY + "Subcommands: arena, tpa, tp, tpall, create, validate, start, status, cancel, team");
        sender.sendMessage(ChatColor.GOLD + "================================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}