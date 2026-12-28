package com.eventforge.boss;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.event.world.ChunkLoadEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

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

    private static World mockWorld(String name, List<Entity> entities) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return name;
                    case "getEntities": return entities;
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

    private static Chunk mockChunk(World world, Entity... entities) {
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

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(
            1, BossId.of(id), enabled, "<red>Test", true,
            "test", type, 100.0, java.util.List.of()
        );
    }

    static class FakeOwnershipMarker implements BossOwnershipMarker {
        // Track by entity identity (object reference) rather than UUID only,
        // so that one entity's metadata operations do not alter another
        // entity's marker even if they share a UUID.
        private final Set<Entity> marked = Collections.newSetFromMap(
                new IdentityHashMap<Entity, Boolean>());
        private final Set<Entity> cleared = Collections.newSetFromMap(
                new IdentityHashMap<Entity, Boolean>());
        private final Map<UUID, Entity> entityByUuid = new HashMap<>();
        private final Set<UUID> clearedUuids = new HashSet<>();
        private boolean throwOnMark = false;
        private RuntimeException markException = null;
        private boolean throwOnClear = false;
        private RuntimeException clearException = null;
        private boolean partialMark = false;
        private RuntimeException partialMarkException = null;

        @Override
        public void mark(Entity entity, BossId bossId) {
            if (partialMark) {
                marked.add(entity);
                throw partialMarkException;
            }
            if (throwOnMark) {
                throw markException;
            }
            marked.add(entity);
            entityByUuid.put(entity.getUniqueId(), entity);
        }

        @Override
        public boolean isMarked(Entity entity) {
            return marked.contains(entity);
        }

        @Override
        public void clear(Entity entity) {
            cleared.add(entity);
            clearedUuids.add(entity.getUniqueId());
            marked.remove(entity);
            if (throwOnClear) {
                throw clearException;
            }
        }

        void setThrowOnMark(boolean throwOnMark, RuntimeException exception) {
            this.throwOnMark = throwOnMark;
            this.markException = exception;
        }

        void setThrowOnClear(boolean throwOnClear, RuntimeException exception) {
            this.throwOnClear = throwOnClear;
            this.clearException = exception;
        }

        void setPartialMark(boolean partialMark, RuntimeException exception) {
            this.partialMark = partialMark;
            this.partialMarkException = exception;
        }

        boolean isMarkedEntity(Entity entity) {
            return marked.contains(entity);
        }

        boolean isClearedEntity(Entity entity) {
            return cleared.contains(entity);
        }

        boolean isClearedUuid(UUID uuid) {
            return clearedUuids.contains(uuid);
        }
    }

    static class FakeSpawnOperation implements BossSpawnOperation {
        private Mob mobToSpawn;
        private boolean hasMobToSpawn = false;
        private boolean throwException;
        private RuntimeException exceptionToThrow;

        void setMobToSpawn(Mob mob) {
            this.mobToSpawn = mob;
            this.hasMobToSpawn = true;
        }
        void setThrowException(boolean throwException, RuntimeException exception) {
            this.throwException = throwException;
            this.exceptionToThrow = exception;
        }

        @Override
        public Mob spawn(BossConfig config, Location location) {
            if (throwException) throw exceptionToThrow;
            if (hasMobToSpawn) {
                Mob result = mobToSpawn;
                mobToSpawn = null;
                hasMobToSpawn = false;
                return result;
            }
            UUID uuid = UUID.randomUUID();
            boolean[] valid = { true };
            return createMockMob(uuid, location, valid);
        }
    }

    static class FakeServerThreadChecker implements ServerThreadChecker {
        private boolean primaryThread = true;
        void setPrimaryThread(boolean primaryThread) { this.primaryThread = primaryThread; }
        void setThrow(boolean throwException) { this.throwException = throwException; }
        private boolean throwException = false;
        @Override
        public boolean isPrimaryThread() {
            if (throwException) throw new IllegalStateException("Thread check failed");
            return primaryThread;
        }
    }

    static class FakeWorldProvider implements WorldProvider {
        private final List<World> worlds = new ArrayList<>();
        void addWorld(World world) { worlds.add(world); }
        @Override
        public List<World> getWorlds() { return new ArrayList<>(worlds); }
    }

    @Test
    void testSpawnTracksInstance() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);

        assertNotNull(instance);
        assertEquals(config.id(), instance.bossId());
        assertEquals(1, manager.getActiveCount());
        assertEquals(instance, manager.getInstance(instance.entityUuid()));
        assertTrue(marker.isMarked(instance.entity()));
    }

    @Test
    void testLookupByUUID() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        assertEquals(instance, manager.getInstance(instance.entityUuid()));
    }

    @Test
    void testLookupByBossId() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawn(config, loc);
        manager.spawn(config, loc);

        assertEquals(2, manager.getInstances(config.id()).size());
    }

    @Test
    void testMultipleInstancesSameBossId() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance inst1 = manager.spawn(config, loc);
        BossInstance inst2 = manager.spawn(config, loc);

        assertNotEquals(inst1.entityUuid(), inst2.entityUuid());
        assertEquals(2, manager.getActiveCount(config.id()));
        assertEquals(2, manager.getActiveCount());
    }

    @Test
    void testActiveCounts() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        assertEquals(0, manager.getActiveCount());
        assertEquals(0, manager.getActiveCount(config.id()));

        manager.spawn(config, loc);
        assertEquals(1, manager.getActiveCount());
        assertEquals(1, manager.getActiveCount(config.id()));

        manager.spawn(config, loc);
        assertEquals(2, manager.getActiveCount());
        assertEquals(2, manager.getActiveCount(config.id()));
    }

    @Test
    void testRemoveInstanceRemovesEntityAndTransitionsToRemoved() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();
        Mob mob = instance.entity();
        assertTrue(marker.isMarked(mob));

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertEquals(0, manager.getActiveCount(config.id()));
        assertNull(manager.getInstance(uuid));
    }

    @Test
    void testRemoveNonexistent() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        assertFalse(manager.removeInstance(UUID.randomUUID()));
    }

    @Test
    void testRepeatedRemovalHarmless() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        assertTrue(manager.removeInstance(uuid));
        assertFalse(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testCloseCleansEntities() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawn(config, loc);
        manager.spawn(config, loc);

        assertEquals(2, manager.getActiveCount());

        manager.close();
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testCloseIdempotent() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawn(config, loc);
        manager.close();
        manager.close();
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testReturnedCollectionsAreImmutable() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawn(config, loc);

        Collection<BossInstance> active = manager.getActiveInstances();
        assertThrows(UnsupportedOperationException.class, () -> active.clear());

        Collection<BossInstance> byBossId = manager.getInstances(config.id());
        assertThrows(UnsupportedOperationException.class, () -> byBossId.clear());
    }

    @Test
    void testClosedManagerRejectsSpawn() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.close();
        assertThrows(IllegalStateException.class,
            () -> manager.spawn(config, loc));
    }

    @Test
    void testAsyncInvocationRejected() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        threadChecker.setPrimaryThread(false);
        assertThrows(IllegalStateException.class,
            () -> manager.spawn(config, loc));
    }

    @Test
    void testAsyncInvocationRejectedForIsManaged() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        Mob mob = createMockMob(uuidFrom(config.id().value()), loc, new boolean[]{ true });
        BossInstance instance = manager.spawn(config, loc);

        threadChecker.setPrimaryThread(false);
        Entity entity = instance.entity();
        assertThrows(IllegalStateException.class,
            () -> manager.isManaged(entity));
    }

    private UUID uuidFrom(String s) {
        return UUID.nameUUIDFromBytes(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void testSpawnRollbackOnSpawnOpNull() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        spawnOp.setMobToSpawn(null);
        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackOnSpawnOpException() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        spawnOp.setThrowException(true, new RuntimeException("Spawn failed"));

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackOnMarkerThrow() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        RuntimeException markEx = new RuntimeException("Marker failed");
        marker.setThrowOnMark(true, markEx);

        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });
        spawnOp.setMobToSpawn(mob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
        assertFalse(mob.isValid(), "Entity should have been removed despite marker failure");
    }

    @Test
    void testSpawnRollbackDuplicateUuid() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance first = manager.spawn(config, loc);
        UUID firstUuid = first.entityUuid();
        int countBefore = manager.getActiveCount();

        Mob duplicateMob = createMockMob(firstUuid, loc, new boolean[]{ true });
        spawnOp.setMobToSpawn(duplicateMob);

        assertNull(manager.spawn(config, loc));

        assertEquals(countBefore, manager.getActiveCount());
        assertNotNull(manager.getInstance(firstUuid));
        assertFalse(duplicateMob.isValid(), "Duplicate entity should have been removed");
    }

    @Test
    void testSpawnRollbackDuplicateSameMobReferenceNotRemoved() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance first = manager.spawn(config, loc);
        UUID firstUuid = first.entityUuid();
        Mob firstMob = first.entity();
        assertTrue(marker.isMarked(firstMob), "Original instance should be marked");

        // Pass the SAME Mob reference back — same object, same UUID
        spawnOp.setMobToSpawn(firstMob);

        assertNull(manager.spawn(config, loc));

        // Original instance preserved, no overwrite
        assertEquals(1, manager.getActiveCount());
        assertSame(first, manager.getInstance(firstUuid));
        // Same Mob reference should NOT be removed on rollback
        assertTrue(firstMob.isValid(), "Same Mob reference should not be removed");
        // Original marker intact
        assertTrue(marker.isMarked(firstMob), "Original entity marker should remain intact");
    }

    /* ----------------------------------------------------------------
     * Strengthened failure-injection tests with removal-attempt counters
     * ---------------------------------------------------------------- */

    @Test
    void testSpawnRollbackValidityThrowsWithRemovalAttempt() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        int[] removalAttempts = { 0 };
        Mob throwingValidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return UUID.randomUUID();
                    case "isValid": throw new RuntimeException("Validity check failed");
                    case "isDead": return false;
                    case "remove":
                        removalAttempts[0]++;
                        return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        spawnOp.setMobToSpawn(throwingValidMob);

        // Force rollback by making the ownership marker throw on mark,
        // so that the validity-check-during-rollback path is exercised.
        RuntimeException markEx = new RuntimeException("Mark failed");
        marker.setThrowOnMark(true, markEx);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
        // Removal was attempted even though isValid() threw during rollback
        assertEquals(1, removalAttempts[0], "Removal should be attempted once despite isValid() throwing");
    }

    @Test
    void testSpawnRollbackNoOrphanedIndex() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        manager.spawn(config, loc);
        int countBefore = manager.getActiveCount();
        int countByBossBefore = manager.getInstances(config.id()).size();

        spawnOp.setThrowException(true, new RuntimeException("Boom"));
        assertNull(manager.spawn(config, loc));

        assertEquals(countBefore, manager.getActiveCount());
        assertEquals(countByBossBefore, manager.getInstances(config.id()).size());
    }

    @Test
    void testChunkLoadPreservesTrackedEntities() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);

        BossInstance instance = manager.spawn(config, loc);
        UUID trackedUuid = instance.entityUuid();

        // Simulate a chunk reload where the tracked entity is reloaded as a
        // new Mob proxy with the same UUID (rebinding scenario).
        boolean[] rebindingValid = { true };
        Mob reloadedMob = createMockMob(trackedUuid, loc, rebindingValid);
        marker.mark(reloadedMob, config.id());

        Chunk chunk = mockChunk(world, reloadedMob);
        ChunkLoadEvent event = new ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        // Tracked instance remains registered
        assertEquals(1, manager.getActiveCount());
        // Reference is rebound to the reloaded entity
        assertSame(reloadedMob, instance.entity());
        // Ownership remains recognized
        assertTrue(marker.isMarked(reloadedMob), "Tracked entity should remain marked");
    }

    @Test
    void testChunkLoadRemovesStaleMarkedBosses() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        UUID staleUuid = UUID.randomUUID();
        boolean[] staleValid = { true };
        Mob staleMob = createMockMob(staleUuid, new Location(world, 0, 64, 0), staleValid);
        marker.mark(staleMob, BossId.of("stale_boss"));

        Chunk chunk = mockChunk(world, staleMob);
        ChunkLoadEvent event = new ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        assertFalse(staleValid[0], "Stale marked boss should be removed");
    }

    @Test
    void testChunkLoadIgnoresUnmarkedMobs() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        boolean[] valid = { true };
        Mob unmarked = createMockMob(UUID.randomUUID(),
            new Location(world, 0, 64, 0), valid);

        Chunk chunk = mockChunk(world, unmarked);
        ChunkLoadEvent event = new ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        assertTrue(valid[0], "Unmarked mob should not be removed");
    }

    @Test
    void testChunkLoadIgnoresNonMobEntities() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());

        // Use an observable removal flag so the test proves the non-Mob
        // entity is ignored rather than removed.
        boolean[] removed = { false };
        Entity nonMob = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{ Entity.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getUniqueId": return UUID.randomUUID();
                    case "getWorld": return world;
                    case "remove": removed[0] = true; return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class) return false;
                        if (rt == int.class) return 0;
                        if (rt == double.class) return 0.0;
                        if (rt == float.class) return 0.0f;
                        if (rt == long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );

        Chunk chunk = mockChunk(world, nonMob);
        ChunkLoadEvent event = new ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        assertFalse(removed[0], "Non-Mob entity should not be removed");
    }

    @Test
    void testChunkLoadRepeatedIsIdempotent() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);

        BossInstance instance = manager.spawn(config, loc);
        Mob mob = instance.entity();

        Chunk chunk = mockChunk(world, mob);
        ChunkLoadEvent event1 = new ChunkLoadEvent(chunk, true);
        ChunkLoadEvent event2 = new ChunkLoadEvent(chunk, true);

        manager.onChunkLoad(event1);
        manager.onChunkLoad(event2);

        assertEquals(1, manager.getActiveCount());
        assertNotNull(manager.getInstance(instance.entityUuid()));
    }

    @Test
    void testChunkLoadMultipleEntities() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        Location loc = new Location(world, 100, 64, 100);
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);

        BossInstance tracked = manager.spawn(config, loc);
        Mob trackedMob = tracked.entity();

        UUID staleUuid = UUID.randomUUID();
        boolean[] staleValid = { true };
        Mob staleMob = createMockMob(staleUuid, new Location(world, 0, 64, 0), staleValid);
        marker.mark(staleMob, BossId.of("stale_boss"));

        boolean[] unmarkedValid = { true };
        Mob unmarkedMob = createMockMob(UUID.randomUUID(),
            new Location(world, 0, 64, 10), unmarkedValid);

        Chunk chunk = mockChunk(world, trackedMob, staleMob, unmarkedMob);
        ChunkLoadEvent event = new ChunkLoadEvent(chunk, true);
        manager.onChunkLoad(event);

        assertEquals(1, manager.getActiveCount());
        assertNotNull(manager.getInstance(tracked.entityUuid()));
        assertFalse(staleValid[0], "Stale marked boss should be removed");
        assertTrue(unmarkedValid[0], "Unmarked mob should not be removed");
    }

    @Test
    void testStartupCleanupRemovesStaleMarkedBosses() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        World world = mockWorld("test_world", new ArrayList<>());
        worldProvider.addWorld(world);

        boolean[] staleValid = { true };
        Mob staleMob = createMockMob(UUID.randomUUID(),
            new Location(world, 0, 64, 0), staleValid);
        marker.mark(staleMob, BossId.of("stale_boss"));

        World worldWithStale = (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return "test_world";
                    case "getEntities": return java.util.List.of(staleMob);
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
        worldProvider.addWorld(worldWithStale);

        manager.cleanupStaleManagedEntities();
        assertFalse(staleValid[0], "Stale marked boss should be removed on startup cleanup");
    }

    @Test
    void testStartupCleanupPreservesTrackedBosses() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);
        BossInstance instance = manager.spawn(config, loc);
        Mob mob = instance.entity();

        World world = mockWorld("test_world", java.util.List.of(mob));
        worldProvider.addWorld(world);

        manager.cleanupStaleManagedEntities();
        assertEquals(1, manager.getActiveCount());
        assertNotNull(manager.getInstance(instance.entityUuid()));
    }
    /* ----------------------------------------------------------------
     * Failure-injection rollback tests
     * ---------------------------------------------------------------- */

    @Test
    void testSpawnRollbackUuidLookupThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        Mob throwingUuidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": throw new RuntimeException("UUID lookup failed");
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        spawnOp.setMobToSpawn(throwingUuidMob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackValidityThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        RuntimeException markEx = new RuntimeException("Mark failed");
        marker.setThrowOnMark(true, markEx);

        Mob throwingValidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return UUID.randomUUID();
                    case "isValid": throw new RuntimeException("Validity check failed");
                    case "isDead": return false;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        spawnOp.setMobToSpawn(throwingValidMob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackRemoveThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        RuntimeException markEx2 = new RuntimeException("Mark failed");
        marker.setThrowOnMark(true, markEx2);

        Mob throwingRemoveMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return UUID.randomUUID();
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        spawnOp.setMobToSpawn(throwingRemoveMob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackPartialMarkAndThrow() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        RuntimeException partialEx = new RuntimeException("Partial mark failed");
        marker.setPartialMark(true, partialEx);

        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });
        spawnOp.setMobToSpawn(mob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
        assertTrue(marker.isClearedUuid(uuid),
            "Rollback should clear partially applied marker");
        assertFalse(mob.isValid(), "Entity should have been removed despite partial mark failure");
    }

    @Test
    void testSpawnRollbackMarkerClearThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        RuntimeException partialEx = new RuntimeException("Partial mark failed");
        marker.setPartialMark(true, partialEx);

        UUID uuid = UUID.randomUUID();
        Mob mob = createMockMob(uuid, loc, new boolean[]{ true });
        spawnOp.setMobToSpawn(mob);

        assertNull(manager.spawn(config, loc));
        assertEquals(0, manager.getActiveCount());
    }

    @Test
    void testSpawnRollbackDuplicateUuidPreservesOriginal() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance first = manager.spawn(config, loc);
        UUID firstUuid = first.entityUuid();
        Mob firstMob = first.entity();
        assertTrue(marker.isMarked(firstMob), "Original instance should be marked");

        Mob duplicateMob = createMockMob(firstUuid, loc, new boolean[]{ true });
        spawnOp.setMobToSpawn(duplicateMob);

        assertNull(manager.spawn(config, loc));

        assertEquals(1, manager.getActiveCount());
        assertSame(first, manager.getInstance(firstUuid));
        assertFalse(duplicateMob.isValid(), "Duplicate entity should have been removed");
    }

    /* ----------------------------------------------------------------
     * Lifecycle failure-injection tests
     * ---------------------------------------------------------------- */

    @Test
    void testRemoveInstanceValidityThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob throwingValidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": throw new RuntimeException("Validity failed");
                    case "isDead": return false;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(throwingValidMob);

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
    }

    @Test
    void testRemoveInstanceRemoveThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob throwingRemoveMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(throwingRemoveMob);

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
    }

    @Test
    void testRemoveAllOneEntityValidityThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance goodInstance = manager.spawn(config, loc);
        UUID goodUuid = goodInstance.entityUuid();

        BossInstance badInstance = manager.spawn(config, loc);
        UUID badUuid = badInstance.entityUuid();

        Mob throwingValidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return badUuid;
                    case "isValid": throw new RuntimeException("Validity failed");
                    case "isDead": return false;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        badInstance.setEntity(throwingValidMob);

        manager.removeAll();

        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(goodUuid));
        assertNull(manager.getInstance(badUuid));
    }

    @Test
    void testRemoveAllOneEntityRemoveThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance goodInstance = manager.spawn(config, loc);
        UUID goodUuid = goodInstance.entityUuid();

        BossInstance badInstance = manager.spawn(config, loc);
        UUID badUuid = badInstance.entityUuid();

        Mob throwingRemoveMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return badUuid;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        badInstance.setEntity(throwingRemoveMob);

        manager.removeAll();

        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(goodUuid));
        assertNull(manager.getInstance(badUuid));
    }

    @Test
    void testCloseOneEntityRemoveThrows() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance goodInstance = manager.spawn(config, loc);
        UUID goodUuid = goodInstance.entityUuid();

        BossInstance badInstance = manager.spawn(config, loc);
        UUID badUuid = badInstance.entityUuid();

        Mob throwingRemoveMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return badUuid;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        badInstance.setEntity(throwingRemoveMob);

        manager.close();

        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(goodUuid));
        assertNull(manager.getInstance(badUuid));
    }

    @Test
    void testCloseIdempotentAfterPartialFailure() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob throwingRemoveMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return true;
                    case "isDead": return false;
                    case "remove": throw new RuntimeException("Remove failed");
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(throwingRemoveMob);

        manager.close();
        manager.close();

        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
    }

    @Test
    void testRemoveInstanceOwnershipClearedOnSuccess() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();
        Mob mob = instance.entity();
        assertTrue(marker.isMarked(mob));

        assertTrue(manager.removeInstance(uuid));
        assertFalse(marker.isMarked(mob), "Ownership should be cleared after successful removal");
    }

    /* ----------------------------------------------------------------
     * Invalid-entity ownership-clearing tests
     * ---------------------------------------------------------------- */

    @Test
    void testRemoveInstanceInvalidEntityClearsOwnership() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob invalidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return false;
                    case "isDead": return true;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(invalidMob);

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertFalse(marker.isMarked(invalidMob),
            "Ownership should be cleared for confirmed-invalid entity");
    }

    @Test
    void testRemoveAllInvalidEntityClearsOwnership() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob invalidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return false;
                    case "isDead": return true;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(invalidMob);

        manager.removeAll();
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertFalse(marker.isMarked(invalidMob),
            "Ownership should be cleared for confirmed-invalid entity");
    }

    @Test
    void testCloseInvalidEntityClearsOwnership() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();

        Mob invalidMob = (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return false;
                    case "isDead": return true;
                    case "remove": return null;
                    case "getWorld": return null;
                    case "getType": return EntityType.ZOMBIE;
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
        instance.setEntity(invalidMob);

        manager.close();
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertFalse(marker.isMarked(invalidMob),
            "Ownership should be cleared for confirmed-invalid entity");
    }

    /* ----------------------------------------------------------------
     * Marker clear failure tests (logged, not thrown)
     * ---------------------------------------------------------------- */

    @Test
    void testRemoveInstanceMarkerClearFailureLoggedNotThrown() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();
        Mob mob = instance.entity();

        marker.setThrowOnClear(true, new RuntimeException("Clear failed"));

        assertTrue(manager.removeInstance(uuid));
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertTrue(marker.isClearedEntity(mob),
            "Clear should have been attempted on the entity even though it threw");
    }

    @Test
    void testRemoveAllMarkerClearFailureLoggedNotThrown() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();
        Mob mob = instance.entity();

        marker.setThrowOnClear(true, new RuntimeException("Clear failed"));

        assertDoesNotThrow(() -> manager.removeAll());
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertTrue(marker.isClearedEntity(mob),
            "Clear should have been attempted on the entity even though it threw");
    }

    @Test
    void testCloseMarkerClearFailureLoggedNotThrown() {
        FakeOwnershipMarker marker = new FakeOwnershipMarker();
        FakeSpawnOperation spawnOp = new FakeSpawnOperation();
        FakeServerThreadChecker threadChecker = new FakeServerThreadChecker();
        FakeWorldProvider worldProvider = new FakeWorldProvider();

        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, threadChecker, worldProvider);

        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        Location loc = new Location(null, 100, 64, 100);

        BossInstance instance = manager.spawn(config, loc);
        UUID uuid = instance.entityUuid();
        Mob mob = instance.entity();

        marker.setThrowOnClear(true, new RuntimeException("Clear failed"));

        assertDoesNotThrow(() -> manager.close());
        assertEquals(0, manager.getActiveCount());
        assertNull(manager.getInstance(uuid));
        assertTrue(marker.isClearedEntity(mob),
            "Clear should have been attempted on the entity even though it threw");
    }
}