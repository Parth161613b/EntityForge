package com.eventforge.config;

import com.eventforge.util.EventForgeLogger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Loads and parses YAML configuration files for EventForge.
 * <p>
 * Handles config.yml with defaults and provides access to raw configuration
 * maps for other configuration sections.
 */
public class ConfigLoader {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final Path configPath;
    private final Path dataFolder;

    public ConfigLoader(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dataFolder = plugin.getDataFolder().toPath();
        this.configPath = dataFolder.resolve("config.yml");
        this.logger = new EventForgeLogger(plugin);
    }

    /**
     * Loads the main configuration from config.yml.
     * <p>
     * If config.yml does not exist, creates it with default values.
     * If config.yml exists, merges with defaults (missing keys are filled in).
     *
     * @return populated PluginConfig instance
     * @throws IOException if configuration cannot be read or written
     */
    public PluginConfig load() throws IOException {
        // Ensure data folder exists
        Files.createDirectories(dataFolder);

        YamlConfiguration config;
        YamlConfiguration defaults = buildDefaults();

        if (!Files.exists(configPath)) {
            logger.info("config.yml not found, creating with defaults");
            config = defaults;
            save(config);
        } else {
            logger.info("Loading existing config.yml");
            config = YamlConfiguration.loadConfiguration(configPath.toFile());
            // Merge defaults for any missing keys
            mergeDefaults(config, defaults);
            save(config);
        }

        return buildPluginConfig(config);
    }

    /**
     * Reloads configuration from disk.
     *
     * @return refreshed PluginConfig instance
     * @throws IOException if configuration cannot be read
     */
    public PluginConfig reload() throws IOException {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(configPath.toFile());
        YamlConfiguration defaults = buildDefaults();
        mergeDefaults(config, defaults);
        save(config);
        return buildPluginConfig(config);
    }

    /**
     * Saves the configuration to config.yml.
     */
    public void save(YamlConfiguration config) throws IOException {
        config.save(configPath.toFile());
    }

    /**
     * Builds default configuration values.
     */
    private YamlConfiguration buildDefaults() {
        YamlConfiguration defaults = new YamlConfiguration();

        defaults.set("locale", "en");
        defaults.set("debug-mode", false);
        defaults.set("global-session-limit", 1);
        defaults.set("disconnect-grace-period-seconds", 300);
        defaults.set("multiverse-enabled", false);
        defaults.set("multiverse-mode", "EVENTFORGE");

        // Arena defaults
        defaults.set("arena.default-spawn-radius", 5);
        defaults.set("arena.max-spectators", 20);

        // Event defaults
        defaults.set("event.countdown-seconds", 10);
        defaults.set("event.intermission-seconds", 30);

        // Mob defaults
        defaults.set("mobs.max-active-per-session", 50);
        defaults.set("mobs.spawn-batch-size", 5);
        defaults.set("mobs.spawn-interval-ticks", 20);

        // Reward defaults
        defaults.set("rewards.fireworks-enabled", true);
        defaults.set("rewards.fireworks-rockets-per-burst", 3);
        defaults.set("rewards.fireworks-burst-count", 5);

        return defaults;
    }

    /**
     * Recursively merges default values into config for missing keys.
     */
    private void mergeDefaults(YamlConfiguration config, YamlConfiguration defaults) {
        for (String key : defaults.getKeys(false)) {
            if (!config.contains(key)) {
                config.set(key, defaults.get(key));
            } else {
                // Recurse into sections
                if (defaults.isConfigurationSection(key) && config.isConfigurationSection(key)) {
                    mergeDefaults(
                            config.getConfigurationSection(key),
                            defaults.getConfigurationSection(key)
                    );
                }
            }
        }
    }

    /**
     * Recursively merges default values into a ConfigurationSection.
     */
    private void mergeDefaults(ConfigurationSection config, ConfigurationSection defaults) {
        for (String key : defaults.getKeys(false)) {
            if (!config.contains(key)) {
                config.set(key, defaults.get(key));
            } else {
                if (defaults.isConfigurationSection(key) && config.isConfigurationSection(key)) {
                    mergeDefaults(
                            config.getConfigurationSection(key),
                            defaults.getConfigurationSection(key)
                    );
                }
            }
        }
    }

    /**
     * Builds a PluginConfig from a YamlConfiguration.
     */
    private PluginConfig buildPluginConfig(YamlConfiguration config) {
        String locale = config.getString("locale", "en");
        boolean debugMode = config.getBoolean("debug-mode", false);
        int globalSessionLimit = config.getInt("global-session-limit", 1);
        int gracePeriod = config.getInt("disconnect-grace-period-seconds", 300);
        boolean multiverseEnabled = config.getBoolean("multiverse-enabled", false);
        String multiverseMode = config.getString("multiverse-mode", "EVENTFORGE");

        return new PluginConfig(
                config.getValues(true),
                locale,
                debugMode,
                globalSessionLimit,
                gracePeriod,
                multiverseEnabled,
                multiverseMode
        );
    }
}