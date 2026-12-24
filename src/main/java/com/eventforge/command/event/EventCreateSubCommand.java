package com.eventforge.command.event;

import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

public class EventCreateSubCommand implements SubCommand {
    private final EventForgeCommand parent;

    public EventCreateSubCommand(EventForgeCommand parent) { this.parent = parent; }

    @Override
    public String getName() { return "create"; }

    @Override
    public String getPermission() { return "eventforge.admin"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 2; }

    @Override
    public String getUsage() { return "create <event> <arena>"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef event create <event> <arena>");
            return;
        }
        EventBlueprintId id = EventBlueprintId.of(args[0]);
        if (id == null) {
            sender.sendMessage(ChatColor.RED + "Invalid event ID: " + args[0]);
            return;
        }
        boolean success = parent.getBlueprintManager().createBlueprint(id.value(), args[0], args[1]);
        if (success) {
            sender.sendMessage(ChatColor.GREEN + "Event blueprint created: " + id);
        } else {
            sender.sendMessage(ChatColor.RED + "Failed to create event blueprint: " + id);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}