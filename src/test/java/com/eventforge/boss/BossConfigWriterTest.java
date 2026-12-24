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

        Path file = tempDir.resolve("EntityForge").resolve("Boss").resolve("test_boss.yml");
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
        assertEquals("ancientguardian.yml",
                tempDir.resolve("EntityForge").resolve("Boss").resolve("ancientguardian.yml").getFileName().toString());
    }

    @Test
    void testExistingFileNotOverwritten() throws Exception {
        BossConfig first = writer.create("existing_boss");
        assertNotNull(first);

        Path file = tempDir.resolve("EntityForge").resolve("Boss").resolve("existing_boss.yml");
        List<String> originalLines = Files.readAllLines(file);
        String originalContent = String.join("\n", originalLines);

        BossConfig config = writer.create("existing_boss");
        assertNull(config);

        List<String> afterLines = Files.readAllLines(file);
        String afterContent = String.join("\n", afterLines);
        assertEquals(originalContent, afterContent);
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
        Path badDir = tempDir.resolve("bad");
        Files.createFile(badDir);
        BossConfigWriter badWriter = new BossConfigWriter(null, badDir.resolve("Boss"));
        BossConfig config = badWriter.create("fail_boss");
        assertNull(config);
        assertFalse(Files.exists(badDir.resolve("Boss").resolve("fail_boss.yml")));
    }

    @Test
    void testEmptyId() throws Exception {
        BossConfig config = writer.create("");
        assertNull(config);
    }

    @Test
    void testInvalidCharacters() throws Exception {
        BossConfig config = writer.create("invalid name");
        assertNull(config);
    }

    @Test
    void testPathTraversal() throws Exception {
        BossConfig config = writer.create("../boss");
        assertNull(config);
    }

    @Test
    void testSlash() throws Exception {
        BossConfig config = writer.create("boss/name");
        assertNull(config);
    }

    @Test
    void testBackslash() throws Exception {
        BossConfig config = writer.create("boss\\name");
        assertNull(config);
    }

    @Test
    void testUppercaseNormalization() throws Exception {
        BossConfig config = writer.create("AncientGuardian");
        assertNotNull(config);
        assertEquals("ancientguardian", config.id().value());
    }

    @Test
    void testMaxLength() throws Exception {
        String longId = "a".repeat(32);
        BossConfig config = writer.create(longId);
        assertNotNull(config);
        assertEquals(longId, config.id().value());
    }

    @Test
    void testOverLength() throws Exception {
        String longId = "a".repeat(33);
        BossConfig config = writer.create(longId);
        assertNull(config);
    }
}
