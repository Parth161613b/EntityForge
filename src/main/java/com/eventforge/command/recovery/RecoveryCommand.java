package com.eventforge.command.recovery;

import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.session.SessionManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Top-level handler for {@code /ef recovery} subcommands.
 * <p>
 * Provides administrative recovery operations:
 * <ul>
 *   <li>{@code /ef recovery status} — show recovery statistics</li>
 *   <li>{@code /ef recovery list} — list unresolved recovery records</li>
 *   <li>{@code /ef recovery retry <player> [session-id]} — retry a recovery</li>
 * </ul>
 * All commands require the {@code eventforge.admin.recovery} permission.
 */
public class RecoveryCommand implements SubCommand {

    private final EventForgeCommand parent;
    private final SessionManager sessionManager;
    private final PlayerRestorationService restorationService;
    private final EventForgeLogger logger;
    private final JavaPlugin plugin;

    public RecoveryCommand(EventForgeCommand parent,
                           SessionManager sessionManager,
                           PlayerRestorationService restorationService,
                           EventForgeLogger logger,
                           JavaPlugin plugin) {
        this.parent = parent;
        this.sessionManager = sessionManager;
        this.restorationService = restorationService;
        this.logger = logger;
        this.plugin = plugin;
    }

    @Override
    public String getName() { return "recovery"; }

    @Override
    public String getPermission() { return "eventforge.admin.recovery"; }

    @Override
    public boolean isPlayerOnly() { return false; }

    @Override
    public int getMinArgs() { return 1; }

    @Override
    public String getUsage() { return "recovery <status|list|retry> [player] [session-id]"; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef " + getUsage());
            return;
        }

        String subCommand = args[0].toLowerCase();
        String[] subArgs = new String[Math.max(0, args.length - 1)];
        System.arraycopy(args, 1, subArgs, 0, subArgs.length);

        switch (subCommand) {
            case "status" -> new RecoveryStatusSubCommand(sessionManager, logger)
                    .execute(sender, subArgs);
            case "list" -> new RecoveryListSubCommand(sessionManager, logger)
                    .execute(sender, subArgs);
            case "retry" -> new RecoveryRetrySubCommand(sessionManager, restorationService, logger, plugin)
                    .execute(sender, subArgs);
            default -> sender.sendMessage(
                    ChatColor.RED + "Unknown recovery subcommand: " + subCommand
                            + ". Use: status, list, retry");
        }
    }

    @Override
    public @NotNull List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("status", "list", "retry").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        return List.of();
    }

    public SessionManager getSessionManager() { return sessionManager; }
    public PlayerRestorationService getRestorationService() { return restorationService; }
    public EventForgeLogger getLogger() { return logger; }
    public JavaPlugin getPlugin() { return plugin; }
}