package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaPos1SubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaPos1SubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "pos1"; }
    @Override
    public String getPermission() { return "eventforge.arena.edit"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena pos1 <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena pos1 <arena>");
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
        StoredLocation s = loc.get();
        WorldReference worldRef = new WorldReference(s.worldUuid(), s.worldName());
        boolean success = parent.getArenaManager().setBounds(
                id, worldRef,
                (int) s.x(), (int) s.y(), (int) s.z(),
                (int) s.x(), (int) s.y(), (int) s.z()
        );
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Position 1 set for arena " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to set position 1 for arena " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}