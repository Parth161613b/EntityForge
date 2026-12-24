package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.logging.Level;

public class BossConfigWriter {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final Path bossDir;

    public BossConfigWriter(JavaPlugin plugin, Path bossDir) {
        this.plugin = plugin;
        this.logger = plugin != null ? new EventForgeLogger(plugin)
                : new EventForgeLogger(java.util.logging.Logger.getGlobal());
        this.bossDir = bossDir;
    }

    public BossConfig create(String bossId) {
        Path targetFile = bossDir.resolve(bossId + ".yml");

        String yamlContent = generateTemplate(bossId);

        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yamlContent);
        } catch (Exception ex) {
            logger.warning("[EventForge] Failed to parse generated boss YAML: " + ex.getMessage());
            return null;
        }

        BossConfig validated = validateConfig(config, bossId);
        if (validated == null) {
            logger.warning("[EventForge] Generated boss config failed validation: " + bossId);
            return null;
        }

        try {
            Files.createDirectories(bossDir);
        } catch (IOException ex) {
            logger.warning("[EventForge] Cannot create Boss directory: " + ex.getMessage());
            return null;
        }

        if (Files.exists(targetFile)) {
            logger.warning("[EventForge] Boss config already exists: " + targetFile);
            return null;
        }

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile(bossDir, bossId + "-", ".tmp");
            Files.writeString(tempFile, yamlContent);
            try {
                Files.move(tempFile, targetFile, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) {
                Files.move(tempFile, targetFile);
            }
            tempFile = null;
        } catch (IOException ex) {
            logger.warning("[EventForge] Failed to write boss config: " + ex.getMessage());
            return null;
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }

        logger.info("[EventForge] Created boss config: " + targetFile);
        return validated;
    }

    private String generateTemplate(String bossId) {
        StringBuilder sb = new StringBuilder();
        sb.append("# EventForge Boss Configuration\n");
        sb.append("# Schema version 1 - compatible with BossConfigLoader\n");
        sb.append("boss-schema-version: 1\n");
        sb.append("\n");
        sb.append("# Unique boss identifier (lowercase, [a-z0-9_-]{1,32})\n");
        sb.append("id: ").append(bossId).append("\n");
        sb.append("\n");
        sb.append("# Whether this boss definition is active\n");
        sb.append("enabled: true\n");
        sb.append("\n");
        sb.append("display:\n");
        sb.append("  # Boss display name (supports MiniMessage color codes)\n");
        sb.append("  name: \"<red>Example Boss\"\n");
        sb.append("  # Whether to show the boss name above the entity\n");
        sb.append("  show-name: true\n");
        sb.append("  # Description of this boss encounter\n");
        sb.append("  description: \"A custom boss created with EntityForge.\"\n");
        sb.append("\n");
        sb.append("entity:\n");
        sb.append("  # Vanilla Minecraft entity type (uppercase enum name)\n");
        sb.append("  type: ZOMBIE\n");
        sb.append("  # Maximum health in hit points\n");
        sb.append("  max-health: 100.0\n");
        sb.append("\n");
        sb.append("  # Entity attributes (values must be finite and within valid ranges)\n");
        sb.append("  attributes:\n");
        sb.append("    attack-damage: 10.0\n");
        sb.append("    movement-speed: 0.28\n");
        sb.append("    armor: 8.0\n");
        sb.append("    armor-toughness: 4.0\n");
        sb.append("    knockback-resistance: 0.5\n");
        return sb.toString();
    }

    private BossConfig validateConfig(YamlConfiguration config, String expectedBossId) {
        if (!config.isInt("boss-schema-version")) {
            return null;
        }
        if (config.getInt("boss-schema-version") != 1) {
            return null;
        }

        if (!config.isString("id")) {
            return null;
        }
        String id = config.getString("id");
        if (!id.equals(expectedBossId)) {
            return null;
        }

        BossId parsedId;
        try {
            parsedId = BossId.of(id);
        } catch (IllegalArgumentException ex) {
            return null;
        }

        if (!config.isConfigurationSection("display")) {
            return null;
        }
        var display = config.getConfigurationSection("display");
        if (!display.isString("name")) {
            return null;
        }
        String displayName = display.getString("name");
        boolean showName = display.getBoolean("show-name", true);
        String description = display.getString("description", "");

        if (!config.isConfigurationSection("entity")) {
            return null;
        }
        var entity = config.getConfigurationSection("entity");
        if (!entity.isString("type")) {
            return null;
        }
        org.bukkit.entity.EntityType entityType;
        try {
            entityType = org.bukkit.entity.EntityType.valueOf(entity.getString("type").toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }

        if (!entity.isDouble("max-health") && !entity.isInt("max-health")) {
            return null;
        }
        double maxHealth = entity.getDouble("max-health");
        if (maxHealth <= 0 || Double.isNaN(maxHealth) || Double.isInfinite(maxHealth)) {
            return null;
        }

        var attributes = new java.util.ArrayList<BossAttribute>();
        if (entity.isConfigurationSection("attributes")) {
            var attrSection = entity.getConfigurationSection("attributes");
            for (String key : attrSection.getKeys(false)) {
                if (!attrSection.isDouble(key) && !attrSection.isInt(key)) {
                    return null;
                }
                double value = attrSection.getDouble(key);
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

        return new BossConfig(1, parsedId, true, displayName, showName,
                description, entityType, maxHealth, attributes);
    }

    private boolean isValidAttribute(String name) {
        return switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "attack-damage", "movement-speed", "armor",
                 "armor-toughness", "knockback-resistance" -> true;
            default -> false;
        };
    }

    private boolean isValidAttributeValue(String name, double value) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return switch (lower) {
            case "attack-damage", "armor", "armor-toughness" -> value >= 0;
            case "movement-speed" -> value > 0;
            case "knockback-resistance" -> value >= 0 && value <= 1;
            default -> true;
        };
    }
}