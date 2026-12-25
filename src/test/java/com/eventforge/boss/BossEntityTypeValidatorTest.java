package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BossEntityTypeValidatorTest {

    @Test
    void testValidZombie() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.ZOMBIE),
            "ZOMBIE should be a valid boss type");
    }

    @Test
    void testValidSkeleton() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.SKELETON),
            "SKELETON should be a valid boss type");
    }

    @Test
    void testValidCreeper() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.CREEPER),
            "CREEPER should be a valid boss type");
    }

    @Test
    void testValidEnderDragon() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.ENDER_DRAGON),
            "ENDER_DRAGON should be a valid boss type");
    }

    @Test
    void testValidWarden() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.WARDEN),
            "WARDEN should be a valid boss type");
    }

    @Test
    void testInvalidExperienceOrb() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.EXPERIENCE_ORB),
            "EXPERIENCE_ORB should not be a valid boss type");
    }

    @Test
    void testInvalidArmorStand() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARMOR_STAND),
            "ARMOR_STAND should not be a valid boss type");
    }

    @Test
    void testInvalidArrow() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARROW),
            "ARROW should not be a valid boss type");
    }

    @Test
    void testInvalidItem() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ITEM),
            "ITEM should not be a valid boss type");
    }

    @Test
    void testInvalidBlockDisplay() {
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.BLOCK_DISPLAY),
            "BLOCK_DISPLAY should not be a valid boss type");
    }

    @Test
    void testNullEntityType() {
        assertThrows(NullPointerException.class,
            () -> BossEntityTypeValidator.isValidBossType(null));
    }
}