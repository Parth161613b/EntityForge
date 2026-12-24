package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Result of a boss configuration creation operation.
 * <p>
 * Captures the validated config, the target path, and a reliable file
 * identity captured immediately after publication. Enables safe cleanup
 * that only deletes the exact file created by this operation.
 */
final class BossConfigCreationResult {

    private final BossConfig config;
    private final Path targetPath;
    private final Object fileKey;

    BossConfigCreationResult(BossConfig config, Path targetPath, Object fileKey) {
        this.config = config;
        this.targetPath = targetPath;
        this.fileKey = fileKey;
    }

    /**
     * Returns the validated boss configuration, or null if creation failed.
     */
    BossConfig config() {
        return config;
    }

    /**
     * Returns true if creation succeeded and a config is available.
     */
    boolean isSuccess() {
        return config != null;
    }

    /**
     * Returns the target file path.
     */
    Path targetPath() {
        return targetPath;
    }

    /**
     * Safely cleans up the created file only if its identity matches
     * what was captured at publication time.
     * <p>
     * Never deletes a file based only on pathname. Verifies that the
     * current file attributes match the captured identity before deleting.
     */
    void safeCleanup(EventForgeLogger logger) {
        if (targetPath == null) {
            return;
        }
        try {
            BasicFileAttributes attrs = Files.readAttributes(
                    targetPath, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attrs.isRegularFile()) {
                logger.warning("[EventForge] Safe cleanup skipped: "
                        + targetPath + " is not a regular file (symlink or special)");
                return;
            }
            Object currentKey = attrs.fileKey();
            if (currentKey == null || !currentKey.equals(fileKey)) {
                logger.warning("[EventForge] Safe cleanup skipped: file identity "
                        + "changed for " + targetPath);
                return;
            }
            Files.deleteIfExists(targetPath);
        } catch (IOException ex) {
            logger.warning("[EventForge] Safe cleanup failed for "
                    + targetPath + ": " + ex.getMessage());
        }
    }
}
