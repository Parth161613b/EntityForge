package com.eventforge.command.arena;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaReloadSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaReloadSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "reload"; }
    @Override
    public String getPermission() { return "eventforge.arena.create"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 0; }
    @Override
    public String getUsage() { return "arena reload"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        parent.getArenaManager().loadAll();
        sender.sendMessage(ChatColor.GREEN + "Arena definitions reloaded.");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}