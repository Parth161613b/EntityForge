package com.eventforge.boss;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.eventforge.util.EventForgeLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigCreationResultTest {

    @TempDir
    Path tempDir;

    private Path bossDir;
    private BossConfigLoader loader;

    @BeforeEach
    void setUp() throws IOException {
        bossDir = tempDir.resolve("EntityForge").resolve("Boss");
        Files.createDirectories(bossDir);
        loader = new BossConfigLoader(bossDir,
                new EventForgeLogger(Logger.getGlobal()));
    }

    // Helper to create a successful result
    private BossConfigCreationResult createSuccessfulResult(String bossId) throws Exception {
        BossConfigWriter writer = new BossConfigWriter(null, bossDir);
        return writer.createOperation(bossId);
    }

    @Test
    void testMatchingFileIdentityDeleted() throws Exception {
        BossConfigCreationResult result = createSuccessfulResult("identity_test");
        assertTrue(result.isSuccess(), "Creation should succeed");

        Path target = result.targetPath();
        assertNotNull(target);
        assertTrue(Files.exists(target));

        // Capture identity before cleanup
        BasicFileAttributes before = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object key = before.fileKey();
        Assumptions.assumeTrue(key != null, "fileKey not supported on this filesystem");

        result.safeCleanup(new EventForgeLogger(Logger.getGlobal()));

        assertFalse(Files.exists(target), "File should be deleted when identity matches");
    }

    @Test
    void testReplacementFileNotDeleted() throws Exception {
        BossConfigCreationResult result = createSuccessfulResult("replacement_test");
        assertTrue(result.isSuccess());

        Path target = result.targetPath();
        Object originalKey = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).fileKey();
        Assumptions.assumeTrue(originalKey != null, "fileKey not supported on this filesystem");

        // Remove original and put a replacement at the same path
        Files.delete(target);
        Path replacement = tempDir.resolve("replacement.yml");
        Files.writeString(replacement, "replacement content");
        Files.move(replacement, target);

        // Capture new identity
        BasicFileAttributes after = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object newKey = after.fileKey();
        Assumptions.assumeTrue(newKey != null, "fileKey not supported on this filesystem");
        assertNotEquals(originalKey, newKey, "Replacement file should have different identity");

        result.safeCleanup(new EventForgeLogger(Logger.getGlobal()));

        assertTrue(Files.exists(target), "Replacement file should not be deleted");
        assertTrue(Files.readString(target).contains("replacement content"),
            "Replacement content should be intact");
    }


    @Test
    void testSymbolicLinkReplacementNotDeletedWhenSupported() throws Exception {
        Path target = bossDir.resolve("symlink_replacement_test.yml");
        BossConfigCreationResult result = createSuccessfulResult("symlink_replacement_test");
        assertTrue(result.isSuccess());

        // Capture original identity
        BasicFileAttributes before = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object originalKey = before.fileKey();
        Assumptions.assumeTrue(originalKey != null, "fileKey not supported on this filesystem");

        // Replace target with a symbolic link
        Files.delete(target);
        Path linkTarget = tempDir.resolve("link_target.yml");
        Files.writeString(linkTarget, "link target content");
        try {
            Files.createSymbolicLink(target, linkTarget);
        } catch (java.nio.file.AccessDeniedException ex) {
            Assumptions.abort("Symbolic link creation denied by OS permissions: "
                    + ex.getMessage());
            return;
        } catch (UnsupportedOperationException ex) {
            Assumptions.abort("Symbolic links not supported by filesystem: "
                    + ex.getMessage());
            return;
        } catch (SecurityException ex) {
            Assumptions.abort("Symbolic link creation blocked by security manager: "
                    + ex.getMessage());
            return;
        } catch (IOException ex) {
            Assumptions.abort("Cannot create symbolic link: " + ex.getMessage());
            return;
        }

        // Verify target is now a symlink
        assertTrue(Files.isSymbolicLink(target));
        assertFalse(Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isRegularFile());

        result.safeCleanup(new EventForgeLogger(Logger.getGlobal()));

        assertTrue(Files.isSymbolicLink(target),
            "Symbolic link should not be deleted by safe cleanup");
    }

    @Test
    void testNullFileKeyRetainsFile() throws Exception {
        // Construct a result with null fileKey
        BossConfig config = new BossConfig(
                1, BossId.of("null_key_test"), true, "Test", true, "desc",
                org.bukkit.entity.EntityType.ZOMBIE, 100.0, java.util.List.of()
        );
        Path target = bossDir.resolve("null_key_test.yml");
        Files.writeString(target, "dummy content");

        BossConfigCreationResult result = new BossConfigCreationResult(config, target, null);
        assertTrue(result.isSuccess());

        result.safeCleanup(new EventForgeLogger(Logger.getGlobal()));

        assertTrue(Files.exists(target),
            "File should be retained when fileKey is null (cannot verify ownership)");
    }

    @Test
    void testMissingTargetNoCrash() throws Exception {
        BossConfig config = new BossConfig(
                1, BossId.of("missing_test"), true, "Test", true, "desc",
                org.bukkit.entity.EntityType.ZOMBIE, 100.0, java.util.List.of()
        );
        Path target = bossDir.resolve("missing_test.yml");
        // Never create the file

        BossConfigCreationResult result = new BossConfigCreationResult(config, target,
                Files.readAttributes(bossDir, BasicFileAttributes.class).fileKey());

        // Should not crash - target doesn't exist
        assertDoesNotThrow(() -> result.safeCleanup(new EventForgeLogger(Logger.getGlobal())));
    }

    @Test
    void testUnsuccessfulResultCannotDelete() throws Exception {
        // Create an unsuccessful result
        BossConfigCreationResult result = new BossConfigCreationResult(null, null, null);
        assertFalse(result.isSuccess());

        // Calling safeCleanup on unsuccessful result should be safe
        assertDoesNotThrow(() -> result.safeCleanup(new EventForgeLogger(Logger.getGlobal())));
    }

    @Test
    void testSuccessfulResultContainsConfig() throws Exception {
        BossConfigCreationResult result = createSuccessfulResult("content_test");
        assertTrue(result.isSuccess());
        assertNotNull(result.config());
        assertEquals("content_test", result.config().id().value());
        assertNotNull(result.targetPath());
        assertTrue(Files.exists(result.targetPath()));
    }

    @Test
    void testSafeCleanupLogsWarningWhenIdentityMismatch() throws Exception {
        BossConfigCreationResult result = createSuccessfulResult("log_identity_test");
        assertTrue(result.isSuccess());

        Path target = result.targetPath();
        assertNotNull(target);
        assertTrue(Files.exists(target));

        BasicFileAttributes before = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object originalKey = before.fileKey();
        Assumptions.assumeTrue(originalKey != null, "fileKey not supported on this filesystem");

        Files.delete(target);
        Path replacement = tempDir.resolve("log_replacement.yml");
        Files.writeString(replacement, "different content");
        Files.move(replacement, target);

        BasicFileAttributes after = Files.readAttributes(
                target, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        Object newKey = after.fileKey();
        Assumptions.assumeTrue(newKey != null, "fileKey not supported on this filesystem");
        assertNotEquals(originalKey, newKey, "Replacement file should have different identity");

        java.util.logging.Logger testLogger = java.util.logging.Logger.getLogger(
                "test.safeCleanup.identity." + System.nanoTime());
        testLogger.setUseParentHandlers(false);
        final java.util.List<java.util.logging.LogRecord> captured = new java.util.ArrayList<>();
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                captured.add(record);
            }
            @Override
            public void flush() {
            }
            @Override
            public void close() {
            }
        };
        testLogger.addHandler(handler);

        try {
            result.safeCleanup(new EventForgeLogger(testLogger));

            assertTrue(Files.exists(target), "Replacement file should not be deleted");
            assertTrue(Files.readString(target).contains("different content"),
                "Replacement content should be intact");

            boolean warningLogged = captured.stream()
                .anyMatch(r -> r.getLevel() == java.util.logging.Level.WARNING
                    && r.getMessage().contains("Safe cleanup skipped")
                    && r.getMessage().contains("file identity"));
            assertTrue(warningLogged,
                "safeCleanup should log a WARNING when file identity does not match");
        } finally {
            testLogger.removeHandler(handler);
        }
    }

    @Test
    void testSafeCleanupLogsWarningWhenNotRegularFile() throws Exception {
        BossConfigCreationResult result = createSuccessfulResult("log_notregular_test");
        assertTrue(result.isSuccess());

        Path target = result.targetPath();
        assertNotNull(target);
        assertTrue(Files.exists(target));

        Files.delete(target);
        Path linkTarget = tempDir.resolve("log_link_target.yml");
        Files.writeString(linkTarget, "link target content");
        try {
            Files.createSymbolicLink(target, linkTarget);
        } catch (java.nio.file.AccessDeniedException ex) {
            Assumptions.abort("Symbolic link creation denied by OS permissions: "
                    + ex.getMessage());
            return;
        } catch (UnsupportedOperationException ex) {
            Assumptions.abort("Symbolic links not supported by filesystem: "
                    + ex.getMessage());
            return;
        } catch (SecurityException ex) {
            Assumptions.abort("Symbolic link creation blocked by security manager: "
                    + ex.getMessage());
            return;
        } catch (IOException ex) {
            Assumptions.abort("Cannot create symbolic link: " + ex.getMessage());
            return;
        }

        assertTrue(Files.isSymbolicLink(target));

        java.util.logging.Logger testLogger = java.util.logging.Logger.getLogger(
                "test.safeCleanup.notregular." + System.nanoTime());
        testLogger.setUseParentHandlers(false);
        final java.util.List<java.util.logging.LogRecord> captured = new java.util.ArrayList<>();
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                captured.add(record);
            }
            @Override
            public void flush() {
            }
            @Override
            public void close() {
            }
        };
        testLogger.addHandler(handler);

        try {
            result.safeCleanup(new EventForgeLogger(testLogger));

            assertTrue(Files.isSymbolicLink(target),
                "Symbolic link should not be deleted by safe cleanup");

            boolean warningLogged = captured.stream()
                .anyMatch(r -> r.getLevel() == java.util.logging.Level.WARNING
                    && r.getMessage().contains("Safe cleanup skipped")
                    && r.getMessage().contains("not a regular file"));
            assertTrue(warningLogged,
                "safeCleanup should log a WARNING when target is not a regular file");
        } finally {
            testLogger.removeHandler(handler);
        }
    }
}
