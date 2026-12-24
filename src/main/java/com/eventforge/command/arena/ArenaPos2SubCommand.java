package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaPos2SubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaPos2SubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "pos2"; }
    @Override
    public String getPermission() { return "eventforge.arena.edit"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena pos2 <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena pos2 <arena>");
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
        var arena = parent.getArenaManager().getArena(id);
        if (arena == null) {
            sender.sendMessage(ChatColor.RED + "Arena not found: " + id);
            return;
        }
        // Need pos1 to already be set to create bounds
        if (arena.bounds() == null) {
            // Set both bounds to same position for now (will be normalized)
            boolean success = parent.getArenaManager().setBounds(
                    id, worldRef,
                    (int) s.x(), (int) s.y(), (int) s.z(),
                    (int) s.x(), (int) s.y(), (int) s.z()
            );
            if (success) {
                sender.sendMessage(ChatColor.GREEN + "Position 2 set for arena " + id
                        + ChatColor.YELLOW + " (note: position 1 also needs to be set)");
            } else {
                sender.sendMessage(ChatColor.RED + "Failed to set position 2 for arena " + id);
            }
        } else {
            // Both pos1 and pos2 are set - use pos1 from existing bounds
            var bounds = arena.bounds();
            boolean success = parent.getArenaManager().setBounds(
                    id, worldRef,
                    bounds.minX(), bounds.minY(), bounds.minZ(),
                    (int) s.x(), (int) s.y(), (int) s.z()
            );
            if (success) {
                sender.sendMessage(ChatColor.GREEN + "Position 2 set for arena " + id);
            } else {
                sender.sendMessage(ChatColor.RED + "Failed to set position 2 for arena " + id);
            }
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}