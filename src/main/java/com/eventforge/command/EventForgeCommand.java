package com.eventforge.command;

import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.teleport.ArenaTeleportService;
import com.eventforge.arena.persistence.ArenaRepository;
import com.eventforge.arena.persistence.ArenaSerializer;
import com.eventforge.arena.service.ArenaRegistry;
import com.eventforge.arena.service.ArenaWorldResolver;
import com.eventforge.arena.validation.ArenaValidator;
import com.eventforge.boss.BossCommand;
import com.eventforge.boss.BossConfigLoader;
import com.eventforge.boss.BossConfigRegistry;
import com.eventforge.command.arena.ArenaCommand;
import com.eventforge.command.event.EventCommand;
import com.eventforge.command.event.EventCreateSubCommand;
import com.eventforge.command.event.EventValidateSubCommand;
import com.eventforge.command.session.SessionCancelSubCommand;
import com.eventforge.command.session.SessionStartSubCommand;
import com.eventforge.command.session.SessionStatusSubCommand;
import com.eventforge.command.team.TeamCommand;
import com.eventforge.session.SessionManager;
import com.eventforge.team.TeamManager;
import com.eventforge.blueprint.EventBlueprintManager;
import com.eventforge.bootstrap.EventForgePlugin;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Root command handler for /eventforge and /ef.
 * <p>
 * Dispatches subcommands to registered handlers. Supports /ef help,
 * /ef version, and /ef reload in Phase 1.
 */
public class EventForgeCommand implements CommandExecutor, TabCompleter {

    private final EventForgePlugin plugin;
    private final EventForgeLogger logger;
    private final ArenaManager arenaManager;
    private final ArenaTeleportService teleportService;
    private final TeamManager teamManager;
    private final SessionManager sessionManager;
    private final EventBlueprintManager blueprintManager;
    private final BossConfigLoader bossConfigLoader;
    private final BossConfigRegistry bossConfigRegistry;
    private final java.util.Map<String, SubCommand> subCommands = new java.util.LinkedHashMap<>();

    public EventForgeCommand(EventForgePlugin plugin,
                             ArenaManager arenaManager,
                             ArenaTeleportService teleportService,
                             TeamManager teamManager,
                             SessionManager sessionManager,
                             EventBlueprintManager blueprintManager,
                             BossConfigLoader bossConfigLoader,
                             BossConfigRegistry bossConfigRegistry) {
        this.plugin = plugin;
        this.logger = plugin.getEventForgeLogger();
        this.arenaManager = arenaManager;
        this.teleportService = teleportService;
        this.teamManager = teamManager;
        this.sessionManager = sessionManager;
        this.blueprintManager = blueprintManager;
        this.bossConfigLoader = bossConfigLoader;
        this.bossConfigRegistry = bossConfigRegistry;
        registerSubCommands();
    }

    private void registerSubCommands() {
        subCommands.put("help", new HelpCommand(this));
        subCommands.put("version", new VersionCommand(this));
        subCommands.put("reload", new ReloadCommand(this));
        subCommands.put("arena", new ArenaCommand(this, arenaManager, teleportService, logger));
        subCommands.put("team", new TeamCommand(this, teamManager, logger));
        subCommands.put("event", new EventCommand(this, blueprintManager, logger));
        subCommands.put("create", new EventCreateSubCommand(this));
        subCommands.put("validate", new EventValidateSubCommand(this));
        subCommands.put("start", new SessionStartSubCommand(this));
        subCommands.put("cancel", new SessionCancelSubCommand(this));
        subCommands.put("status", new SessionStatusSubCommand(this));
        subCommands.put("boss", new BossCommand(this, bossConfigLoader, bossConfigRegistry, logger));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String[] args) {
        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        String subCommandName = args[0].toLowerCase();
        SubCommand subCommand = subCommands.get(subCommandName);

        if (subCommand == null) {
            sender.sendMessage(ChatColor.RED + "Unknown subcommand: " + args[0]);
            sender.sendMessage(ChatColor.YELLOW + "Use /ef help for available commands.");
            return true;
        }

        // Check permission
        if (subCommand.getPermission() != null && !sender.hasPermission(subCommand.getPermission())) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }

        // Check player-only requirement
        if (subCommand.isPlayerOnly() && !(sender instanceof org.bukkit.entity.Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        // Check argument count
        String[] subArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
        if (subArgs.length < subCommand.getMinArgs()) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef " + subCommand.getUsage());
            return true;
        }

        try {
            subCommand.execute(sender, subArgs);
        } catch (Exception ex) {
            logger.log(java.util.logging.Level.SEVERE, "Error executing subcommand: " + subCommandName, ex);
            sender.sendMessage(ChatColor.RED + "An error occurred while executing the command.");
        }

        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Complete subcommand names, filtering by permission
            String prefix = args[0].toLowerCase();
            for (String name : subCommands.keySet()) {
                if (!name.startsWith(prefix)) {
                    continue;
                }
                SubCommand subCommand = subCommands.get(name);
                if (subCommand == null) {
                    continue;
                }
                // Preserve public commands where permission is null
                if (subCommand.getPermission() != null
                        && !sender.hasPermission(subCommand.getPermission())) {
                    continue;
                }
                completions.add(name);
            }
        } else if (args.length >= 2) {
            String subCommandName = args[0].toLowerCase();
            SubCommand subCommand = subCommands.get(subCommandName);
            if (subCommand != null) {
                // Enforce parent subcommand permission before delegating
                if (subCommand.getPermission() != null
                        && !sender.hasPermission(subCommand.getPermission())) {
                    return Collections.emptyList();
                }
                String[] subArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
                completions.addAll(subCommand.tabComplete(sender, subArgs));
            }
        }

        Collections.sort(completions);
        return completions;
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "===== EventForge v" + plugin.getDescription().getVersion() + " =====");
        sender.sendMessage(ChatColor.YELLOW + "/ef help" + ChatColor.WHITE + " - Show this help message");
        sender.sendMessage(ChatColor.YELLOW + "/ef version" + ChatColor.WHITE + " - Show plugin version");
        sender.sendMessage(ChatColor.YELLOW + "/ef reload" + ChatColor.WHITE + " - Reload configuration");
        sender.sendMessage(ChatColor.GOLD + "================================");
    }

    public java.util.Map<String, SubCommand> getSubCommands() {
        return subCommands;
    }

    public EventForgePlugin getPlugin() {
        return plugin;
    }

    public EventForgeLogger getLogger() {
        return logger;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public ArenaTeleportService getTeleportService() {
        return teleportService;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public EventBlueprintManager getBlueprintManager() {
        return blueprintManager;
    }
}