package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaTpaSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaTpaSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "tpa"; }
    @Override
    public String getPermission() { return "eventforge.teleport.self"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena tpa <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena tpa <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        var result = parent.getTeleportService().teleportSelf(player, id);
        if (result.success()) {
            sender.sendMessage(ChatColor.GREEN + "Teleported to arena lobby: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Teleport failed: " + result.reason());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}