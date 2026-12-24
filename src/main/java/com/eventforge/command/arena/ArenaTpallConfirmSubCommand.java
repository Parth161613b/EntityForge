package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArenaTpallConfirmSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaTpallConfirmSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "tpall-confirm"; }
    @Override
    public String getPermission() { return "eventforge.teleport.all"; }
    @Override
    public boolean isPlayerOnly() { return true; }
    @Override
    public int getMinArgs() { return 2; }
    @Override
    public String getUsage() { return "arena tpall-confirm <arena> <token>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player issuer)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena tpall-confirm <arena> <token>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        String token = args[1];
        var result = parent.getTeleportService().confirmTeleportAll(issuer, id, token);
        if (result.success()) {
            sender.sendMessage(ChatColor.GREEN + result.reason());
        } else {
            sender.sendMessage(ChatColor.RED + "Confirmation failed: " + result.reason());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}