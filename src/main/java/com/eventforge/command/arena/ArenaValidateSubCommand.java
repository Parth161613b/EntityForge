package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ArenaValidateSubCommand implements ArenaCommand.ArenaSubCommand {
    private final ArenaCommand parent;

    public ArenaValidateSubCommand(ArenaCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "validate"; }
    @Override
    public String getPermission() { return "eventforge.arena.validate"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena validate <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena validate <arena>");
            return;
        }
        ArenaId id = parent.parseArenaId(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid arena ID: " + args[0]);
            return;
        }
        var result = parent.getArenaManager().validateArena(id);
        if (result.isValid()) {
            sender.sendMessage(ChatColor.GREEN + "Arena " + id + " is valid.");
        } else {
            sender.sendMessage(ChatColor.RED + "Arena " + id + " has " + result.errorCount() + " error(s):");
            for (var issue : result.getErrors()) {
                sender.sendMessage(ChatColor.RED + "  - " + issue);
            }
        }
        for (var warning : result.getWarnings()) {
            sender.sendMessage(ChatColor.YELLOW + "  Warning: " + warning);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}