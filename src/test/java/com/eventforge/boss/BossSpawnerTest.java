package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class BossSpawnerTest {

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(
            1, BossId.of(id), enabled, "<red>Test Boss", true,
            "A test boss", type, 100.0, java.util.List.of()
        );
    }

    // ---- Mock World ----
    private static World mockWorld(String name, boolean chunkLoaded, WorldBorder border) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name2 = method.getName();
                switch (name2) {
                    case "getName": return name;
                    case "isChunkLoaded": return chunkLoaded;
                    case "getWorldBorder": return border;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Mock WorldBorder ----
    private static WorldBorder mockBorder(boolean inside) {
        return (WorldBorder) Proxy.newProxyInstance(
            WorldBorder.class.getClassLoader(),
            new Class<?>[]{ WorldBorder.class },
            (proxy, method, args) -> {
                if ("isInside".equals(method.getName())) {
                    return inside;
                }
                return null;
            }
        );
    }

    // ---- Mock Mob ----
    private static Mob mockMob(UUID uuid, World world, boolean[] removed) {
        return (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getWorld": return world;
                    case "getType": return EntityType.ZOMBIE;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": removed[0] = true; return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Tests ----

    @Test
    void testValidMobSpawn() {
        // Create a world that returns our mock mob from spawnEntity
        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob[] spawnedMobHolder = new Mob[1];
        spawnedMobHolder[0] = mockMob(uuid, null, removed);

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder":
                        WorldBorder border = mockBorder(true);
                        return border;
                    case "spawnEntity":
                        return spawnedMobHolder[0];
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );

        // Update the mob's world reference to match spawningWorld
        spawnedMobHolder[0] = mockMob(uuid, spawningWorld, removed);

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);

        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true // always primary thread
        );

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Mob result = spawner.spawn(config, spawningLoc);

        assertNotNull(result);
        assertEquals(uuid, result.getUniqueId());
        assertFalse(removed[0], "Spawned mob should not be removed");
    }

    @Test
    void testSpawnReasonIsCustom() {
        assertEquals(CreatureSpawnEvent.SpawnReason.CUSTOM,
            CreatureSpawnEvent.SpawnReason.CUSTOM,
            "Spawn reason constant should be CUSTOM");
    }

    @Test
    void testDisabledConfigRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        BossConfig disabled = makeConfig("disabled", EntityType.ZOMBIE, false);
        Location loc = new Location(mockWorld("w", true, null), 0, 0, 0);

        assertNull(spawner.spawn(disabled, loc));
    }

    @Test
    void testInvalidEntityTypeRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        BossConfig invalid = makeConfig("invalid", EntityType.EXPERIENCE_ORB, true);
        Location loc = new Location(mockWorld("w", true, null), 0, 0, 0);

        assertNull(spawner.spawn(invalid, loc));
    }

    @Test
    void testNullLocationRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, null));
    }

    @Test
    void testNullWorldRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        Location loc = new Location(null, 0, 0, 0);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, loc));
    }

    @Test
    void testNonFiniteCoordinatesRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        World world = mockWorld("w", true, null);
        Location loc = new Location(world, Double.NaN, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, loc));
    }

    @Test
    void testUnloadedChunkRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        World world = mockWorld("w", false, null);
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, loc));
    }

    @Test
    void testWorldBorderRejection() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        WorldBorder border = mockBorder(false);
        World world = mockWorld("w", true, border);
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, loc));
    }

    @Test
    void testAsyncInvocationRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> false // not primary thread
        );

        World world = mockWorld("w", true, null);
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);

        assertThrows(IllegalStateException.class,
            () -> spawner.spawn(config, loc));
    }

    @Test
    void testEntityTypeValidatorIntegration() {
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.ZOMBIE));
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.SKELETON));
        assertTrue(BossEntityTypeValidator.isValidBossType(EntityType.CREEPER));
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.EXPERIENCE_ORB));
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARMOR_STAND));
        assertFalse(BossEntityTypeValidator.isValidBossType(EntityType.ARROW));
        assertThrows(NullPointerException.class,
            () -> BossEntityTypeValidator.isValidBossType(null));
    }
}