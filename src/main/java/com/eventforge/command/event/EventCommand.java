package com.eventforge.command.event;

import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.blueprint.EventBlueprint;
import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.blueprint.EventBlueprintManager;
import com.eventforge.blueprint.EventValidationResult;
import com.eventforge.blueprint.InventoryPolicy;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class EventCommand implements SubCommand {
    private final EventForgeCommand parent;
    private final EventBlueprintManager blueprintManager;
    private final EventForgeLogger logger;

    public EventCommand(EventForgeCommand parent, EventBlueprintManager blueprintManager,
                        EventForgeLogger logger) {
        this.parent = parent;
        this.blueprintManager = blueprintManager;
        this.logger = logger;
    }

    @Override
    public String getName() { return "event"; }

    @Override
    public String getPermission() { return "eventforge.admin"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 1; }

    @Override
    public String getUsage() { return "event <subcommand> [args...]"; }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef event <subcommand> [args...]");
            sender.sendMessage(ChatColor.YELLOW + "Subcommands: create, validate, set-inventory-policy");
            return;
        }
        String subCommandName = args[0].toLowerCase();
        switch (subCommandName) {
            case "create" -> {
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ef event create <event> <arena>");
                    return;
                }
                EventBlueprintId id = EventBlueprintId.of(args[0]);
                if (id == null) {
                    sender.sendMessage(ChatColor.RED + "Invalid event ID: " + args[0]);
                    return;
                }
                String arenaId = args.length > 1 ? args[1] : "";
                boolean success = blueprintManager.createBlueprint(id.value(), args[0], arenaId);
                if (success) {
                    sender.sendMessage(ChatColor.GREEN + "Event blueprint created: " + id);
                } else {
                    sender.sendMessage(ChatColor.RED + "Failed to create event blueprint: " + id);
                }
            }
            case "validate" -> {
                if (args.length < 1) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ef event validate <event>");
                    return;
                }
                EventBlueprintId id = EventBlueprintId.of(args[0]);
                if (id == null) {
                    sender.sendMessage(ChatColor.RED + "Invalid event ID: " + args[0]);
                    return;
                }
                EventValidationResult result = blueprintManager.validateBlueprint(id);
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
            case "set-inventory-policy" -> {
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ef event set-inventory-policy <event> <preserve|clear>");
                    return;
                }
                EventBlueprintId id = EventBlueprintId.of(args[1]);
                if (id == null) {
                    sender.sendMessage(ChatColor.RED + "Invalid event ID: " + args[1]);
                    return;
                }
                InventoryPolicy policy;
                try {
                    policy = InventoryPolicy.fromYamlKey(args[2]);
                } catch (IllegalArgumentException ex) {
                    sender.sendMessage(ChatColor.RED + "Invalid inventory policy: " + args[2]);
                    sender.sendMessage(ChatColor.YELLOW + "Valid values: preserve, clear");
                    return;
                }
                EventBlueprint blueprint = blueprintManager.getBlueprint(id);
                if (blueprint == null) {
                    sender.sendMessage(ChatColor.RED + "Event blueprint not found: " + id);
                    return;
                }
                EventBlueprint updated = blueprint.toBuilder()
                        .inventoryPolicy(policy)
                        .build();
                boolean saved = blueprintManager.saveBlueprint(updated);
                if (saved) {
                    sender.sendMessage(ChatColor.GREEN + "Inventory policy set to " + policy.getYamlKey()
                            + " for event " + id);
                } else {
                    sender.sendMessage(ChatColor.RED + "Failed to save inventory policy for event " + id);
                }
            }
            default -> {
                sender.sendMessage(ChatColor.RED + "Unknown event subcommand: " + args[0]);
            }
        }
    }

    @Override
    public @NotNull List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }

    public EventBlueprintManager getBlueprintManager() { return blueprintManager; }
    public EventForgeLogger getLogger() { return logger; }
    public EventForgeCommand getParent() { return parent; }
}