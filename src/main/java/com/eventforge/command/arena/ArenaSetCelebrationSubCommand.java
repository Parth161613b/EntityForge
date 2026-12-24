package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaSetCelebrationSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaSetCelebrationSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "set-celebration"; }
    @Override
    public String getPermission() { return "eventforge.arena.edit"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena set-celebration <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena set-celebration <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        var loc = parent.getPlayerStoredLocation(player);
        if (loc.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "Could not determine your location.");
            return;
        }
        boolean success = parent.getArenaManager().setLocation(id, ArenaLocationType.CELEBRATION, loc.get());
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Celebration location set for arena " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to set celebration location for arena " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}