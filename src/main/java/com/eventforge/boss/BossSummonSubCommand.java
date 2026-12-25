package com.eventforge.boss;

import com.eventforge.boss.BossConfig;
import com.eventforge.boss.BossConfigRegistry;
import com.eventforge.boss.BossId;
import com.eventforge.bootstrap.EventForgePlugin;
import com.eventforge.command.SubCommand;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Handles /ef summon <boss_name> — a root command that spawns a boss
 * at the executing player's location.
 * <p>
 * This is a ROOT command, not a subcommand of /ef boss.
 */
public class BossSummonSubCommand implements SubCommand {

    private final EventForgePlugin plugin;
    private final BossConfigRegistry registry;
    private final BossManager bossManager;
    private final EventForgeLogger logger;

    public BossSummonSubCommand(EventForgePlugin plugin,
                                BossConfigRegistry registry,
                                BossManager bossManager,
                                EventForgeLogger logger) {
        this.plugin = plugin;
        this.registry = registry;
        this.bossManager = bossManager;
        this.logger = logger;
    }

    @Override
    public String getName() {
        return "summon";
    }

    @Override
    public String getPermission() {
        return "eventforge.boss.summon";
    }

    @Override
    public boolean isPlayerOnly() {
        return true;
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public String getUsage() {
        return "summon <boss_name>";
    }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return;
        }

        if (args.length != 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef summon <boss_name>");
            return;
        }

        String rawId = args[0];
        if (rawId == null || rawId.trim().isEmpty()) {
            sender.sendMessage(ChatColor.RED + "Boss ID cannot be empty.");
            return;
        }

        if (!rawId.equals(rawId.trim())) {
            sender.sendMessage(ChatColor.RED + "Boss ID must not have leading or trailing whitespace.");
            return;
        }

        BossId bossId;
        try {
            bossId = BossId.of(rawId);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(ChatColor.RED + "Invalid boss ID: " + ex.getMessage());
            sender.sendMessage(ChatColor.YELLOW + "ID must match [a-z0-9_-]{1,32}");
            return;
        }

        BossConfig config = registry.get(bossId);
        if (config == null) {
            sender.sendMessage(ChatColor.RED + "Unknown boss: " + bossId.value());
            return;
        }

        if (!config.enabled()) {
            sender.sendMessage(ChatColor.RED + "Boss '" + bossId.value() + "' is disabled.");
            return;
        }

        Player player = (Player) sender;
        Location spawnLoc = computeSpawnLocation(player);

        if (spawnLoc == null) {
            sender.sendMessage(ChatColor.RED + "Cannot spawn boss: invalid spawn location.");
            return;
        }

        BossInstance instance = bossManager.spawn(config, spawnLoc);
        if (instance == null) {
            sender.sendMessage(ChatColor.RED + "Failed to spawn boss '" + bossId.value() + "'.");
            sender.sendMessage(ChatColor.YELLOW + "Check server console for details.");
            return;
        }

        sender.sendMessage(ChatColor.GREEN + "Summoned boss '" + config.displayName()
                + "' (" + bossId.value() + ")");
        sender.sendMessage(ChatColor.YELLOW + "Instance UUID: " + instance.entityUuid());
        sender.sendMessage(ChatColor.YELLOW + "World: " + spawnLoc.getWorld().getName()
                + " at " + Math.round(spawnLoc.getX()) + ", "
                + Math.round(spawnLoc.getY()) + ", " + Math.round(spawnLoc.getZ()));
    }

    @Override
    public @NotNull List<String> tabComplete(CommandSender sender, String[] args) {
        if (sender == null || !sender.hasPermission(getPermission())) {
            return Collections.emptyList();
        }
        if (args.length != 1) {
            return Collections.emptyList();
        }

        String prefix = args[0].toLowerCase();
        List<String> suggestions = new ArrayList<>();
        for (BossConfig config : registry.getEnabled()) {
            String id = config.id().value();
            if (id.startsWith(prefix)) {
                suggestions.add(id);
            }
        }
        Collections.sort(suggestions);
        return suggestions;
    }

    private Location computeSpawnLocation(Player player) {
        Location loc = player.getLocation();
        if (loc == null || loc.getWorld() == null) {
            return null;
        }

        // Small horizontal offset in the direction the player faces
        double offset = 2.0;
        double radians = Math.toRadians(loc.getYaw());
        double dx = -Math.sin(radians) * offset;
        double dz = Math.cos(radians) * offset;

        Location spawnLoc = loc.clone();
        spawnLoc.add(dx, 0, dz);
        return spawnLoc;
    }
}