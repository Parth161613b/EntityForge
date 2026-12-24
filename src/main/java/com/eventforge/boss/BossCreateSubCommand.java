package com.eventforge.boss;

import com.eventforge.boss.BossCommand;
import com.eventforge.command.SubCommand;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Handles /ef boss create <boss_name>.
 * <p>
 * Generates a default boss configuration YAML file and registers it
 * in the existing BossConfigRegistry.
 */
public class BossCreateSubCommand implements BossCommand.BossSubCommand {

    private final BossCommand parent;
    private final EventForgeLogger logger;

    public BossCreateSubCommand(BossCommand parent) {
        this.parent = parent;
        this.logger = parent != null && parent.getParent() != null
                ? parent.getParent().getLogger()
                : new EventForgeLogger(java.util.logging.Logger.getGlobal());
    }

    @Override
    public String getName() {
        return "create";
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
        return "boss create <boss_name>";
    }

    @Override
    public void execute(CommandSender sender, String[] args) throws Exception {
        // Check permission
        if (!sender.hasPermission(getPermission())) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return;
        }

        if (args.length != 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /ef boss create <boss_name>");
            return;
        }

        String rawName = args[0];

        // Reject leading/trailing whitespace
        if (!rawName.equals(rawName.trim())) {
            sender.sendMessage(ChatColor.RED + "Boss name must not have leading or trailing whitespace.");
            return;
        }

        BossId bossId;
        try {
            bossId = BossId.of(rawName);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(ChatColor.RED + "Invalid boss ID: " + ex.getMessage());
            sender.sendMessage(ChatColor.YELLOW + "ID must match [a-z0-9_-]{1,32}");
            return;
        }

        // Check for duplicate in registry
        if (parent.getRegistry().contains(bossId)) {
            sender.sendMessage(ChatColor.RED + "A boss configuration with this ID already exists.");
            return;
        }

        // Check for existing file (both .yml and .yaml) using NOFOLLOW_LINKS
        Path bossDir = parent.getLoader().getBossDir();
        Path targetFile = bossDir.resolve(bossId.value() + ".yml");
        Path targetYaml = bossDir.resolve(bossId.value() + ".yaml");
        if (Files.exists(targetFile, LinkOption.NOFOLLOW_LINKS)
                || Files.exists(targetYaml, LinkOption.NOFOLLOW_LINKS)) {
            sender.sendMessage(ChatColor.RED + "A boss configuration file already exists: " + bossId.value());
            return;
        }

        // Create the configuration
        JavaPlugin plugin = parent != null && parent.getParent() != null
                ? parent.getParent().getPlugin()
                : null;
        BossConfigWriter writer = new BossConfigWriter(
                plugin, parent.getLoader().getBossDir());
        BossConfig config = writer.create(bossId.value());

        if (config == null) {
            sender.sendMessage(ChatColor.RED + "Failed to create boss configuration.");
            sender.sendMessage(ChatColor.YELLOW + "Check server console for details.");
            return;
        }

        // Register in the existing registry
        boolean registered = parent.getRegistry().register(config);
        if (!registered) {
            // Race condition: another thread registered first
            sender.sendMessage(ChatColor.RED + "A boss configuration with this ID already exists.");
            // Clean up only the file this operation created
            Path createdFile = writer.getLastCreatedFile();
            if (createdFile != null) {
                try {
                    Files.deleteIfExists(createdFile);
                } catch (Exception ignored) {
                    // Best effort cleanup
                }
            }
            return;
        }

        sender.sendMessage(ChatColor.GREEN + "Boss configuration '" + bossId.value() + "' created successfully.");
        sender.sendMessage(ChatColor.YELLOW + "File: plugins/EntityForge/Boss/" + bossId.value() + ".yml");
    }

    @Override
    public @NotNull List<String> tabComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }

    public BossCommand getParent() {
        return parent;
    }
}
