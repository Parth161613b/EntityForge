package com.eventforge.command.event;

import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class EventValidateSubCommand implements SubCommand {
    private final EventForgeCommand parent;

    public EventValidateSubCommand(EventForgeCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "validate"; }

    @Override
    public String getPermission() { return "eventforge.admin"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 1; }

    @Override
    public String getUsage() { return "validate <event>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef event validate <event>");
            return;
        }
        EventBlueprintId id = EventBlueprintId.of(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid event ID: " + args[0]);
            return;
        }
        var result = parent.getBlueprintManager().validateBlueprint(id);
        if (result.isValid()) {
            sender.sendMessage(ChatColor.GREEN + "Event blueprint " + id + " is valid.");
        } else {
            sender.sendMessage(ChatColor.RED + "Event blueprint " + id + " has " + result.errorCount() + " error(s):");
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