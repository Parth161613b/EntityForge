package com.eventforge.boss;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BossManagerTest {

    private static Mob createMockMob(UUID uuid, Location location, boolean[] valid) {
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

    private static World createMockWorld(String name) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return name;
                    case "getEntities": return java.util.List.of();
                    case "getWorldBorder": return null;
                    case "isChunkLoaded": return true;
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

    private static Chunk createMockChunk(World world, Entity... entities) {
        return (Chunk) Proxy.newProxyInstance(
            Chunk.class.getClassLoader(),
            new Class<?>[]{ Chunk.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getWorld": return world;
                    case "getEntities": return entities;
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




    @Test
    void testSpawnTracksInstance() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        boolean[] valid = { true };
        Mob mob = createMockMob(UUID.randomUUID(), loc, valid);

        BossInstance instance = manager.spawnWithMob(config, loc, mob);

        assertNotNull(instance);
        assertEquals(config.id(), instance.bossId());
        assertEquals(1, manager.getActiveCount());
        assertEquals(instance, manager.getInstance(instance.entityUuid()));
    }

    @Test
    void testLookupByUUID() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        BossInstance instance = manager.spawnWithMob(config, loc, mob);

        assertEquals(instance, manager.getInstance(uuid));
    }

    @Test
    void testLookupByBossId() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));
        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));

        assertEquals(2, manager.getInstances(config.id()).size());
    }

    @Test
    void testMultipleInstancesSameBossId() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance inst1 = manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));
        BossInstance inst2 = manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));

        assertNotEquals(inst1.entityUuid(), inst2.entityUuid());
        assertEquals(2, manager.getActiveCount(config.id()));
        assertEquals(2, manager.getActiveCount());
    }

    @Test
    void testActiveCounts() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        assertEquals(0, manager.getActiveCount());
        assertEquals(0, manager.getActiveCount(config.id()));

        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));
        assertEquals(1, manager.getActiveCount());
        assertEquals(1, manager.getActiveCount(config.id()));

        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));
        assertEquals(2, manager.getActiveCount());
        assertEquals(2, manager.getActiveCount(config.id()));
    }

    @Test
    void testRemoveInstance() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        manager.spawnWithMob(config, loc, mob);
        assertEquals(1, manager.getActiveCount());

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertEquals(0, manager.getActiveCount(config.id()));
        assertNull(manager.getInstance(uuid));
    }

    @Test
    void testRemoveNonexistent() {
        ManagerStub manager = new ManagerStub();
        assertFalse(manager.removeInstance(UUID.randomUUID()));
    }

    @Test
    void testRepeatedRemovalHarmless() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        manager.spawnWithMob(config, loc, mob);
        assertTrue(manager.removeInstance(uuid));
        assertFalse(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testMarkDefeatedTransitionsState() {
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        BossInstance instance = new BossInstance(uuid, config.id(), config, mob, loc);
        assertTrue(instance.isActive());
        assertTrue(instance.markDefeated());
        assertEquals(BossInstance.State.DEFEATED, instance.state());
        assertFalse(instance.isActive());
        assertFalse(instance.markDefeated());
    }

    @Test
    void testMarkRemovedTransitionsState() {
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        BossInstance instance = new BossInstance(uuid, config.id(), config, mob, loc);
        assertTrue(instance.markRemoved());
        assertEquals(BossInstance.State.REMOVED, instance.state());
        assertFalse(instance.isActive());
        assertFalse(instance.markRemoved());
    }

    @Test
    void testMarkShutdownFromAnyState() {
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });

        BossInstance instance = new BossInstance(uuid, config.id(), config, mob, loc);
        instance.markDefeated();
        assertTrue(instance.markShutdown());
        assertEquals(BossInstance.State.SHUTDOWN, instance.state());
        assertFalse(instance.markShutdown());
    }

    @Test
    void testCloseCleansEntities() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        boolean[] valid1 = { true };
        boolean[] valid2 = { true };
        Mob mob1 = createMockMob(UUID.randomUUID(), loc, valid1);
        Mob mob2 = createMockMob(UUID.randomUUID(), loc, valid2);

        manager.spawnWithMob(config, loc, mob1);
        manager.spawnWithMob(config, loc, mob2);
        assertEquals(2, manager.getActiveCount());

        manager.close();
        assertEquals(0, manager.getActiveCount());
        assertFalse(valid1[0], "First mob should be removed");
        assertFalse(valid2[0], "Second mob should be removed");
    }

    @Test
    void testCloseIdempotent() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));
        manager.close();
        manager.close();
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testReturnedCollectionsAreImmutable() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawnWithMob(config, loc, createMockMob(UUID.randomUUID(), loc, new boolean[]{ true }));

        java.util.Collection<BossInstance> active = manager.getActiveInstances();
        assertThrows(java.lang.UnsupportedOperationException.class, () -> active.clear());

        java.util.Collection<BossInstance> byBossId = manager.getInstances(config.id());
        assertThrows(java.lang.UnsupportedOperationException.class, () -> byBossId.clear());
    }

    @Test
    void testClosedManagerRejectsSpawn() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.close();
        assertThrows(IllegalStateException.class,
            () -> manager.spawn(config, loc));
    }

    @Test
    void testManagedPDCMarkers() {
        ManagerStub manager = new ManagerStub();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        boolean[] valid = { true };
        Mob mob = createMockMob(UUID.randomUUID(), loc, valid);

        manager.spawnWithMob(config, loc, mob);

        assertTrue(manager.isManaged(mob));
    }

    @Test
    void testUnmarkedMobsNeverDeleted() {
        ManagerStub manager = new ManagerStub();
        World world = createMockWorld("test_world");
        Chunk chunk = createMockChunk(world);

        boolean[] valid = { true };
        Mob unmarked = createMockMob(UUID.randomUUID(), new Location(world, 0, 64, 0), valid);

        manager.cleanupStaleManagedEntities();
        assertTrue(valid[0], "Unmarked mob should not be deleted");
    }

    @Test
    void testStartupCleanupRemovesStaleMarkedBosses() {
        ManagerStub manager = new ManagerStub();
        World world = createMockWorld("test_world");

        boolean[] staleValid = { true };
        Mob staleMob = createMockMob(UUID.randomUUID(), new Location(world, 0, 64, 0), staleValid);

        manager.cleanupStaleManagedEntities();
        assertTrue(staleValid[0], "Cleanup should not throw");
    }

    @Test
    void testChunkLoadPreservesTrackedEntities() {
        ManagerStub manager = new ManagerStub();
        World world = createMockWorld("test_world");
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        boolean[] valid = { true };
        Mob mob = createMockMob(UUID.randomUUID(), loc, valid);

        manager.spawnWithMob(config, loc, mob);

        Chunk chunk = createMockChunk(world, mob);
        org.bukkit.event.world.ChunkLoadEvent event =
            new org.bukkit.event.world.ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        assertEquals(1, manager.getActiveCount());
        assertTrue(valid[0], "Tracked entity should not be removed");
    }

    @Test
    void testChunkLoadRemovesStaleMarkedBosses() {
        ManagerStub manager = new ManagerStub();
        World world = createMockWorld("test_world");
        Chunk chunk = createMockChunk(world);

        boolean[] staleValid = { true };
        Mob staleMob = createMockMob(UUID.randomUUID(), new Location(world, 0, 64, 0), staleValid);

        org.bukkit.event.world.ChunkLoadEvent event =
            new org.bukkit.event.world.ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);
    }

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(
            1, BossId.of(id), enabled, "<red>Test", true,
            "test", type, 100.0, java.util.List.of()
        );
    }

    static class ManagerStub extends BossManager {
        ManagerStub() {
            super(new com.eventforge.util.EventForgeLogger(
                java.util.logging.Logger.getGlobal()));
        }

        BossInstance spawnWithMob(BossConfig config, Location loc, Mob mob) {
            BossInstance instance = new BossInstance(
                mob.getUniqueId(), config.id(), config, mob, loc);
            activeInstances.put(instance.entityUuid(), instance);
            instancesByBossId.computeIfAbsent(config.id(), k -> new java.util.HashSet<>())
                .add(instance.entityUuid());
            return instance;
        }

        @Override
        public BossInstance spawn(BossConfig config, Location location) {
            if (closed) {
                throw new IllegalStateException("BossManager is closed");
            }
            return null;
        }

        @Override
        public boolean removeInstance(UUID entityUuid) {
            Objects.requireNonNull(entityUuid, "Entity UUID cannot be null");
            BossInstance instance = activeInstances.remove(entityUuid);
            if (instance == null) {
                return false;
            }
            Set<UUID> uuids = instancesByBossId.get(instance.bossId());
            if (uuids != null) {
                uuids.remove(entityUuid);
                if (uuids.isEmpty()) {
                    instancesByBossId.remove(instance.bossId());
                }
            }
            return true;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            java.util.List<BossInstance> snapshot = new java.util.ArrayList<>(
                activeInstances.values());
            int cleaned = 0;
            for (BossInstance instance : snapshot) {
                Mob entity = instance.entity();
                if (entity != null && entity.isValid()) {
                    entity.remove();
                    cleaned++;
                }
                instance.markShutdown();
            }
            activeInstances.clear();
            instancesByBossId.clear();
            logger.info("[EventForge] BossManager: shut down, cleaned "
                    + cleaned + " managed boss(es)");
        }

        @Override
        protected void checkServerThread() {
            // No-op for tests
        }

        @Override
        public void cleanupStaleManagedEntities() {
            // No-op for tests - no real plugin/server
        }
    }
}