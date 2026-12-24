package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import com.eventforge.util.EventForgeLogger;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;

public class BossConfigLoader {

    private static final int SUPPORTED_SCHEMA_VERSION = 1;

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final Path bossDir;

    /**
     * The boss configuration directory is always
     * {@code plugins/EntityForge/Boss/}, regardless of the plugin's
     * data folder name (which is {@code plugins/EventForge/}).
     * <p>
     * We resolve {@code getDataFolder().getParent()} (the {@code plugins/}
     * directory) and then descend into {@code EntityForge/Boss/}.
     */
    public BossConfigLoader(JavaPlugin plugin) {
        this(plugin.getDataFolder().toPath().getParent()
                .resolve("EntityForge").resolve("Boss"),
                new EventForgeLogger(plugin));
    }

    /**
     * Test constructor that accepts the boss directory directly.
     */
    BossConfigLoader(Path bossDir, EventForgeLogger logger) {
        this.plugin = null;
        this.logger = logger;
        this.bossDir = bossDir;
    }

    /**
     * Returns the boss directory path used by this loader.
     * Package-private for test verification.
     */
    Path getBossDir() {
        return bossDir;
    }

    public List<BossConfig> loadAll() {
        List<BossConfig> configs = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        try {
            Files.createDirectories(bossDir);
        } catch (IOException ex) {
            logger.warning("[EventForge] Cannot create Boss directory: " + ex.getMessage());
            return configs;
        }

        List<Path> files;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(bossDir, "*.{yml,yaml}")) {
            files = new ArrayList<>();
            for (Path file : stream) {
                files.add(file);
            }
        } catch (IOException ex) {
            logger.warning("[EventForge] Cannot read Boss directory: " + ex.getMessage());
            return configs;
        }

        files.sort(Comparator.comparing(p -> p.getFileName().toString()));

        for (Path file : files) {
            String fileName = file.getFileName().toString();
            try {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(file.toFile());
                BossConfig bossConfig = parseAndValidate(config, fileName);
                if (bossConfig != null) {
                    if (seenIds.contains(bossConfig.id().value())) {
                        logger.warning(
                                "[EventForge] Duplicate boss ID: " + bossConfig.id()
                                        + " in " + fileName + " - skipping"
                        );
                        continue;
                    }
                    seenIds.add(bossConfig.id().value());
                    configs.add(bossConfig);
                    logger.info("[EventForge] Loaded boss config: " + bossConfig.id());
                }
            } catch (Exception ex) {
                logger.warning("[EventForge] Failed to load boss config from " + fileName
                        + ": " + ex.getMessage());
            }
        }

        logger.info("[EventForge] Loaded " + configs.size() + " boss configuration(s)");
        return configs;
    }

    private BossConfig parseAndValidate(YamlConfiguration config, String fileName) {
        if (!config.isInt("boss-schema-version")) {
            logger.warning("[EventForge] Invalid or missing boss-schema-version in " + fileName);
            return null;
        }
        int schemaVersion = config.getInt("boss-schema-version");
        if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            logger.warning("[EventForge] Unsupported schema version " + schemaVersion
                    + " in " + fileName + " (expected " + SUPPORTED_SCHEMA_VERSION + ")");
            return null;
        }

        if (!config.isString("id")) {
            logger.warning("[EventForge] Missing or invalid 'id' in " + fileName);
            return null;
        }
        BossId id;
        try {
            id = BossId.of(config.getString("id"));
        } catch (IllegalArgumentException ex) {
            logger.warning("[EventForge] Invalid boss ID in " + fileName + ": " + ex.getMessage());
            return null;
        }

        boolean enabled = config.getBoolean("enabled", true);

        if (!config.isConfigurationSection("display")) {
            logger.warning("[EventForge] Missing 'display' section in " + fileName);
            return null;
        }
        ConfigurationSection display = config.getConfigurationSection("display");
        if (!display.isString("name")) {
            logger.warning("[EventForge] Missing 'display.name' in " + fileName);
            return null;
        }
        String displayName = display.getString("name");
        boolean showName = display.getBoolean("show-name", true);
        String description = display.getString("description", "");

        if (!config.isConfigurationSection("entity")) {
            logger.warning("[EventForge] Missing 'entity' section in " + fileName);
            return null;
        }
        ConfigurationSection entity = config.getConfigurationSection("entity");
        if (!entity.isString("type")) {
            logger.warning("[EventForge] Missing 'entity.type' in " + fileName);
            return null;
        }
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(entity.getString("type").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            logger.warning("[EventForge] Invalid entity type '" + entity.getString("type")
                    + "' in " + fileName);
            return null;
        }

        if (!entity.isDouble("max-health") && !entity.isInt("max-health")) {
            logger.warning("[EventForge] Missing or invalid 'entity.max-health' in " + fileName);
            return null;
        }
        double maxHealth = entity.getDouble("max-health");
        if (maxHealth <= 0 || Double.isNaN(maxHealth) || Double.isInfinite(maxHealth)) {
            logger.warning("[EventForge] Invalid max-health in " + fileName + ": " + maxHealth);
            return null;
        }

        List<BossAttribute> attributes = new ArrayList<>();
        if (entity.isConfigurationSection("attributes")) {
            ConfigurationSection attrSection = entity.getConfigurationSection("attributes");
            for (String key : attrSection.getKeys(false)) {
                if (!attrSection.isDouble(key) && !attrSection.isInt(key)) {
                    logger.warning("[EventForge] Invalid attribute value for '" + key
                            + "' in " + fileName);
                    return null;
                }
                double value = attrSection.getDouble(key);
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    logger.warning("[EventForge] Non-finite attribute value for '" + key
                            + "' in " + fileName);
                    return null;
                }
                if (!isValidAttribute(key)) {
                    logger.warning("[EventForge] Unsupported attribute '" + key
                            + "' in " + fileName);
                    return null;
                }
                if (!isValidAttributeValue(key, value)) {
                    logger.warning("[EventForge] Attribute '" + key + "' value out of range: "
                            + value + " in " + fileName);
                    return null;
                }
                attributes.add(new BossAttribute(key, value));
            }
        }

        return new BossConfig(
                schemaVersion, id, enabled, displayName, showName,
                description, entityType, maxHealth, attributes
        );
    }

    private static final Set<String> VALID_ATTRIBUTES = Set.of(
            "attack-damage",
            "movement-speed",
            "armor",
            "armor-toughness",
            "knockback-resistance"
    );

    private boolean isValidAttribute(String name) {
        return VALID_ATTRIBUTES.contains(name.toLowerCase(Locale.ROOT));
    }

    private boolean isValidAttributeValue(String name, double value) {
        String lower = name.toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "attack-damage", "armor", "armor-toughness" -> value >= 0;
            case "movement-speed" -> value > 0;
            case "knockback-resistance" -> value >= 0 && value <= 1;
            default -> true;
        };
    }
}