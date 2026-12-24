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

/**
 * Result of validating a boss configuration YAML.
 * <p>
 * Allows shared validation rules with detailed per-file diagnostics
 * for both startup loading and generated-template validation.
 */
final class BossConfigValidationResult {

    private final BossConfig config;
    private final String error;

    private BossConfigValidationResult(BossConfig config, String error) {
        this.config = config;
        this.error = error;
    }

    /**
     * Returns the validated config, or null if validation failed.
     */
    public BossConfig config() {
        return config;
    }

    /**
     * Returns true if validation succeeded.
     */
    public boolean isValid() {
        return config != null;
    }

    /**
     * Returns the validation error message, or null if valid.
     */
    public String error() {
        return error;
    }

    static BossConfigValidationResult valid(BossConfig config) {
        return new BossConfigValidationResult(config, null);
    }

    static BossConfigValidationResult invalid(String error) {
        return new BossConfigValidationResult(null, error);
    }
}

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
                BossConfigValidationResult result = validateConfig(config, fileName);
                if (result.isValid()) {
                    BossConfig bossConfig = result.config();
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

    static BossConfigValidationResult validateConfig(YamlConfiguration config, String fileName) {
        Object schemaVerObj = config.get("boss-schema-version");
        if (schemaVerObj == null) {
            return BossConfigValidationResult.invalid("Missing boss-schema-version in " + fileName);
        }
        int schemaVersion;
        if (schemaVerObj instanceof Number) {
            schemaVersion = ((Number) schemaVerObj).intValue();
        } else if (schemaVerObj instanceof String) {
            try {
                schemaVersion = Integer.parseInt((String) schemaVerObj);
            } catch (NumberFormatException ex) {
                return BossConfigValidationResult.invalid(
                        "Invalid boss-schema-version in " + fileName + ": " + schemaVerObj
                );
            }
        } else {
            return BossConfigValidationResult.invalid("Invalid boss-schema-version type in " + fileName);
        }
        if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            return BossConfigValidationResult.invalid(
                    "Unsupported schema version " + schemaVersion
                            + " in " + fileName + " (expected " + SUPPORTED_SCHEMA_VERSION + ")"
            );
        }

        if (!config.isString("id")) {
            return BossConfigValidationResult.invalid("Missing or invalid 'id' in " + fileName);
        }
        BossId id;
        try {
            id = BossId.of(config.getString("id"));
        } catch (IllegalArgumentException ex) {
            return BossConfigValidationResult.invalid("Invalid boss ID in " + fileName + ": " + ex.getMessage());
        }

        boolean enabled = config.getBoolean("enabled", true);

        if (!config.isConfigurationSection("display")) {
            return BossConfigValidationResult.invalid("Missing 'display' section in " + fileName);
        }
        ConfigurationSection display = config.getConfigurationSection("display");
        if (!display.isString("name")) {
            return BossConfigValidationResult.invalid("Missing 'display.name' in " + fileName);
        }
        String displayName = display.getString("name");
        boolean showName = display.getBoolean("show-name", true);
        String description = display.getString("description", "");

        if (!config.isConfigurationSection("entity")) {
            return BossConfigValidationResult.invalid("Missing 'entity' section in " + fileName);
        }
        ConfigurationSection entity = config.getConfigurationSection("entity");
        if (!entity.isString("type")) {
            return BossConfigValidationResult.invalid("Missing 'entity.type' in " + fileName);
        }
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(entity.getString("type").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return BossConfigValidationResult.invalid(
                    "Invalid entity type '" + entity.getString("type") + "' in " + fileName
            );
        }

        Object maxHealthObj = entity.get("max-health");
        double maxHealth;
        if (maxHealthObj instanceof Number) {
            maxHealth = ((Number) maxHealthObj).doubleValue();
        } else if (maxHealthObj instanceof String) {
            try {
                maxHealth = Double.parseDouble((String) maxHealthObj);
            } catch (NumberFormatException ex) {
                return BossConfigValidationResult.invalid(
                        "Invalid entity.max-health in " + fileName + ": " + maxHealthObj
                );
            }
        } else {
            return BossConfigValidationResult.invalid("Missing entity.max-health in " + fileName);
        }
        if (maxHealth <= 0 || Double.isNaN(maxHealth) || Double.isInfinite(maxHealth)) {
            return BossConfigValidationResult.invalid("Invalid max-health in " + fileName + ": " + maxHealth);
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
                        return BossConfigValidationResult.invalid(
                                "Invalid attribute value for '" + key + "' in " + fileName
                        );
                    }
                } else {
                    return BossConfigValidationResult.invalid(
                            "Invalid attribute value for '" + key + "' in " + fileName
                    );
                }
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    return BossConfigValidationResult.invalid(
                            "Non-finite attribute value for '" + key + "' in " + fileName
                    );
                }
                if (!isValidAttribute(key)) {
                    return BossConfigValidationResult.invalid(
                            "Unsupported attribute '" + key + "' in " + fileName
                    );
                }
                if (!isValidAttributeValue(key, value)) {
                    return BossConfigValidationResult.invalid(
                            "Attribute '" + key + "' value out of range: " + value + " in " + fileName
                    );
                }
                attributes.add(new BossAttribute(key, value));
            }
        }

        return BossConfigValidationResult.valid(
                new BossConfig(
                        schemaVersion, id, enabled, displayName, showName,
                        description, entityType, maxHealth, attributes
                )
        );
    }

    private BossConfig parseAndValidate(YamlConfiguration config, String fileName) {
        BossConfigValidationResult result = validateConfig(config, fileName);
        return result.isValid() ? result.config() : null;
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