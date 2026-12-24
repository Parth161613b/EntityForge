package com.eventforge.boss;

import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Parent command for /ef boss. Dispatches to nested subcommands such as
 * {@code /ef boss create}.
 */
public class BossCommand implements SubCommand {

    private final EventForgeCommand parent;
    private final BossConfigLoader loader;
    private final BossConfigRegistry registry;
    private final EventForgeLogger logger;
    private final Map<String, BossSubCommand> subCommands = new java.util.LinkedHashMap<>();

    public BossCommand(EventForgeCommand parent, BossConfigLoader loader,
                       BossConfigRegistry registry, EventForgeLogger logger) {
        this.parent = parent;
        this.loader = loader;
        this.registry = registry;
        this.logger = logger;
        registerSubCommands();
    }

    private void registerSubCommands() {
        subCommands.put("create", new BossCreateSubCommand(this));
    }

    @Override
    public String getName() {
        return "boss";
    }

    @Override
    public String getPermission() {
        return "eventforge.boss.admin";
    }

    @Override
    public boolean isPlayerOnly() {
        return false;
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public String getUsage() {
        return "boss <subcommand> [args...]";
    }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef boss <subcommand> [args...]");
            sender.sendMessage(ChatColor.YELLOW + "Subcommands: create");
            return;
        }
        String subCommandName = args[0].toLowerCase();
        BossSubCommand subCommand = subCommands.get(subCommandName);
        if (subCommand == null) {
            sender.sendMessage(ChatColor.RED + "Unknown boss subcommand: " + args[0]);
            return;
        }
        String[] subArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
        subCommand.execute(sender, subArgs);
    }

    @Override
    public @NotNull List<String> tabComplete(CommandSender sender, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length <= 1) {
            String prefix = args.length == 1 ? args[0].toLowerCase() : "";
            for (String name : subCommands.keySet()) {
                if (name.startsWith(prefix)) completions.add(name);
            }
        } else if (args.length >= 2) {
            String subCommandName = args[0].toLowerCase();
            BossSubCommand subCommand = subCommands.get(subCommandName);
            if (subCommand != null) {
                String[] subArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
                completions.addAll(subCommand.tabComplete(sender, subArgs));
            }
        }
        Collections.sort(completions);
        return completions;
    }

    public BossConfigLoader getLoader() {
        return loader;
    }

    public BossConfigRegistry getRegistry() {
        return registry;
    }

    public EventForgeCommand getParent() {
        return parent;
    }

    public interface BossSubCommand extends SubCommand { }
}
