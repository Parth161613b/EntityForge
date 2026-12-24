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

    static BossConfig validateConfig(YamlConfiguration config, String fileName) {
        Object schemaVerObj = config.get("boss-schema-version");
        if (schemaVerObj == null) {
            return null;
        }
        int schemaVersion;
        if (schemaVerObj instanceof Number) {
            schemaVersion = ((Number) schemaVerObj).intValue();
        } else if (schemaVerObj instanceof String) {
            try {
                schemaVersion = Integer.parseInt((String) schemaVerObj);
            } catch (NumberFormatException ex) {
                return null;
            }
        } else {
            return null;
        }
        if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            return null;
        }

        if (!config.isString("id")) {
            return null;
        }
        BossId id;
        try {
            id = BossId.of(config.getString("id"));
        } catch (IllegalArgumentException ex) {
            return null;
        }

        boolean enabled = config.getBoolean("enabled", true);

        if (!config.isConfigurationSection("display")) {
            return null;
        }
        ConfigurationSection display = config.getConfigurationSection("display");
        if (!display.isString("name")) {
            return null;
        }
        String displayName = display.getString("name");
        boolean showName = display.getBoolean("show-name", true);
        String description = display.getString("description", "");

        if (!config.isConfigurationSection("entity")) {
            return null;
        }
        ConfigurationSection entity = config.getConfigurationSection("entity");
        if (!entity.isString("type")) {
            return null;
        }
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(entity.getString("type").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }

        Object maxHealthObj = entity.get("max-health");
        double maxHealth;
        if (maxHealthObj instanceof Number) {
            maxHealth = ((Number) maxHealthObj).doubleValue();
        } else if (maxHealthObj instanceof String) {
            try {
                maxHealth = Double.parseDouble((String) maxHealthObj);
            } catch (NumberFormatException ex) {
                return null;
            }
        } else {
            return null;
        }
        if (maxHealth <= 0 || Double.isNaN(maxHealth) || Double.isInfinite(maxHealth)) {
            return null;
        }

        List<BossAttribute> attributes = new ArrayList<>();
        if (entity.isConfigurationSection("attributes")) {
            ConfigurationSection attrSection = entity.getConfigurationSection("attributes");
            for (String key : attrSection.getKeys(false)) {
                Object valObj = attrSection.get(key);
                double value;
                if (valObj instanceof Number) {
                    value = ((Number) valObj).doubleValue();
                } else if (valObj instanceof String) {
                    try {
                        value = Double.parseDouble((String) valObj);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                } else {
                    return null;
                }
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    return null;
                }
                if (!isValidAttribute(key)) {
                    return null;
                }
                if (!isValidAttributeValue(key, value)) {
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

    private BossConfig parseAndValidate(YamlConfiguration config, String fileName) {
        return validateConfig(config, fileName);
    }

    private static final Set<String> VALID_ATTRIBUTES = Set.of(
            "attack-damage",
            "movement-speed",
            "armor",
            "armor-toughness",
            "knockback-resistance"
    );

    private static boolean isValidAttribute(String name) {
        return VALID_ATTRIBUTES.contains(name.toLowerCase(Locale.ROOT));
    }

    private static boolean isValidAttributeValue(String name, double value) {
        String lower = name.toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "attack-damage", "armor", "armor-toughness" -> value >= 0;
            case "movement-speed" -> value > 0;
            case "knockback-resistance" -> value >= 0 && value <= 1;
            default -> true;
        };
    }
}