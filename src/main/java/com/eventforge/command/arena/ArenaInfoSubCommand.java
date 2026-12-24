package com.eventforge.command.arena;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaInfoSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaInfoSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "info"; }
    @Override
    public String getPermission() { return "eventforge.arena.info"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena info <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena info <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        Arena arena = parent.getArenaManager().getArena(id);
        if (arena == null) {
            sender.sendMessage(ChatColor.RED + "Arena not found: " + id);
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "=== Arena: " + id + " ===");
        sender.sendMessage(ChatColor.WHITE + "Display name: " + ChatColor.YELLOW + arena.displayName());
        sender.sendMessage(ChatColor.WHITE + "World: " + ChatColor.YELLOW + arena.world().name()
                + ChatColor.GRAY + " (" + arena.world().uuid() + ")");
        sender.sendMessage(ChatColor.WHITE + "Bounds: " + ChatColor.YELLOW + (arena.hasBounds() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Lobby: " + ChatColor.YELLOW + (arena.hasLobby() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Default spawn: " + ChatColor.YELLOW + (arena.hasDefaultSpawn() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Exit: " + ChatColor.YELLOW + (arena.exit().isPresent() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Spectator: " + ChatColor.YELLOW + (arena.spectator().isPresent() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Boss: " + ChatColor.YELLOW + (arena.boss().isPresent() ? "set" : "not set"));
        sender.sendMessage(ChatColor.WHITE + "Celebration: " + ChatColor.YELLOW + (arena.celebration().isPresent() ? "set" : "not set"));
        sender.sendMessage(ChatColor.GOLD + "==========================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}