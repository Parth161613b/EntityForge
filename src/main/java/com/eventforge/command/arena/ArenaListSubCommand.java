package com.eventforge.command.arena;

import com.eventforge.arena.Arena;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaListSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaListSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "list"; }
    @Override
    public String getPermission() { return "eventforge.arena.info"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 0; }
    @Override
    public String getUsage() { return "arena list"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        List<Arena> arenas = parent.getArenaManager().getAllArenas();
        if (arenas.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "No arenas defined.");
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "=== Arenas (" + arenas.size() + ") ===");
        for (Arena arena : arenas) {
            String bounds = arena.hasBounds() ? "set" : "not set";
            String lobby = arena.hasLobby() ? "set" : "not set";
            sender.sendMessage(ChatColor.WHITE + "  " + arena.id() + " - " + arena.displayName()
                    + ChatColor.GRAY + " [bounds: " + bounds + ", lobby: " + lobby + "]");
        }
        sender.sendMessage(ChatColor.GOLD + "=====================");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}