package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.logging.Level;

public class BossConfigWriter {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final Path bossDir;

    public BossConfigWriter(JavaPlugin plugin, Path bossDir) {
        this.plugin = plugin;
        this.logger = plugin != null ? new EventForgeLogger(plugin)
                : new EventForgeLogger(java.util.logging.Logger.getGlobal());
        this.bossDir = bossDir.toAbsolutePath().normalize();
    }

    public BossConfig create(String rawBossId) {
        BossConfigCreationResult result = createOperation(rawBossId);
        return result.isSuccess() ? result.config() : null;
    }

    public BossConfigCreationResult createOperation(String rawBossId) {
        if (rawBossId == null) {
            logger.warning("[EventForge] Invalid boss ID: null input");
            return new BossConfigCreationResult(null, null, null);
        }
        String trimmed = rawBossId.trim();
        if (trimmed.isEmpty()) {
            logger.warning("[EventForge] Invalid boss ID: empty");
            return new BossConfigCreationResult(null, null, null);
        }
        if (!rawBossId.equals(trimmed)) {
            logger.warning("[EventForge] Invalid boss ID: leading/trailing whitespace");
            return new BossConfigCreationResult(null, null, null);
        }

        BossId bossId;
        try {
            bossId = BossId.of(rawBossId);
        } catch (IllegalArgumentException ex) {
            logger.warning("[EventForge] Invalid boss ID: '" + rawBossId + "' - "
                    + ex.getMessage());
            return new BossConfigCreationResult(null, null, null);
        }

        String normalizedId = bossId.value();

        Path ymlFile = bossDir.resolve(normalizedId + ".yml");
        Path yamlFile = bossDir.resolve(normalizedId + ".yaml");

        if (fileExistsNoFollow(ymlFile)) {
            logger.warning("[EventForge] Boss config already exists: " + ymlFile);
            return new BossConfigCreationResult(null, null, null);
        }
        if (fileExistsNoFollow(yamlFile)) {
            logger.warning("[EventForge] Boss config already exists: " + yamlFile);
            return new BossConfigCreationResult(null, null, null);
        }

        if (!isDirectoryHierarchySafe(bossDir)) {
            logger.warning("[EventForge] Boss directory hierarchy is unsafe: "
                    + bossDir + " - refusing to create configuration");
            return new BossConfigCreationResult(null, null, null);
        }

        try {
            Files.createDirectories(bossDir);
        } catch (IOException ex) {
            logger.warning("[EventForge] Cannot create Boss directory: " + ex.getMessage());
            return new BossConfigCreationResult(null, null, null);
        }

        if (!isDirectoryHierarchySafe(bossDir)) {
            logger.warning("[EventForge] Boss directory hierarchy became unsafe "
                    + "after creation: " + bossDir);
            return new BossConfigCreationResult(null, null, null);
        }

        String yamlContent = generateTemplate(normalizedId);

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile(bossDir, normalizedId + "-", ".tmp");
            Files.writeString(tempFile, yamlContent,
                    StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

            YamlConfiguration config = YamlConfiguration.loadConfiguration(tempFile.toFile());
            BossConfigValidationResult validation =
                    BossConfigLoader.validateConfig(config, tempFile.getFileName().toString());
            if (!validation.isValid()) {
                logger.warning("[EventForge] Generated boss config failed validation: "
                        + normalizedId + " - " + validation.error());
                return new BossConfigCreationResult(null, null, null);
            }
            BossConfig validated = validation.config();

            // Final publication-time validation: recheck directory hierarchy
            // immediately before publishing the file.
            if (!isDirectoryHierarchySafe(bossDir)) {
                logger.warning("[EventForge] Boss directory hierarchy became unsafe "
                        + "during publication: " + bossDir);
                return new BossConfigCreationResult(null, null, null);
            }

            // Verify target containment: target must remain a direct child
            // of the normalized Boss directory.
            Path normalizedTarget = ymlFile.toAbsolutePath().normalize();
            if (!normalizedTarget.startsWith(bossDir)
                    || normalizedTarget.getParent() == null
                    || !normalizedTarget.getParent().equals(bossDir)) {
                logger.warning("[EventForge] Target path escapes Boss directory: "
                        + ymlFile);
                return new BossConfigCreationResult(null, null, null);
            }

            Files.move(tempFile, ymlFile);
            tempFile = null;

            Object fileKey = null;
            try {
                BasicFileAttributes attrs = Files.readAttributes(
                        ymlFile, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                fileKey = attrs.fileKey();
            } catch (IOException ex) {
                logger.warning("[EventForge] Could not capture file identity for "
                        + ymlFile + ": " + ex.getMessage());
            }

            return new BossConfigCreationResult(validated, ymlFile, fileKey);
        } catch (java.nio.file.FileAlreadyExistsException ex) {
            logger.warning("[EventForge] Boss config was created by another operation: "
                    + ymlFile);
            return new BossConfigCreationResult(null, null, null);
        } catch (IOException ex) {
            logger.warning("[EventForge] Failed to write boss config: " + ex.getMessage());
            return new BossConfigCreationResult(null, null, null);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private boolean isDirectoryHierarchySafe(Path dir) {
        // Inspect from the configured Boss directory upward toward the filesystem root,
        // using the normalized path. Any inspection failure (permission denied,
        // security exception, or other IOException) is treated as unsafe: fail closed.
        Path current = dir;
        while (current != null) {
            try {
                BasicFileAttributes attrs = Files.readAttributes(
                        current, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (attrs.isSymbolicLink()) {
                    logger.warning("[EventForge] Symbolic link detected in boss directory "
                            + "hierarchy: " + current);
                    return false;
                }
                if (attrs.isRegularFile() || attrs.isOther()) {
                    logger.warning("[EventForge] Non-directory entry in boss directory "
                            + "hierarchy: " + current);
                    return false;
                }
                // attrs.isDirectory() or missing; missing components are simply missing,
                // not unsafe.
            } catch (NoSuchFileException ex) {
                // Genuinely missing component — not unsafe, continue upward.
            } catch (AccessDeniedException ex) {
                logger.warning("[EventForge] Access denied inspecting boss directory "
                        + "hierarchy: " + current + " - " + ex.getMessage());
                return false;
            } catch (SecurityException ex) {
                logger.warning("[EventForge] Security exception inspecting boss directory "
                        + "hierarchy: " + current + " - " + ex.getMessage());
                return false;
            } catch (IOException ex) {
                logger.warning("[EventForge] Cannot inspect boss directory hierarchy: "
                        + current + " - " + ex.getMessage());
                return false;
            }
            Path parent = current.getParent();
            if (parent == null || parent.equals(current)) {
                break;
            }
            current = parent;
        }
        return true;
    }

    private boolean fileExistsNoFollow(Path path) {
        try {
            return Files.exists(path, LinkOption.NOFOLLOW_LINKS);
        } catch (SecurityException ex) {
            logger.warning("[EventForge] Security exception checking file existence: "
                    + path);
            return true;
        }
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
}




