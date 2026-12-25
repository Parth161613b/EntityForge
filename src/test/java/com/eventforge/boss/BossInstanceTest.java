package com.eventforge.boss;

import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BossInstanceTest {

    private static BossConfig makeConfig(String id, EntityType type) {
        return new BossConfig(
            1, BossId.of(id), true, "<red>Test Boss", true,
            "A test boss", type, 100.0, java.util.List.of()
        );
    }

    @Test
    void testInstanceProperties() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);

        assertEquals(uuid, instance.entityUuid());
        assertEquals(config.id(), instance.bossId());
        assertEquals(config, instance.config());
        assertNotNull(instance.entity());
        assertEquals(loc.getX(), instance.spawnLocation().getX(), 0.001);
        assertEquals(loc.getY(), instance.spawnLocation().getY(), 0.001);
        assertEquals(loc.getZ(), instance.spawnLocation().getZ(), 0.001);
        assertNotNull(instance.spawnTimestamp());
        assertTrue(instance.isActive());
        assertEquals(BossInstance.State.ACTIVE, instance.state());
    }

    @Test
    void testSpawnLocationIsDefensiveCopy() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);

        Location copy = instance.spawnLocation();
        copy.setX(999);

        assertEquals(100, instance.spawnLocation().getX(), 0.001);
    }

    @Test
    void testStateTransitions() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);

        assertTrue(instance.markDefeated());
        assertEquals(BossInstance.State.DEFEATED, instance.state());
        assertFalse(instance.isActive());
        assertFalse(instance.markDefeated());
    }

    @Test
    void testMarkRemovedFromActive() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);

        assertTrue(instance.markRemoved());
        assertEquals(BossInstance.State.REMOVED, instance.state());
        assertFalse(instance.isActive());
    }

    @Test
    void testMarkShutdownFromAnyState() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);

        instance.markDefeated();
        assertTrue(instance.markShutdown());
        assertEquals(BossInstance.State.SHUTDOWN, instance.state());
        assertFalse(instance.markShutdown());
    }

    @Test
    void testEntityUuidNeverChanges() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);

        BossInstance instance = new BossInstance(uuid, config.id(), config, entity, loc);
        assertEquals(uuid, instance.entityUuid());
    }

    @Test
    void testNullConfigRejected() {
        UUID uuid = UUID.randomUUID();
        Location loc = new Location(null, 100, 64, 100);
        Mob entity = createMockMob(uuid, loc);
        assertThrows(NullPointerException.class,
            () -> new BossInstance(uuid, BossId.of("test"), null, entity, loc));
    }

    @Test
    void testNullEntityRejected() {
        UUID uuid = UUID.randomUUID();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE);
        Location loc = new Location(null, 100, 64, 100);
        assertThrows(NullPointerException.class,
            () -> new BossInstance(uuid, BossId.of("test"), config, null, loc));
    }

    private static Mob createMockMob(UUID uuid, Location location) {
        boolean[] valid = { true };
        return (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return valid[0];
                    case "isDead": return !valid[0];
                    case "getLocation": return location;
                    case "getWorld": return location.getWorld();
                    case "getType": return EntityType.ZOMBIE;
                    case "getHealth": return 20.0;
                    case "getMaxHealth": return 20.0;
                    case "remove": valid[0] = false; return null;
                    default:
                        Class<?> returnType = method.getReturnType();
                        if (returnType == boolean.class || returnType == Boolean.class) return false;
                        if (returnType == int.class || returnType == Integer.class) return 0;
                        if (returnType == double.class || returnType == Double.class) return 0.0;
                        if (returnType == float.class || returnType == Float.class) return 0.0f;
                        if (returnType == long.class || returnType == Long.class) return 0L;
                        if (returnType == void.class) return null;
                        return null;
                }
            }
        );
    }
}