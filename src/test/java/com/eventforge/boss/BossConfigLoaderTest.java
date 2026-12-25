package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

import com.eventforge.util.EventForgeLogger;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigLoaderTest {

    @TempDir
    Path tempDir;

    private BossConfigLoader loader;

    @BeforeEach
    void setUp() {
        loader = new BossConfigLoader(tempDir.resolve("Boss"),
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
    }

    @Test
    void testBossDirectoryPath() {
        Path expected = tempDir.resolve("EntityForge").resolve("Boss");
        BossConfigLoader testLoader = new BossConfigLoader(expected,
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
        assertEquals(expected, testLoader.getBossDir());
    }

    @Test
    void testOldEventForgeDirectoryNotLoaded() throws IOException {
        Path oldBossDir = tempDir.resolve("EventForge").resolve("Boss");
        Files.createDirectories(oldBossDir);
        Path oldYaml = oldBossDir.resolve("old_boss.yml");
        YamlConfiguration c1 = new YamlConfiguration();
        c1.set("boss-schema-version", 1);
        c1.set("id", "old_boss");
        c1.set("display.name", "Old Boss");
        c1.set("entity.type", "ZOMBIE");
        c1.set("entity.max-health", 100.0);
        c1.save(oldYaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size(),
                "Old EventForge/Boss directory should not be scanned");
    }

    @Test
    void testDuplicateIdsDeterministic() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path yaml1 = bossDir.resolve("boss_1.yml");
        YamlConfiguration c1 = new YamlConfiguration();
        c1.set("boss-schema-version", 1);
        c1.set("id", "duplicate_boss");
        c1.set("display.name", "Boss One");
        c1.set("entity.type", "ZOMBIE");
        c1.set("entity.max-health", 100.0);
        c1.save(yaml1.toFile());

        Path yaml2 = bossDir.resolve("boss_2.yml");
        YamlConfiguration c2 = new YamlConfiguration();
        c2.set("boss-schema-version", 1);
        c2.set("id", "duplicate_boss");
        c2.set("display.name", "Boss Two");
        c2.set("entity.type", "SKELETON");
        c2.set("entity.max-health", 80.0);
        c2.save(yaml2.toFile());

        for (int i = 0; i < 10; i++) {
            List<BossConfig> configs = loader.loadAll();
            assertEquals(1, configs.size(), "Run " + i + ": expected exactly 1 config");
            assertEquals("Boss One", configs.get(0).displayName(),
                    "Run " + i + ": expected Boss One to win (alphabetically first file)");
        }
    }

    @Test
    void testValidConfiguration() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Path yaml = bossDir.resolve("test_boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 1);
        config.set("id", "test_boss");
        config.set("enabled", true);
        config.set("display.name", "<red>Test Boss");
        config.set("display.show-name", true);
        config.set("display.description", "A test boss");
        config.set("entity.type", "ZOMBIE");
        config.set("entity.max-health", 100.0);
        config.set("entity.attributes.attack-damage", 10.0);
        config.set("entity.attributes.movement-speed", 0.28);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(1, configs.size());
        BossConfig config2 = configs.get(0);
        assertEquals("test_boss", config2.id().value());
        assertEquals(EntityType.ZOMBIE, config2.entityType());
        assertEquals(100.0, config2.maxHealth());
        assertEquals(2, config2.attributes().size());
    }

    @Test
    void testMissingDirectory() {
        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testEmptyDirectory() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testMultipleValidFiles() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path yaml1 = bossDir.resolve("boss_a.yml");
        YamlConfiguration c1 = new YamlConfiguration();
        c1.set("boss-schema-version", 1);
        c1.set("id", "boss_a");
        c1.set("display.name", "Boss A");
        c1.set("entity.type", "ZOMBIE");
        c1.set("entity.max-health", 100.0);
        c1.save(yaml1.toFile());

        Path yaml2 = bossDir.resolve("boss_b.yml");
        YamlConfiguration c2 = new YamlConfiguration();
        c2.set("boss-schema-version", 1);
        c2.set("id", "boss_b");
        c2.set("display.name", "Boss B");
        c2.set("entity.type", "SKELETON");
        c2.set("entity.max-health", 80.0);
        c2.save(yaml2.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(2, configs.size());
    }

    @Test
    void testInvalidFileAlongsideValidFiles() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path validYaml = bossDir.resolve("valid.yml");
        YamlConfiguration c1 = new YamlConfiguration();
        c1.set("boss-schema-version", 1);
        c1.set("id", "valid_boss");
        c1.set("display.name", "Valid Boss");
        c1.set("entity.type", "ZOMBIE");
        c1.set("entity.max-health", 100.0);
        c1.save(validYaml.toFile());

        Path invalidYaml = bossDir.resolve("invalid.yml");
        Files.writeString(invalidYaml, "this is not valid yaml: [[[");

        List<BossConfig> configs = loader.loadAll();
        assertEquals(1, configs.size());
        assertEquals("valid_boss", configs.get(0).id().value());
    }

    @Test
    void testUnsupportedFileExtensionIgnored() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Files.writeString(bossDir.resolve("readme.txt"), "not a config");
        Files.writeString(bossDir.resolve("data.json"), "{}");

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testUnsupportedSchemaVersion() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Path yaml = bossDir.resolve("boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 2);
        config.set("id", "test_boss");
        config.set("display.name", "Test");
        config.set("entity.type", "ZOMBIE");
        config.set("entity.max-health", 100.0);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testMissingRequiredFields() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path yaml = bossDir.resolve("boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 1);
        config.set("display.name", "Test");
        config.set("entity.type", "ZOMBIE");
        config.set("entity.max-health", 100.0);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testInvalidEntityType() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Path yaml = bossDir.resolve("boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 1);
        config.set("id", "test_boss");
        config.set("display.name", "Test");
        config.set("entity.type", "NOT_A_ENTITY");
        config.set("entity.max-health", 100.0);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testInvalidAttribute() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Path yaml = bossDir.resolve("boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 1);
        config.set("id", "test_boss");
        config.set("display.name", "Test");
        config.set("entity.type", "ZOMBIE");
        config.set("entity.max-health", 100.0);
        config.set("entity.attributes.unknown-attribute", 5.0);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testNegativeHealth() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);
        Path yaml = bossDir.resolve("boss.yml");
        YamlConfiguration config = new YamlConfiguration();
        config.set("boss-schema-version", 1);
        config.set("id", "test_boss");
        config.set("display.name", "Test");
        config.set("entity.type", "ZOMBIE");
        config.set("entity.max-health", -10.0);
        config.save(yaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size());
    }

    @Test
    void testInvalidConfigurationWarningContainsFilenameAndDiagnostic() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path yaml = bossDir.resolve("broken_boss.yml");
        YamlConfiguration c = new YamlConfiguration();
        c.set("boss-schema-version", 1);
        c.set("id", "broken_boss");
        c.set("display.name", "Broken");
        c.set("entity.max-health", 100.0);  // Creates entity section but no entity.type
        c.save(yaml.toFile());

        java.util.logging.Logger testLogger = java.util.logging.Logger.getLogger(
                "test.loader.diagnostic." + System.nanoTime());
        testLogger.setUseParentHandlers(false);
        final java.util.List<java.util.logging.LogRecord> captured = new java.util.ArrayList<>();
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                captured.add(record);
            }
            @Override
            public void flush() {}
            @Override
            public void close() {}
        };
        testLogger.addHandler(handler);

        try {
            BossConfigLoader testLoader = new BossConfigLoader(bossDir,
                    new EventForgeLogger(testLogger));
            List<BossConfig> configs = testLoader.loadAll();
            assertEquals(0, configs.size(), "Invalid config should not load");

            boolean warningLogged = captured.stream()
                .anyMatch(r -> r.getLevel() == java.util.logging.Level.WARNING
                    && r.getMessage().contains("broken_boss.yml")
                    && r.getMessage().contains("Missing 'entity.type'"));
            assertTrue(warningLogged,
                "Warning should contain filename 'broken_boss.yml' and diagnostic 'Missing entity.type'");
        } finally {
            testLogger.removeHandler(handler);
        }
    }

    @Test
    void testMultipleInvalidFilesEachLogged() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path yaml1 = bossDir.resolve("bad1.yml");
        YamlConfiguration c1 = new YamlConfiguration();
        c1.set("boss-schema-version", 1);
        c1.set("id", "bad1");
        c1.set("display.name", "Bad1");
        c1.save(yaml1.toFile());

        Path yaml2 = bossDir.resolve("bad2.yml");
        YamlConfiguration c2 = new YamlConfiguration();
        c2.set("boss-schema-version", 1);
        c2.set("id", "bad2");
        c2.set("display.name", "Bad2");
        c2.save(yaml2.toFile());

        java.util.logging.Logger testLogger = java.util.logging.Logger.getLogger(
                "test.loader.multiple." + System.nanoTime());
        testLogger.setUseParentHandlers(false);
        final java.util.List<java.util.logging.LogRecord> captured = new java.util.ArrayList<>();
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                captured.add(record);
            }
            @Override
            public void flush() {}
            @Override
            public void close() {}
        };
        testLogger.addHandler(handler);

        try {
            BossConfigLoader testLoader = new BossConfigLoader(bossDir,
                    new EventForgeLogger(testLogger));
            List<BossConfig> configs = testLoader.loadAll();
            assertEquals(0, configs.size(), "Both invalid configs should be skipped");

            List<String> messages = captured.stream()
                .map(java.util.logging.LogRecord::getMessage)
                .collect(java.util.stream.Collectors.toList());
            assertTrue(messages.stream().anyMatch(m -> m.contains("bad1.yml")),
                "bad1.yml should produce a warning");
            assertTrue(messages.stream().anyMatch(m -> m.contains("bad2.yml")),
                "bad2.yml should produce a warning");
        } finally {
            testLogger.removeHandler(handler);
        }
    }

    @Test
    void testInvalidConfigsNeverRegistered() throws IOException {
        Path bossDir = tempDir.resolve("Boss");
        Files.createDirectories(bossDir);

        Path invalidYaml = bossDir.resolve("never_register.yml");
        YamlConfiguration c = new YamlConfiguration();
        c.set("boss-schema-version", 1);
        c.set("id", "never_register");
        c.set("display.name", "Never Register");
        c.set("entity.type", "ZOMBIE");
        c.save(invalidYaml.toFile());

        List<BossConfig> configs = loader.loadAll();
        assertEquals(0, configs.size(),
            "Invalid config should never be registered");

        // Verify registry remains empty when no valid configs are loaded
        BossConfigRegistry registry = new BossConfigRegistry();
        assertEquals(0, registry.size(),
            "Registry should start empty");

        // A valid config should still be registerable
        Path validYaml = bossDir.resolve("valid_register.yml");
        YamlConfiguration vc = new YamlConfiguration();
        vc.set("boss-schema-version", 1);
        vc.set("id", "valid_register");
        vc.set("display.name", "Valid Register");
        vc.set("entity.type", "ZOMBIE");
        vc.set("entity.max-health", 100.0);
        vc.save(validYaml.toFile());

        List<BossConfig> validConfigs = loader.loadAll();
        assertEquals(1, validConfigs.size(),
            "Valid config should load alongside invalid ones");

        BossConfig validConfig = validConfigs.get(0);
        assertTrue(registry.register(validConfig),
            "Valid config should be registerable");
        assertEquals(1, registry.size(),
            "Registry should contain the valid config");
    }
}