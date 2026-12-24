package com.eventforge.boss;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BossConfigRegistryTest {

    @Test
    void testSuccessfulRegistration() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = new BossConfig(
                1, BossId.of("test_boss"), true, "Test Boss", true,
                "desc", EntityType.ZOMBIE, 100.0, List.of()
        );

        assertTrue(registry.register(config));
        assertTrue(registry.contains(BossId.of("test_boss")));
        assertEquals(config, registry.get(BossId.of("test_boss")));
        assertEquals(1, registry.size());
        assertEquals(1, registry.enabledCount());
    }

    @Test
    void testDuplicateRegistrationRejected() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config1 = new BossConfig(
                1, BossId.of("dup_boss"), true, "Boss One", true,
                "desc", EntityType.ZOMBIE, 100.0, List.of()
        );
        BossConfig config2 = new BossConfig(
                1, BossId.of("dup_boss"), false, "Boss Two", true,
                "desc", EntityType.SKELETON, 80.0, List.of()
        );

        assertTrue(registry.register(config1));
        assertFalse(registry.register(config2));
        assertEquals(1, registry.size());
        assertEquals("Boss One", registry.get(BossId.of("dup_boss")).displayName());
    }

    @Test
    void testLookupById() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = new BossConfig(
                1, BossId.of("lookup_boss"), true, "Lookup Boss", true,
                "desc", EntityType.CREEPER, 60.0, List.of()
        );
        registry.register(config);

        assertEquals(config, registry.get(BossId.of("lookup_boss")));
        assertNull(registry.get(BossId.of("nonexistent")));
    }

    @Test
    void testDisabledDefinitions() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig enabled = new BossConfig(
                1, BossId.of("enabled"), true, "Enabled", true,
                "desc", EntityType.ZOMBIE, 100.0, List.of()
        );
        BossConfig disabled = new BossConfig(
                1, BossId.of("disabled"), false, "Disabled", true,
                "desc", EntityType.SKELETON, 80.0, List.of()
        );
        registry.register(enabled);
        registry.register(disabled);

        assertEquals(2, registry.size());
        assertEquals(1, registry.enabledCount());
        assertTrue(registry.contains(BossId.of("disabled")));
    }

    @Test
    void testImmutableCollectionExposure() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = new BossConfig(
                1, BossId.of("immutable"), true, "Immutable", true,
                "desc", EntityType.ZOMBIE, 100.0, List.of()
        );
        registry.register(config);

        List<BossConfig> all = registry.getAll();
        assertThrows(UnsupportedOperationException.class, () ->
                all.add(new BossConfig(
                        1, BossId.of("hack"), true, "Hack", true,
                        "desc", EntityType.CREEPER, 50.0, List.of()
                ))
        );

        List<BossConfig> enabled = registry.getEnabled();
        assertThrows(UnsupportedOperationException.class, () ->
                enabled.clear()
        );
    }

    @Test
    void testEmptyRegistry() {
        BossConfigRegistry registry = new BossConfigRegistry();
        assertEquals(0, registry.size());
        assertEquals(0, registry.enabledCount());
        assertNull(registry.get(BossId.of("anything")));
        assertFalse(registry.contains(BossId.of("anything")));
        assertTrue(registry.getAll().isEmpty());
        assertTrue(registry.getEnabled().isEmpty());
    }

    @Test
    void testNullConfigRejected() {
        BossConfigRegistry registry = new BossConfigRegistry();
        assertThrows(NullPointerException.class, () -> registry.register(null));
    }

    @Test
    void testNullIdLookupRejected() {
        BossConfigRegistry registry = new BossConfigRegistry();
        assertThrows(NullPointerException.class, () -> registry.get(null));
        assertThrows(NullPointerException.class, () -> registry.contains(null));
    }
}
