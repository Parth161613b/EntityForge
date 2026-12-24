package com.eventforge.command.arena;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.teleport.ArenaTeleportService;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.location.WorldReference;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.UUID;

public class ArenaCommand implements SubCommand {
    private final EventForgeCommand parent;
    private final ArenaManager arenaManager;
    private final ArenaTeleportService teleportService;
    private final EventForgeLogger logger;
    private final Map<String, ArenaSubCommand> subCommands = new LinkedHashMap<>();

    public ArenaCommand(EventForgeCommand parent, ArenaManager arenaManager,
                        ArenaTeleportService teleportService, EventForgeLogger logger) {
        this.parent = parent;
        this.arenaManager = arenaManager;
        this.teleportService = teleportService;
        this.logger = logger;
        registerSubCommands();
    }

    private void registerSubCommands() {
        subCommands.put("create", new ArenaCreateSubCommand(this));
        subCommands.put("delete", new ArenaDeleteSubCommand(this));
        subCommands.put("list", new ArenaListSubCommand(this));
        subCommands.put("info", new ArenaInfoSubCommand(this));
        subCommands.put("validate", new ArenaValidateSubCommand(this));
        subCommands.put("reload", new ArenaReloadSubCommand(this));
        subCommands.put("pos1", new ArenaPos1SubCommand(this));
        subCommands.put("pos2", new ArenaPos2SubCommand(this));
        subCommands.put("set-lobby", new ArenaSetLobbySubCommand(this));
        subCommands.put("set-exit", new ArenaSetExitSubCommand(this));
        subCommands.put("set-spectator", new ArenaSetSpectatorSubCommand(this));
        subCommands.put("set-spawn", new ArenaSetSpawnSubCommand(this));
        subCommands.put("set-team-spawn", new ArenaSetTeamSpawnSubCommand(this));
        subCommands.put("set-mob-spawn", new ArenaSetMobSpawnSubCommand(this));
        subCommands.put("set-boss-spawn", new ArenaSetBossSpawnSubCommand(this));
        subCommands.put("set-celebration", new ArenaSetCelebrationSubCommand(this));
        subCommands.put("tpa", new ArenaTpaSubCommand(this));
        subCommands.put("tp", new ArenaTpSubCommand(this));
        subCommands.put("tpall", new ArenaTpallSubCommand(this));
        subCommands.put("tpall-confirm", new ArenaTpallConfirmSubCommand(this));
    }

    @Override
    public String getName() { return "arena"; }
    @Override
    public String getPermission() { return "eventforge.arena.create"; }
    @Override
    public boolean isPlayerOnly() { return false; }
    @Override
    public int getMinArgs() { return 1; }
    @Override
    public String getUsage() { return "arena <subcommand> [args...]"; }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef arena <subcommand> [args...]");
            sender.sendMessage(ChatColor.YELLOW + "Subcommands: create, delete, list, info, validate, reload, "
                    + "pos1, pos2, set-lobby, set-exit, set-spectator, set-spawn, "
                    + "set-team-spawn, set-mob-spawn, set-boss-spawn, set-celebration, "
                    + "tpa, tp, tpall, tpall-confirm");
            return;
        }
        String subCommandName = args[0].toLowerCase();
        ArenaSubCommand subCommand = subCommands.get(subCommandName);
        if (subCommand == null) {
            sender.sendMessage(ChatColor.RED + "Unknown arena subcommand: " + args[0]);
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
            ArenaSubCommand subCommand = subCommands.get(subCommandName);
            if (subCommand != null) {
                String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
                completions.addAll(subCommand.tabComplete(sender, subArgs));
            }
        }
        Collections.sort(completions);
        return completions;
    }

    public ArenaManager getArenaManager() { return arenaManager; }
    public ArenaTeleportService getTeleportService() { return teleportService; }
    public EventForgeLogger getLogger() { return logger; }
    public EventForgeCommand getParent() { return parent; }

    protected ArenaId parseArenaId(String idStr) {
        try { return ArenaId.of(idStr); } catch (IllegalArgumentException ex) { return null; }
    }

    protected String parseTeamId(String teamStr) {
        if (teamStr == null || teamStr.isBlank()) return null;
        return teamStr.trim().toLowerCase(java.util.Locale.ROOT);
    }

    protected String parseSpawnId(String spawnStr) {
        if (spawnStr == null || spawnStr.isBlank()) return null;
        return spawnStr.trim();
    }

    protected Optional<StoredLocation> getPlayerStoredLocation(Player player) {
        Location loc = player.getLocation();
        WorldReference worldRef = new WorldReference(
                loc.getWorld().getUID(), loc.getWorld().getName()
        );
        return Optional.of(new StoredLocation(
                worldRef.uuid(), worldRef.name(),
                loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch()
        ));
    }

    protected void sendMessage(CommandSender sender, ChatColor color, String message) {
        sender.sendMessage(color + message);
    }

    public interface ArenaSubCommand extends SubCommand { }
}