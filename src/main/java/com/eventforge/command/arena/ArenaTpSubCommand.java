package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaTpSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaTpSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "tp"; }
    @Override
    public String getPermission() { return "eventforge.teleport.others"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 2; }
    @Override
    public String getUsage() { return "arena tp <player> <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player issuer)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena tp <player> <arena>");
            return;
        }
        String targetName = args[0];
        ArenaId id = parent.parseArenaId(args[1]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[1]);
            return;
        }
        Player target = org.bukkit.Bukkit.getPlayer(targetName);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found: " + targetName);
            return;
        }
        var result = parent.getTeleportService().teleportOther(target, id, issuer);
        if (result.success()) {
            sender.sendMessage(ChatColor.GREEN + "Teleported " + targetName + " to arena lobby: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Teleport failed: " + result.reason());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}