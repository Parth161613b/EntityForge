package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.service.ArenaManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaCreateSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaCreateSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "create"; }
    @Override
    public String getPermission() { return "eventforge.arena.create"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena create <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena create <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        ArenaManager mgr = parent.getArenaManager();
        if (mgr.containsArena(id)) {
            sender.sendMessage(ChatColor.RED + "Arena already exists: " + id);
            return;
        }
        boolean success = mgr.createArena(id, args[0]);
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Arena created: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to create arena: " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}