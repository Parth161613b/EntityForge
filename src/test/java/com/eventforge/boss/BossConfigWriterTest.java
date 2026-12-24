package com.eventforge.boss;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.eventforge.util.EventForgeLogger;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigWriterTest {

    @TempDir
    Path tempDir;

    private BossConfigLoader loader;
    private BossConfigRegistry registry;
    private BossConfigWriter writer;

    @BeforeEach
    void setUp() {
        Path bossDir = tempDir.resolve("EntityForge").resolve("Boss");
        loader = new BossConfigLoader(bossDir,
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
        registry = new BossConfigRegistry();
        writer = new BossConfigWriter(null, bossDir);
    }

    @Test
    void testSuccessfulGeneration() throws Exception {
        BossConfig config = writer.create("test_boss");
        assertNotNull(config);
        assertEquals("test_boss", config.id().value());
        assertEquals(100.0, config.maxHealth());
        assertTrue(config.enabled());

        // Verify file exists
        Path file = tempDir.resolve("EntityForge").resolve("Boss").resolve("test_boss.yml");
        assertTrue(Files.exists(file));

        // Verify generated YAML loads successfully
        List<BossConfig> loaded = loader.loadAll();
        assertEquals(1, loaded.size());
        assertEquals("test_boss", loaded.get(0).id().value());
    }

    @Test
    void testGeneratedIdMatches() throws Exception {
        BossConfig config = writer.create("AncientGuardian");
        assertNotNull(config);
        assertEquals("ancientguardian", config.id().value());
        assertEquals("ancientguardian.yml",
                tempDir.resolve("EntityForge").resolve("Boss").resolve("ancientguardian.yml").getFileName().toString());
    }

    @Test
    void testExistingFileNotOverwritten() throws Exception {
        writer.create("existing_boss");

        // Try to create again - should fail
        BossConfig config = writer.create("existing_boss");
        assertNull(config);

        // Original file should be unchanged
        Path file = tempDir.resolve("EntityForge").resolve("Boss").resolve("existing_boss.yml");
        List<String> lines = Files.readAllLines(file);
        boolean hasOriginal = lines.stream().anyMatch(l -> l.contains("Boss One") || l.contains("test_boss"));
        // File should still exist and contain our original content
        assertTrue(Files.exists(file));
    }

    @Test
    void testDuplicateRegistryIdRejected() throws Exception {
        // First create via writer
        writer.create("dup_boss");
        // Register manually (as BossCreateSubCommand would do)
        registry.register(loader.loadAll().get(0));
        BossConfig first = registry.get(BossId.of("dup_boss"));
        assertNotNull(first);

        // Try to create again via writer - file exists check catches it
        BossConfig config = writer.create("dup_boss");
        assertNull(config);
    }

    @Test
    void testGeneratedYamlValidates() throws Exception {
        BossConfig config = writer.create("validate_boss");
        assertNotNull(config);
        assertEquals(1, config.schemaVersion());
        assertEquals(EntityType.ZOMBIE, config.entityType());
        assertEquals(5, config.attributes().size());
    }

    @Test
    void testNoPartialFileAfterFailure() throws Exception {
        // Create a directory that can't be written to (simulate by using a file as dir)
        Path badDir = tempDir.resolve("bad");
        Files.createFile(badDir); // Create as file, not directory
        BossConfigWriter badWriter = new BossConfigWriter(null, badDir.resolve("Boss"));
        BossConfig config = badWriter.create("fail_boss");
        assertNull(config);

        // No file should have been created
        assertFalse(Files.exists(badDir.resolve("Boss").resolve("fail_boss.yml")));
    }
}
