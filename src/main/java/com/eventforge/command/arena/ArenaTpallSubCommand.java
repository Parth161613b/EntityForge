package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaTpallSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaTpallSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "tpall"; }
    @Override
    public String getPermission() { return "eventforge.teleport.all"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena tpall <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player issuer)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena tpall <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        var result = parent.getTeleportService().teleportAll(issuer, id, false);
        if (result.reason().startsWith("CONFIRMATION_REQUIRED:")) {
            String[] parts = result.reason().split(":");
            String token = parts[1];
            int count = Integer.parseInt(parts[2]);
            sender.sendMessage(ChatColor.YELLOW + "" + count + " or more players will be teleported to " + id + ".");
            sender.sendMessage(ChatColor.YELLOW + "Confirm with: /ef arena tpall-confirm " + id + " " + token);
        } else if (result.success()) {
            sender.sendMessage(ChatColor.GREEN + result.reason());
        } else {
            sender.sendMessage(ChatColor.RED + "Teleport failed: " + result.reason());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}