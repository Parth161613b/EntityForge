package com.eventforge.boss;

import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BossSpawnerTest {

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(1, BossId.of(id), enabled, "<red>Test", true,
            "test", type, 100.0, java.util.List.of());
    }

    @Test
    void testValidatorValidTypes() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.ZOMBIE));
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.SKELETON));
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.CREEPER));
    }

    @Test
    void testValidatorInvalidTypes() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.EXPERIENCE_ORB));
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARMOR_STAND));
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARROW));
    }

    @Test
    void testValidatorNull() {
        assertThrows(NullPointerException.class,
            () -> BossEntityTypeValidator.isValidBossType(null));
    }

    @Test
    void testDisabledConfigNotSpawnable() {
        BossConfig disabled = makeConfig("disabled", EntityType.ZOMBIE, false);
        assertFalse(disabled.enabled());
    }

    @Test
    void testEnabledConfigSpawnable() {
        BossConfig enabled = makeConfig("enabled", EntityType.ZOMBIE, true);
        assertTrue(enabled.enabled());
    }
}