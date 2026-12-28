package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Entity;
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
                if ("isInside".equals(method.getName())) return inside;
                return null;
            }
        );
    }

    // ---- Mock Mob ----
    private static Mob mockMob(UUID uuid, World world, boolean[] removed) {
        final Component[] customName = { null };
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
                    case "customName":
                        if (args != null && args.length > 0) {
                            customName[0] = (Component) args[0];
                            return null;
                        }
                        return customName[0];
                    case "getCustomName": return customName[0];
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
        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob[] spawnedMobHolder = new Mob[1];

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return spawnedMobHolder[0];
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

        spawnedMobHolder[0] = mockMob(uuid, spawningWorld, removed);

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);

        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Mob result = spawner.spawn(config, spawningLoc);

        assertNotNull(result);
        assertEquals(uuid, result.getUniqueId());
        assertFalse(removed[0], "Spawned mob should not be removed");
    }

    @Test
    void testSpawnReasonActuallyCustom() {
        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob[] spawnedMobHolder = new Mob[1];
        final CreatureSpawnEvent.SpawnReason[] capturedReason = new CreatureSpawnEvent.SpawnReason[1];

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity":
                        if (args != null && args.length >= 3) {
                            capturedReason[0] = (CreatureSpawnEvent.SpawnReason) args[2];
                        }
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

        spawnedMobHolder[0] = mockMob(uuid, spawningWorld, removed);

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);

        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Mob result = spawner.spawn(config, spawningLoc);

        assertNotNull(result);
        assertEquals(CreatureSpawnEvent.SpawnReason.CUSTOM, capturedReason[0],
            "Spawn reason should be CUSTOM");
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
    void testNullConfigRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        Location loc = new Location(mockWorld("w", true, null), 0, 0, 0);
        assertNull(spawner.spawn(null, loc));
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
            () -> false
        );

        World world = mockWorld("w", true, null);
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);

        assertThrows(IllegalStateException.class,
            () -> spawner.spawn(config, loc));
    }

    @Test
    void testThreadCheckerExceptionRejected() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> { throw new RuntimeException("Thread check failed"); }
        );

        World world = mockWorld("w", true, null);
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test", EntityType.ZOMBIE, true);

        assertThrows(IllegalStateException.class,
            () -> spawner.spawn(config, loc));
    }

    @Test
    void testReturnedNullEntity() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return null;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
    }

    @Test
    void testNonMobSpawnResultRejectedAndRemoved() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Entity nonMob = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{ Entity.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ARMOR_STAND;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return nonMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertTrue(removed[0], "Non-Mob entity should be removed");
    }

    @Test
    void testWrongEntityTypeRejectedAndRemoved() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob wrongTypeMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.SKELETON; // wrong type
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": removed[0] = true; return null;
                    case "getWorld": return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return wrongTypeMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertTrue(removed[0], "Wrong-type mob should be removed");
    }

    @Test
    void testSpawnedInWrongWorldRejectedAndRemoved() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        World otherWorld = mockWorld("other_world", true, null);
        Mob mob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ZOMBIE;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": removed[0] = true; return null;
                    case "getWorld": return otherWorld;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return mob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertTrue(removed[0], "Mob in wrong world should be removed");
    }

    @Test
    void testDeadMobRejectedAndRemoved() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob deadMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ZOMBIE;
                    case "isValid": return true;
                    case "isDead": return true; // dead
                    case "remove": removed[0] = true; return null;
                    case "getWorld": return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return deadMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertTrue(removed[0], "Dead mob should be removed");
    }

    @Test
    void testMobValidityThrowsDuringSpawn() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob throwingMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ZOMBIE;
                    case "isValid": throw new RuntimeException("Validity check failed");
                    case "isDead": return false;
                    case "remove": removed[0] = true; return null;
                    case "getWorld": return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return throwingMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertTrue(removed[0], "Mob whose validity throws should be cleaned up");
    }

    @Test
    void testMobRemovalThrowsDuringSpawn() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        int[] removalAttempts = { 0 };
        Mob unremovableMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ZOMBIE;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove":
                        removalAttempts[0]++;
                        throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return unremovableMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        // Cleanup failure must not replace the spawn result - spawn still
        // returns null because cleanup threw, and cleanup exceptions are
        // logged not thrown.
        assertNull(spawner.spawn(config, spawningLoc));
        // Removal was attempted exactly once despite throwing
        assertEquals(1, removalAttempts[0], "Removal should be attempted exactly once");
    }

    @Test
    void testShowNameTrueAppliesCustomName() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob[] mobHolder = new Mob[1];

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return mobHolder[0];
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

        mobHolder[0] = mockMob(uuid, spawningWorld, removed);

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = new BossConfig(
            1, BossId.of("test_boss"), true, "<red>Custom Boss", true,
            "A test boss", EntityType.ZOMBIE, 100.0, java.util.List.of()
        );

        Mob result = spawner.spawn(config, spawningLoc);
        assertNotNull(result);
        // Custom name should be set (non-null)
        assertNotNull(result.customName(), "Custom name should be set when showName=true");
    }

    @Test
    void testShowNameFalseClearsCustomName() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        boolean[] removed = { false };
        Mob[] mobHolder = new Mob[1];

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return mobHolder[0];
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

        mobHolder[0] = mockMob(uuid, spawningWorld, removed);

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = new BossConfig(
            1, BossId.of("test_boss"), true, "<red>Custom Boss", false,
            "A test boss", EntityType.ZOMBIE, 100.0, java.util.List.of()
        );

        Mob result = spawner.spawn(config, spawningLoc);
        assertNotNull(result);
        assertNull(result.customName(), "Custom name should be cleared when showName=false");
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

    @Test
    void testNonMobGetTypeThrowsDuringCleanup() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        int[] removalAttempts = { 0 };
        Entity nonMob = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{ Entity.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": throw new RuntimeException("Type lookup failed");
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove":
                        removalAttempts[0]++;
                        return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return nonMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertEquals(1, removalAttempts[0], "Removal should be attempted once despite getType() throwing");
    }

    @Test
    void testNonMobRemoveThrowsDuringCleanup() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        int[] removalAttempts = { 0 };
        Entity unremovableNonMob = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{ Entity.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType": return EntityType.ARMOR_STAND;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove":
                        removalAttempts[0]++;
                        throw new RuntimeException("Remove failed");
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return unremovableNonMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertEquals(1, removalAttempts[0], "Removal should be attempted once despite throwing");
    }

    @Test
    void testCleanupAttemptedWhenDiagnosticMethodThrows() {
        BossSpawner spawner = new BossSpawner(
            new EventForgeLogger(Logger.getGlobal()),
            () -> true
        );

        UUID uuid = UUID.randomUUID();
        int[] removalAttempts = { 0 };
        int[] getTypeAttempts = { 0 };
        Entity failingNonMob = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{ Entity.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "getType":
                        getTypeAttempts[0]++;
                        throw new RuntimeException("Type lookup failed");
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove":
                        removalAttempts[0]++;
                        return null;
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

        World spawningWorld = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getName": return "test_world";
                    case "isChunkLoaded": return true;
                    case "getWorldBorder": return mockBorder(true);
                    case "spawnEntity": return failingNonMob;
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

        Location spawningLoc = new Location(spawningWorld, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        assertNull(spawner.spawn(config, spawningLoc));
        assertEquals(1, removalAttempts[0], "Removal should be attempted once");
        assertEquals(1, getTypeAttempts[0], "getType() should have been called once");
    }
}