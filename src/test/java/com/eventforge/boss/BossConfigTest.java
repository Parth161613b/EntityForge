package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigTest {

    @Test
    void testValidBossConfig() {
        BossConfig config = new BossConfig(
                1,
                BossId.of("test_boss"),
                true,
                "Test Boss",
                true,
                "A test boss",
                EntityType.ZOMBIE,
                100.0,
                List.of(
                        new BossAttribute("attack-damage", 10.0),
                        new BossAttribute("movement-speed", 0.28),
                        new BossAttribute("armor", 8.0),
                        new BossAttribute("armor-toughness", 4.0),
                        new BossAttribute("knockback-resistance", 0.5)
                )
        );

        assertEquals(1, config.schemaVersion());
        assertEquals("test_boss", config.id().value());
        assertTrue(config.enabled());
        assertEquals("Test Boss", config.displayName());
        assertTrue(config.showName());
        assertEquals("A test boss", config.description());
        assertEquals(EntityType.ZOMBIE, config.entityType());
        assertEquals(100.0, config.maxHealth());
        assertEquals(5, config.attributes().size());
    }

    @Test
    void testDisabledBossConfig() {
        BossConfig config = new BossConfig(
                1,
                BossId.of("disabled_boss"),
                false,
                "Disabled Boss",
                false,
                "Disabled",
                EntityType.SKELETON,
                50.0,
                List.of()
        );

        assertFalse(config.enabled());
        assertFalse(config.showName());
    }

    @Test
    void testNullIdThrows() {
        assertThrows(NullPointerException.class, () ->
                new BossConfig(1, null, true, "Test", true, "desc",
                        EntityType.ZOMBIE, 100.0, List.of())
        );
    }

    @Test
    void testNullDisplayNameThrows() {
        assertThrows(NullPointerException.class, () ->
                new BossConfig(1, BossId.of("test"), true, null, true, "desc",
                        EntityType.ZOMBIE, 100.0, List.of())
        );
    }

    @Test
    void testNullEntityTypeThrows() {
        assertThrows(NullPointerException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        null, 100.0, List.of())
        );
    }

    @Test
    void testNegativeMaxHealthThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        EntityType.ZOMBIE, -10.0, List.of())
        );
    }

    @Test
    void testZeroMaxHealthThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        EntityType.ZOMBIE, 0.0, List.of())
        );
    }

    @Test
    void testNaNMaxHealthThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        EntityType.ZOMBIE, Double.NaN, List.of())
        );
    }

    @Test
    void testInfiniteMaxHealthThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        EntityType.ZOMBIE, Double.POSITIVE_INFINITY, List.of())
        );
    }

    @Test
    void testNullAttributesThrows() {
        assertThrows(NullPointerException.class, () ->
                new BossConfig(1, BossId.of("test"), true, "Test", true, "desc",
                        EntityType.ZOMBIE, 100.0, null)
        );
    }

    @Test
    void testAttributesAreUnmodifiable() {
        BossConfig config = new BossConfig(
                1, BossId.of("test"), true, "Test", true, "desc",
                EntityType.ZOMBIE, 100.0,
                List.of(new BossAttribute("attack-damage", 10.0))
        );
        assertThrows(UnsupportedOperationException.class, () ->
                config.attributes().add(new BossAttribute("armor", 5.0))
        );
    }

    @Test
    void testBossIdNormalization() {
        BossId id = BossId.of("TEST_Boss");
        assertEquals("test_boss", id.value());
    }

    @Test
    void testBossIdInvalid() {
        assertThrows(IllegalArgumentException.class, () -> BossId.of("invalid id!"));
        assertThrows(IllegalArgumentException.class, () -> BossId.of(""));
        assertThrows(IllegalArgumentException.class, () -> BossId.of("way_too_long_boss_id_exceeds_thirty_two_chars"));
    }

    @Test
    void testBossIdValid() {
        assertDoesNotThrow(() -> BossId.of("valid_id"));
        assertDoesNotThrow(() -> BossId.of("valid-id"));
        assertDoesNotThrow(() -> BossId.of("a"));
        assertDoesNotThrow(() -> BossId.of("abcdefghijklmnopqrstuvwxyz012345"));
    }

    @Test
    void testBossIdEquality() {
        assertEquals(BossId.of("same_id"), BossId.of("same_id"));
        assertNotEquals(BossId.of("id1"), BossId.of("id2"));
    }

    @Test
    void testBossAttributeNullAttributeThrows() {
        assertThrows(NullPointerException.class, () ->
                new BossAttribute(null, 10.0)
        );
    }

    @Test
    void testBossAttributeNaNThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossAttribute("attack-damage", Double.NaN)
        );
    }

    @Test
    void testBossAttributeInfiniteThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new BossAttribute("attack-damage", Double.POSITIVE_INFINITY)
        );
    }

    @Test
    void testBossAttributeValid() {
        BossAttribute attr = new BossAttribute("attack-damage", 10.0);
        assertEquals("attack-damage", attr.attribute());
        assertEquals(10.0, attr.value());
    }
}