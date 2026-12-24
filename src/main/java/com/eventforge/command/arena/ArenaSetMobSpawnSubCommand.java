package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaSetMobSpawnSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaSetMobSpawnSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "set-mob-spawn"; }
    @Override
    public String getPermission() { return "eventforge.arena.edit"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 2; }
    @Override
    public String getUsage() { return "arena set-mob-spawn <arena> <spawn_id>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena set-mob-spawn <arena> <spawn_id>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        String spawnId = parent.parseSpawnId(args[1]);
        if (spawnId == null) {
            sender.sendMessage(ChatColor.RED + "Invalid spawn ID: " + args[1]);
            return;
        }
        var loc = parent.getPlayerStoredLocation(player);
        if (loc.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "Could not determine your location.");
            return;
        }
        boolean success = parent.getArenaManager().setLocation(id, ArenaLocationType.MOB, loc.get());
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Mob spawn point '" + spawnId + "' set in arena " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to set mob spawn for arena " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}