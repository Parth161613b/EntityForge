package com.eventforge.boss;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.eventforge.util.EventForgeLogger;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigWriterTest {

    @TempDir
    Path tempDir;

    private Path bossDir;
    private BossConfigLoader loader;
    private BossConfigRegistry registry;
    private BossConfigWriter writer;

    @BeforeEach
    void setUp() {
        bossDir = tempDir.resolve("EntityForge").resolve("Boss");
        loader = new BossConfigLoader(bossDir,
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
        registry = new BossConfigRegistry();
        writer = new BossConfigWriter(null, bossDir);
    }

    // Helper: attempt symlink creation, assume aborted if genuinely unsupported.
    // Unexpected filesystem errors propagate as failures rather than being skipped.
    private Path assumeSymlink(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
            return link;
        } catch (UnsupportedOperationException ex) {
            Assumptions.abort("Symbolic links not supported by filesystem: "
                    + ex.getMessage());
            return null;
        } catch (java.nio.file.AccessDeniedException ex) {
            Assumptions.abort("Symbolic link creation denied by OS permissions: "
                    + ex.getMessage());
            return null;
        } catch (SecurityException ex) {
            Assumptions.abort("Symbolic link creation blocked by security manager: "
                    + ex.getMessage());
            return null;
        } catch (NoSuchFileException ex) {
            // Parent directory missing — setup error, fail the test
            throw ex;
        } catch (FileAlreadyExistsException ex) {
            // Link already exists — setup error, fail the test
            throw ex;
        } catch (IOException ex) {
            // Other IO failures (e.g., Windows privilege restriction) are
            // environmental restrictions — abort the test.
            Assumptions.abort("Symbolic link creation denied by environment: "
                    + ex.getMessage());
            return null;
        }
    }

    @Test
    void testNullInput() {
        assertNull(writer.create(null));
    }

    @Test
    void testEmptyId() {
        assertNull(writer.create(""));
    }

    @Test
    void testLeadingWhitespace() {
        assertNull(writer.create(" test"));
    }

    @Test
    void testTrailingWhitespace() {
        assertNull(writer.create("test "));
    }

    @Test
    void testSpaceInName() {
        assertNull(writer.create("boss name"));
    }

    @Test
    void testSlashInName() {
        assertNull(writer.create("boss/name"));
    }

    @Test
    void testBackslashInName() {
        assertNull(writer.create("boss\\name"));
    }

    @Test
    void testPathTraversal() {
        assertNull(writer.create("../boss"));
    }

    @Test
    void testInvalidPunctuation() {
        assertNull(writer.create("boss.name"));
    }

    @Test
    void testExactly32Characters() {
        String longId = "a".repeat(32);
        BossConfig config = writer.create(longId);
        assertNotNull(config);
        assertEquals(longId, config.id().value());
    }

    @Test
    void test33Characters() {
        assertNull(writer.create("a".repeat(33)));
    }

    @Test
    void testUppercaseNormalization() {
        BossConfig config = writer.create("AncientGuardian");
        assertNotNull(config);
        assertEquals("ancientguardian", config.id().value());
    }

    @Test
    void testValidLowercaseId() {
        BossConfig config = writer.create("example_boss");
        assertNotNull(config);
        assertEquals("example_boss", config.id().value());
    }

    @Test
    void testUnderscoreAndHyphen() {
        BossConfig config = writer.create("boss-01_test");
        assertNotNull(config);
        assertEquals("boss-01_test", config.id().value());
    }

    @Test
    void testSuccessfulGeneration() throws Exception {
        BossConfig config = writer.create("test_boss");
        assertNotNull(config);
        assertEquals("test_boss", config.id().value());
        assertEquals(100.0, config.maxHealth());
        assertTrue(config.enabled());
        assertEquals(EntityType.ZOMBIE, config.entityType());

        Path file = bossDir.resolve("test_boss.yml");
        assertTrue(Files.exists(file));

        List<BossConfig> loaded = loader.loadAll();
        assertEquals(1, loaded.size());
        assertEquals("test_boss", loaded.get(0).id().value());
    }

    @Test
    void testGeneratedIdMatches() throws Exception {
        BossConfig config = writer.create("AncientGuardian");
        assertNotNull(config);
        assertEquals("ancientguardian", config.id().value());
        assertTrue(Files.exists(bossDir.resolve("ancientguardian.yml")));
    }

    @Test
    void testGeneratedYamlValidates() throws Exception {
        BossConfig config = writer.create("validate_boss");
        assertNotNull(config);
        assertEquals(1, config.schemaVersion());
        assertEquals(EntityType.ZOMBIE, config.entityType());
        assertEquals(5, config.attributes().size());
        assertEquals("A custom boss created with EntityForge.", config.description());
    }

    @Test
    void testCorrectDirectory() throws Exception {
        BossConfig config = writer.create("dir_test");
        assertNotNull(config);
        Path file = bossDir.resolve("dir_test.yml");
        assertTrue(Files.exists(file));
        assertTrue(file.startsWith(bossDir));
    }

    @Test
    void testExistingYmlNotOverwritten() throws Exception {
        BossConfig first = writer.create("existing_boss");
        assertNotNull(first);

        Path file = bossDir.resolve("existing_boss.yml");
        byte[] originalBytes = Files.readAllBytes(file);

        assertNull(writer.create("existing_boss"));

        byte[] afterBytes = Files.readAllBytes(file);
        assertArrayEquals(originalBytes, afterBytes);
    }

    @Test
    void testExistingYamlNotOverwritten() throws Exception {
        Files.createDirectories(bossDir);
        Path yamlFile = bossDir.resolve("cross_ext.yaml");
        Files.writeString(yamlFile,
            "boss-schema-version: 1\nid: cross_ext\nenabled: true\ndisplay:\n  name: \"test\"\n  show-name: true\n  description: \"desc\"\nentity:\n  type: ZOMBIE\n  max-health: 50.0\n  attributes:\n    attack-damage: 5.0\n    movement-speed: 0.2\n    armor: 2.0\n    armor-toughness: 1.0\n    knockback-resistance: 0.1\n");

        byte[] originalBytes = Files.readAllBytes(yamlFile);

        assertNull(writer.create("cross_ext"));

        byte[] afterBytes = Files.readAllBytes(yamlFile);
        assertArrayEquals(originalBytes, afterBytes);
    }

    @Test
    void testExistingEmptyYmlPreserved() throws Exception {
        Files.createDirectories(bossDir);
        Path file = bossDir.resolve("empty_file.yml");
        Files.createFile(file);

        assertNull(writer.create("empty_file"));
        assertTrue(Files.exists(file));
        assertEquals(0, Files.size(file));
    }

    @Test
    void testExistingEmptyYamlPreserved() throws Exception {
        Files.createDirectories(bossDir);
        Path file = bossDir.resolve("empty_file.yaml");
        Files.createFile(file);

        assertNull(writer.create("empty_file"));
        assertTrue(Files.exists(file));
        assertEquals(0, Files.size(file));
    }

    @Test
    void testExistingMalformedYmlPreserved() throws Exception {
        Files.createDirectories(bossDir);
        Path file = bossDir.resolve("malformed.yml");
        Files.writeString(file, "this:is:not:valid:yaml");

        assertNull(writer.create("malformed"));
        assertTrue(Files.exists(file));
        assertTrue(String.join("\n", Files.readAllLines(file)).contains("not:valid"));
    }

    @Test
    void testExistingMalformedYamlPreserved() throws Exception {
        Files.createDirectories(bossDir);
        Path file = bossDir.resolve("malformed.yaml");
        Files.writeString(file, "this:is:not:valid:yaml");

        assertNull(writer.create("malformed"));
        assertTrue(Files.exists(file));
        assertTrue(String.join("\n", Files.readAllLines(file)).contains("not:valid"));
    }

    // ===== DIRECTORY SYMLINK TESTS =====

    @Test
    void testBossDirectorySymlinkRejected() throws Exception {
        Path realDir = tempDir.resolve("real_boss_dir");
        Files.createDirectories(realDir.resolve("Boss"));

        Path symlinkDir = tempDir.resolve("linked_boss_dir");
        Path createdLink = assumeSymlink(symlinkDir, realDir.resolve("Boss"));
        if (createdLink == null) return; // assumption aborted

        BossConfigWriter symlinkWriter = new BossConfigWriter(null, symlinkDir.resolve("Boss"));
        BossConfig config = symlinkWriter.create("linked_boss");
        assertNull(config, "Creation through symlinked boss directory should be rejected");
        assertFalse(Files.exists(symlinkDir.resolve("Boss").resolve("linked_boss.yml")),
            "No config should be published through linked directory");
    }

    @Test
    void testEntityForgeParentSymlinkRejected() throws Exception {
        Path realParent = tempDir.resolve("real_entityforge");
        Files.createDirectories(realParent.resolve("Boss"));

        Path symlinkParent = tempDir.resolve("linked_entityforge");
        Path createdLink = assumeSymlink(symlinkParent, realParent);
        if (createdLink == null) return;

        BossConfigWriter symlinkWriter = new BossConfigWriter(null, symlinkParent.resolve("Boss"));
        BossConfig config = symlinkWriter.create("parent_link_boss");
        assertNull(config, "Creation through symlinked EntityForge parent should be rejected");
    }

    @Test
    void testAncestorSymlinkRejected() throws Exception {
        Path realAncestor = tempDir.resolve("real_ancestor");
        Files.createDirectories(realAncestor.resolve("EntityForge").resolve("Boss"));

        Path symlinkAncestor = tempDir.resolve("linked_ancestor");
        Path createdLink = assumeSymlink(symlinkAncestor, realAncestor);
        if (createdLink == null) return;

        BossConfigWriter symlinkWriter = new BossConfigWriter(null,
            symlinkAncestor.resolve("EntityForge").resolve("Boss"));
        BossConfig config = symlinkWriter.create("ancestor_link_boss");
        assertNull(config, "Creation through symlinked ancestor should be rejected");
    }

    @Test
    void testNormalNestedDirectoryCreation() throws Exception {
        Path nestedBossDir = tempDir.resolve("new_nested").resolve("EntityForge").resolve("Boss");
        BossConfigWriter nestedWriter = new BossConfigWriter(null, nestedBossDir);
        BossConfig config = nestedWriter.create("nested_boss");
        assertNotNull(config, "Normal nested directory creation should succeed");
        assertTrue(Files.exists(nestedBossDir.resolve("nested_boss.yml")),
            "Config should exist in intended Boss directory");
    }

    // ===== TARGET SYMLINK TESTS =====

    @Test
    void testExistingYmlSymlinkNotOverwritten() throws Exception {
        Files.createDirectories(bossDir);
        Path createdLink = assumeSymlink(
            bossDir.resolve("target_link.yml"),
            bossDir.resolve("target_link_target.yml")
        );
        if (createdLink == null) return;

        Path target = bossDir.resolve("target_link_target.yml");
        Files.writeString(target, "boss-schema-version: 1\nid: target_link_target\nenabled: true\ndisplay:\n  name: \"test\"\n  show-name: true\n  description: \"desc\"\nentity:\n  type: ZOMBIE\n  max-health: 50.0\n  attributes:\n    attack-damage: 5.0\n    movement-speed: 0.2\n    armor: 2.0\n    armor-toughness: 1.0\n    knockback-resistance: 0.1\n");

        assertTrue(Files.isSymbolicLink(bossDir.resolve("target_link.yml")));
        assertNull(writer.create("target_link"),
            "Creation with existing .yml symlink target should be rejected");
        assertTrue(Files.isSymbolicLink(bossDir.resolve("target_link.yml")),
            "Symbolic link should remain untouched");
    }

    @Test
    void testExistingYamlSymlinkNotOverwritten() throws Exception {
        Files.createDirectories(bossDir);
        Path createdLink = assumeSymlink(
            bossDir.resolve("target_link.yaml"),
            bossDir.resolve("target_link_target.yaml")
        );
        if (createdLink == null) return;

        Path target = bossDir.resolve("target_link_target.yaml");
        Files.writeString(target, "boss-schema-version: 1\nid: target_link_target\nenabled: true\ndisplay:\n  name: \"test\"\n  show-name: true\n  description: \"desc\"\nentity:\n  type: ZOMBIE\n  max-health: 50.0\n  attributes:\n    attack-damage: 5.0\n    movement-speed: 0.2\n    armor: 2.0\n    armor-toughness: 1.0\n    knockback-resistance: 0.1\n");

        assertTrue(Files.isSymbolicLink(bossDir.resolve("target_link.yaml")));
        assertNull(writer.create("target_link"),
            "Creation with existing .yaml symlink target should be rejected");
        assertTrue(Files.isSymbolicLink(bossDir.resolve("target_link.yaml")),
            "Symbolic link should remain untouched");
    }

    @Test
    void testDanglingYmlSymlinkRejected() throws Exception {
        Files.createDirectories(bossDir);
        Path createdLink = assumeSymlink(
            bossDir.resolve("dangling.yml"),
            bossDir.resolve("nonexistent.yml")
        );
        if (createdLink == null) return;

        assertTrue(Files.isSymbolicLink(bossDir.resolve("dangling.yml")),
            "Dangling link should exist");
        assertTrue(Files.exists(bossDir.resolve("dangling.yml"), LinkOption.NOFOLLOW_LINKS),
            "Dangling link should be detected as existing with NOFOLLOW_LINKS");

        assertNull(writer.create("dangling"),
            "Creation with dangling .yml symlink should be rejected");
        assertTrue(Files.isSymbolicLink(bossDir.resolve("dangling.yml")),
            "Dangling symlink should still exist");
    }

    @Test
    void testDanglingYamlSymlinkRejected() throws Exception {
        Files.createDirectories(bossDir);
        Path createdLink = assumeSymlink(
            bossDir.resolve("dangling.yaml"),
            bossDir.resolve("nonexistent.yaml")
        );
        if (createdLink == null) return;

        assertTrue(Files.isSymbolicLink(bossDir.resolve("dangling.yaml")));
        assertTrue(Files.exists(bossDir.resolve("dangling.yaml"), LinkOption.NOFOLLOW_LINKS));

        assertNull(writer.create("dangling_yaml"),
            "Creation with dangling .yaml symlink should be rejected");
        assertTrue(Files.isSymbolicLink(bossDir.resolve("dangling.yaml")));
    }

    @Test
    void testNoPartialFileAfterFailure() throws Exception {
        Path badDir = tempDir.resolve("bad");
        Files.createFile(badDir);
        BossConfigWriter badWriter = new BossConfigWriter(null, badDir.resolve("Boss"));
        assertNull(badWriter.create("fail_boss"));
        assertFalse(Files.exists(badDir.resolve("Boss").resolve("fail_boss.yml")));
    }

    @Test
    void testNoTempFilesLeftBehind() throws Exception {
        assertNotNull(writer.create("temp_test"));
        int tmpCount = countTmpFiles(bossDir);
        assertEquals(0, tmpCount);
    }

    @Test
    void testDuplicateRegistryIdRejected() throws Exception {
        BossConfig first = writer.create("dup_registry");
        assertNotNull(first);
        assertTrue(registry.register(first));
        assertNull(writer.create("dup_registry"));
    }

    @Test
    void testConcurrentCreationSameId() throws Exception {
        String id = "concurrent_boss";
        int threadCount = 8;
        Thread[] threads = new Thread[threadCount];
        BossConfig[] results = new BossConfig[threadCount];
        CountDownLatch latch = new CountDownLatch(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            threads[i] = new Thread(() -> {
                try { barrier.await(); } catch (Exception ignored) {}
                results[idx] = writer.create(id);
                latch.countDown();
            });
            threads[i].start();
        }

        latch.await();

        int successCount = 0;
        for (int i = 0; i < threadCount; i++) {
            if (results[i] != null) successCount++;
        }
        assertEquals(1, successCount, "Expected exactly 1 successful creation");

        int ymlCount = 0, yamlCount = 0;
        if (Files.isDirectory(bossDir)) {
            for (Path p : Files.list(bossDir).toList()) {
                String name = p.getFileName().toString();
                if (name.equals(id + ".yml")) ymlCount++;
                if (name.equals(id + ".yaml")) yamlCount++;
            }
        }
        assertEquals(1, ymlCount);
        assertEquals(0, yamlCount);

        int tmpCount = countTmpFiles(bossDir);
        assertEquals(0, tmpCount);

        List<BossConfig> loaded = loader.loadAll();
        assertEquals(1, loaded.size());
        assertEquals(id, loaded.get(0).id().value());
    }

    @Test
    void testNormalBossPath() throws Exception {
        BossConfig config = writer.create("normal_boss");
        assertNotNull(config);
        Path file = bossDir.resolve("normal_boss.yml");
        assertTrue(Files.exists(file));
        assertTrue(file.startsWith(bossDir));
    }

    @Test
    void testNoTempFilesAfterSuccess() throws Exception {
        assertNotNull(writer.create("cleanup_test"));
        assertEquals(0, countTmpFiles(bossDir));
    }

    private int countTmpFiles(Path dir) {
        if (!Files.isDirectory(dir)) return 0;
        try (var stream = Files.list(dir)) {
            int count = 0;
            for (Path p : stream.toList()) {
                if (p.getFileName().toString().endsWith(".tmp")) count++;
            }
            return count;
        } catch (IOException e) {
            return -1;
        }
    }
}
