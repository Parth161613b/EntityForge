package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaDeleteSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaDeleteSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "delete"; }
    @Override
    public String getPermission() { return "eventforge.arena.delete"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena delete <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena delete <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        boolean success = parent.getArenaManager().deleteArena(id);
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Arena deleted: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Arena not found: " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}