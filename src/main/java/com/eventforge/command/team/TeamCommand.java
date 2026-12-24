package com.eventforge.command.team;

import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.team.TeamId;
import com.eventforge.team.TeamManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.UUID;

public class TeamCommand implements SubCommand {
    private final EventForgeCommand parent;
    private final TeamManager teamManager;
    private final EventForgeLogger logger;
    private final Map<String, TeamSubCommand> subCommands = new LinkedHashMap<>();

    public TeamCommand(EventForgeCommand parent, TeamManager teamManager, EventForgeLogger logger) {
        this.parent = parent;
        this.teamManager = teamManager;
        this.logger = logger;
        registerSubCommands();
    }

    private void registerSubCommands() {
        subCommands.put("create", new TeamCreateSubCommand(this));
        subCommands.put("edit", new TeamEditSubCommand(this));
        subCommands.put("disband", new TeamDisbandSubCommand(this));
        subCommands.put("list", new TeamListSubCommand(this));
        subCommands.put("info", new TeamInfoSubCommand(this));
        subCommands.put("providers", new TeamProvidersSubCommand(this));
        subCommands.put("provider", new TeamProviderSubCommand(this));
    }

    @Override
    public String getName() { return "team"; }

    @Override
    public String getPermission() { return "eventforge.team.manage"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 1; }

    @Override
    public String getUsage() { return "team <subcommand> [args...]"; }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef team <subcommand> [args...]");
            sender.sendMessage(ChatColor.YELLOW + "Subcommands: create, edit, disband, list, info, providers, provider");
            return;
        }
        String subCommandName = args[0].toLowerCase();
        TeamSubCommand subCommand = subCommands.get(subCommandName);
        if (subCommand == null) {
            sender.sendMessage(ChatColor.RED + "Unknown team subcommand: " + args[0]);
            return;
        }
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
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
            TeamSubCommand subCommand = subCommands.get(subCommandName);
            if (subCommand != null) {
                String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
                completions.addAll(subCommand.tabComplete(sender, subArgs));
            }
        }
        Collections.sort(completions);
        return completions;
    }

    public TeamManager getTeamManager() { return teamManager; }
    public EventForgeLogger getLogger() { return logger; }
    public EventForgeCommand getParent() { return parent; }

    protected TeamId parseTeamId(String idStr) {
        try { return TeamId.of(idStr); } catch (IllegalArgumentException ex) { return null; }
    }

    protected UUID parsePlayerUuid(String playerName) {
        if (playerName == null || playerName.isBlank()) return null;
        return java.util.UUID.fromString(playerName.trim());
    }

    protected void sendMessage(CommandSender sender, ChatColor color, String message) {
        sender.sendMessage(color + message);
    }

    public interface TeamSubCommand extends SubCommand { }
}