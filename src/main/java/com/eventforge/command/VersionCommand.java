package com.eventforge.command;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * /ef version subcommand - displays plugin version and build info.
 */
public class VersionCommand implements SubCommand {

    private final EventForgeCommand parent;

    public VersionCommand(EventForgeCommand parent) {
        this.parent = parent;
    }

    @Override
    public String getName() {
        return "version";
    }

    @Override
    public String getPermission() {
        return null;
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
        return "version";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        var desc = parent.getPlugin().getDescription();
        sender.sendMessage(ChatColor.GOLD + "===== EventForge =====");
        sender.sendMessage(ChatColor.YELLOW + "Version:" + ChatColor.WHITE + " " + desc.getVersion());
        sender.sendMessage(ChatColor.YELLOW + "Minecraft:" + ChatColor.WHITE + " 26.3");
        sender.sendMessage(ChatColor.YELLOW + "Platform:" + ChatColor.WHITE + " Paper");
        sender.sendMessage(ChatColor.YELLOW + "Java:" + ChatColor.WHITE + " " + System.getProperty("java.version"));
        sender.sendMessage(ChatColor.YELLOW + "API Build:" + ChatColor.WHITE + " 26.3.build.49-alpha");
        sender.sendMessage(ChatColor.GOLD + "========================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}