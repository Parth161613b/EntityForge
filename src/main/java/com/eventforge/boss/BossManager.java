package com.eventforge.boss;

import com.eventforge.util.EventForgeLogger;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.NamespacedKey;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * Abstraction for spawning a boss entity.
 * <p>
 * Production delegates to {@link BossSpawner#spawn(BossConfig, Location)}.
 * Tests supply a controlled spawn result without touching Bukkit APIs.
 */
@FunctionalInterface
interface BossSpawnOperation {
    Mob spawn(BossConfig config, Location location);
}

/**
 * Abstraction for marking entities as EventForge-managed bosses.
 * <p>
 * Production uses PersistentDataContainer with EventForge NamespacedKeys.
 * Tests supply an injectable fake implementation.
 */
interface BossOwnershipMarker {
    void mark(Entity entity, BossId bossId);
    boolean isMarked(Entity entity);
    void clear(Entity entity);
}

/**
 * Abstraction for checking whether the current thread is the server thread.
 */
@FunctionalInterface
interface ServerThreadChecker {
    boolean isPrimaryThread();
}

/**
 * Abstraction for providing loaded worlds.
 */
@FunctionalInterface
interface WorldProvider {
    List<World> getWorlds();
}

/**
 * Central runtime manager for boss instances.
 * <p>
 * Spawns boss instances, tracks them in memory, handles entity death and
 * removal events, and cleans up managed entities on shutdown.
 * <p>
 * All public methods that read or mutate manager state enforce the
 * server-thread requirement. This is main-thread ownership — concurrent
 * collections are deliberately not used to hide unsafe access.
 * <p>
 * Returned {@link BossInstance} entity references are Bukkit objects and
 * must only be accessed on the server thread.
 */
public class BossManager implements Listener {

    public static final String MANAGED_BOSS_KEY = "eventforge_managed_boss";
    public static final String BOSS_ID_KEY = "eventforge_boss_id";

    private final JavaPlugin plugin;
    protected final EventForgeLogger logger;
    private final BossSpawnOperation spawnOperation;
    private final BossOwnershipMarker ownershipMarker;
    private final ServerThreadChecker serverThreadChecker;
    private final WorldProvider worldProvider;
    private final NamespacedKey managedKey;
    private final NamespacedKey bossIdKey;

    protected final Map<UUID, BossInstance> activeInstances = new HashMap<>();
    protected final Map<BossId, Set<UUID>> instancesByBossId = new HashMap<>();
    protected volatile boolean closed = false;

    /**
     * Production constructor. Wires real BossSpawner, PersistentDataContainer
     * ownership marking, Bukkit server-thread check, and Bukkit world provider.
     */
    public BossManager(JavaPlugin plugin, EventForgeLogger logger, BossSpawner spawner) {
        this.plugin = Objects.requireNonNull(plugin, "Plugin cannot be null");
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.spawnOperation = Objects.requireNonNull(spawner, "Spawner cannot be null")
                ::spawn;
        this.ownershipMarker = new PdcOwnershipMarker(plugin);
        this.serverThreadChecker = plugin.getServer()::isPrimaryThread;
        this.worldProvider = plugin.getServer()::getWorlds;
        this.managedKey = new NamespacedKey(plugin, MANAGED_BOSS_KEY);
        this.bossIdKey = new NamespacedKey(plugin, BOSS_ID_KEY);
    }

    /**
     * Test constructor. Accepts injectable abstractions so tests exercise
     * the real BossManager implementation without overriding its behavior.
     */
    BossManager(EventForgeLogger logger,
                BossSpawnOperation spawnOperation,
                BossOwnershipMarker ownershipMarker,
                ServerThreadChecker serverThreadChecker,
                WorldProvider worldProvider) {
        this.plugin = null;
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.spawnOperation = Objects.requireNonNull(spawnOperation, "Spawn operation cannot be null");
        this.ownershipMarker = Objects.requireNonNull(ownershipMarker, "Ownership marker cannot be null");
        this.serverThreadChecker = Objects.requireNonNull(serverThreadChecker, "Server thread checker cannot be null");
        this.worldProvider = Objects.requireNonNull(worldProvider, "World provider cannot be null");
        this.managedKey = null;
        this.bossIdKey = null;
    }

    public BossInstance spawn(BossConfig config, Location location) {
        checkServerThread();
        checkNotClosed();
        Objects.requireNonNull(config, "Config cannot be null");
        Objects.requireNonNull(location, "Location cannot be null");

        Mob mob = null;
        BossInstance instance = null;
        UUID uuid = null;  // Preserved UUID — assigned once after initial lookup
        boolean ownershipApplied = false;
        boolean uuidRegistered = false;
        boolean bossIdIndexed = false;
        boolean mobShouldBeRemovedOnRollback = true;

        try {
            mob = spawnOperation.spawn(config, location);
            if (mob == null) {
                return null;
            }

            // Store UUID immediately after successful lookup — never look it up again
            uuid = mob.getUniqueId();

            // Duplicate UUID protection BEFORE ownership marking:
            // detect an already tracked UUID before applying metadata to the new entity.
            if (activeInstances.containsKey(uuid)) {
                BossInstance existing = activeInstances.get(uuid);
                if (existing != null && existing.entity() == mob) {
                    // Same Mob reference already tracked — do not remove it on rollback
                    mobShouldBeRemovedOnRollback = false;
                }
                throw new IllegalStateException(
                        "Duplicate entity UUID " + uuid + " already registered");
            }

            instance = new BossInstance(
                    uuid, config.id(), config, mob, location);

            // Mark ownership first; set flag before call so a partial mark
            // is still cleared during rollback.
            ownershipApplied = true;
            ownershipMarker.mark(mob, config.id());

            activeInstances.put(uuid, instance);
            uuidRegistered = true;

            instancesByBossId.computeIfAbsent(config.id(), k -> new HashSet<>())
                    .add(uuid);
            bossIdIndexed = true;

            logger.info("[EventForge] BossManager: tracked instance '" + config.id()
                    + "' (UUID: " + uuid + ")");
            return instance;
        } catch (Exception ex) {
            // Rollback everything that was completed.
            // Each rollback action runs independently so that one failure
            // does not prevent the others. The original exception is logged
            // and preserved.
            logger.log(Level.SEVERE, "[EventForge] BossManager: spawn failed for '"
                    + config.id() + "', rolling back", ex);

            // Rollback BossId index (identity-safe: only remove this UUID)
            if (bossIdIndexed && uuid != null) {
                try {
                    Set<UUID> uuids = instancesByBossId.get(config.id());
                    if (uuids != null) {
                        uuids.remove(uuid);
                        if (uuids.isEmpty()) {
                            instancesByBossId.remove(config.id());
                        }
                    }
                } catch (Exception rollbackEx) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: rollback failed removing BossId index for '"
                                    + config.id() + "'", rollbackEx);
                }
            }

            // Rollback UUID registration (identity-safe: never remove another
            // instance's registration)
            if (uuidRegistered && instance != null && uuid != null) {
                try {
                    activeInstances.remove(uuid, instance);
                } catch (Exception rollbackEx) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: rollback failed removing UUID "
                                    + uuid + " from active instances", rollbackEx);
                }
            }

            // Rollback ownership marker (safe/idempotent even if mark() only
            // partially applied)
            if (ownershipApplied && mob != null) {
                try {
                    ownershipMarker.clear(mob);
                } catch (Exception rollbackEx) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: rollback failed clearing ownership for UUID "
                                    + uuid, rollbackEx);
                }
            }

            // Best-effort removal: attempt removal even if validity inspection throws.
            // If validity throws, treat as "likely valid" and attempt removal anyway.
            if (mobShouldBeRemovedOnRollback && mob != null) {
                boolean valid = false;
                try {
                    valid = mob.isValid();
                } catch (Exception validEx) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: validity check failed during rollback for UUID "
                                    + uuid, validEx);
                    valid = true;  // Best effort: try removal anyway
                }
                if (valid) {
                    try {
                        mob.remove();
                    } catch (Exception rollbackEx) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: rollback failed removing entity "
                                        + uuid, rollbackEx);
                    }
                }
            }

            return null;
        }
    }

    public BossInstance getInstance(UUID entityUuid) {
        checkServerThread();
        Objects.requireNonNull(entityUuid, "Entity UUID cannot be null");
        return activeInstances.get(entityUuid);
    }

    public Collection<BossInstance> getInstances(BossId bossId) {
        checkServerThread();
        Objects.requireNonNull(bossId, "Boss ID cannot be null");
        Set<UUID> uuids = instancesByBossId.get(bossId);
        if (uuids == null || uuids.isEmpty()) {
            return Collections.emptyList();
        }
        Set<UUID> copy = new HashSet<>(uuids);
        java.util.List<BossInstance> result = new java.util.ArrayList<>(copy.size());
        for (UUID uuid : copy) {
            BossInstance inst = activeInstances.get(uuid);
            if (inst != null) {
                result.add(inst);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public Collection<BossInstance> getActiveInstances() {
        checkServerThread();
        return Collections.unmodifiableCollection(
                new java.util.ArrayList<>(activeInstances.values()));
    }

    public int getActiveCount() {
        checkServerThread();
        return activeInstances.size();
    }

    public int getActiveCount(BossId bossId) {
        checkServerThread();
        Objects.requireNonNull(bossId, "Boss ID cannot be null");
        Set<UUID> uuids = instancesByBossId.get(bossId);
        if (uuids == null) {
            return 0;
        }
        int count = 0;
        for (UUID uuid : uuids) {
            if (activeInstances.containsKey(uuid)) {
                count++;
            }
        }
        return count;
    }

    public boolean removeInstance(UUID entityUuid) {
        checkServerThread();
        Objects.requireNonNull(entityUuid, "Entity UUID cannot be null");

        BossInstance instance = activeInstances.get(entityUuid);
        if (instance == null) {
            return false;
        }

        Mob entity = instance.entity();
        if (instance.markRemoved()) {
            // Identity-safe removal from primary UUID index
            activeInstances.remove(entityUuid, instance);

            // Remove from BossId secondary index
            Set<UUID> uuids = instancesByBossId.get(instance.bossId());
            if (uuids != null) {
                uuids.remove(entityUuid);
                if (uuids.isEmpty()) {
                    instancesByBossId.remove(instance.bossId());
                }
            }

            // Remove the actual entity if still valid, independently protected
            boolean removalSucceeded = false;
            boolean entityConfirmedInvalid = false;
            if (entity != null) {
                boolean valid = false;
                try {
                    valid = entity.isValid();
                } catch (Exception ex) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: validity check failed during removeInstance() for UUID "
                                    + entityUuid, ex);
                    valid = true;  // Best effort: try removal anyway
                }
                if (valid) {
                    try {
                        entity.remove();
                        removalSucceeded = true;
                    } catch (Exception ex) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: failed to remove entity "
                                        + entityUuid + " during removeInstance()", ex);
                    }
                } else {
                    // isValid() returned false — entity is explicitly confirmed invalid
                    entityConfirmedInvalid = true;
                }
            }

            // Clear ownership metadata only when removal succeeded or entity
            // is explicitly confirmed invalid; preserve marker if removal failed
            // so startup/chunk-load cleanup can still identify the entity.
            if (entity != null && (removalSucceeded || entityConfirmedInvalid)) {
                try {
                    ownershipMarker.clear(entity);
                } catch (Exception ex) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: failed to clear ownership for entity "
                                    + entityUuid, ex);
                }
            }

            logger.info("[EventForge] BossManager: boss '" + instance.bossId()
                    + "' removed (UUID: " + entityUuid + ")");
            return true;
        }
        return false;
    }

    public void removeAll() {
        checkServerThread();
        java.util.List<BossInstance> snapshot = new java.util.ArrayList<>(
                activeInstances.values());
        for (BossInstance instance : snapshot) {
            Mob entity = instance.entity();
            if (entity != null) {
                boolean removalSucceeded = false;
                boolean entityConfirmedInvalid = false;
                try {
                    boolean valid = entity.isValid();
                    if (valid) {
                        try {
                            entity.remove();
                            removalSucceeded = true;
                        } catch (Exception ex) {
                            logger.log(Level.SEVERE,
                                    "[EventForge] BossManager: failed to remove entity "
                                            + instance.entityUuid() + " during removeAll()", ex);
                        }
                    } else {
                        // isValid() returned false — entity is explicitly confirmed invalid
                        entityConfirmedInvalid = true;
                    }
                } catch (Exception ex) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: validity check failed during removeAll() for UUID "
                                    + instance.entityUuid(), ex);
                    // Best effort: try removal even if validity inspection threw
                    try {
                        entity.remove();
                        removalSucceeded = true;
                    } catch (Exception removeEx) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: failed to remove entity "
                                        + instance.entityUuid() + " during removeAll()", removeEx);
                    }
                }

                // Clear ownership metadata only when removal succeeded or entity
                // is explicitly confirmed invalid; preserve marker if removal failed
                if (removalSucceeded || entityConfirmedInvalid) {
                    try {
                        ownershipMarker.clear(entity);
                    } catch (Exception ex) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: failed to clear ownership for entity "
                                        + instance.entityUuid() + " during removeAll()", ex);
                    }
                }
            }
            instance.markRemoved();
        }
        activeInstances.clear();
        instancesByBossId.clear();
    }

    public void close() {
        checkServerThread();
        if (closed) {
            return;
        }
        closed = true;

        java.util.List<BossInstance> snapshot = new java.util.ArrayList<>(
                activeInstances.values());
        int cleaned = 0;
        for (BossInstance instance : snapshot) {
            Mob entity = instance.entity();
            if (entity != null) {
                boolean removalSucceeded = false;
                boolean entityConfirmedInvalid = false;
                try {
                    boolean valid = entity.isValid();
                    if (valid) {
                        try {
                            entity.remove();
                            cleaned++;
                            removalSucceeded = true;
                        } catch (Exception ex) {
                            logger.log(Level.SEVERE,
                                    "[EventForge] BossManager: failed to remove entity "
                                            + instance.entityUuid() + " during shutdown", ex);
                        }
                    } else {
                        // isValid() returned false — entity is explicitly confirmed invalid
                        entityConfirmedInvalid = true;
                    }
                } catch (Exception ex) {
                    logger.log(Level.SEVERE,
                            "[EventForge] BossManager: validity check failed during shutdown for UUID "
                                    + instance.entityUuid(), ex);
                    // Best effort: try removal even if validity inspection threw
                    try {
                        entity.remove();
                        cleaned++;
                        removalSucceeded = true;
                    } catch (Exception removeEx) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: failed to remove entity "
                                        + instance.entityUuid() + " during shutdown", removeEx);
                    }
                }

                // Clear ownership metadata only when removal succeeded or entity
                // is explicitly confirmed invalid; preserve marker if removal failed
                if (removalSucceeded || entityConfirmedInvalid) {
                    try {
                        ownershipMarker.clear(entity);
                    } catch (Exception ex) {
                        logger.log(Level.SEVERE,
                                "[EventForge] BossManager: failed to clear ownership for entity "
                                        + instance.entityUuid() + " during shutdown", ex);
                    }
                }
            }
            instance.markShutdown();
        }
        activeInstances.clear();
        instancesByBossId.clear();

        logger.info("[EventForge] BossManager: shut down, cleaned "
                + cleaned + " managed boss(es)");
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        checkServerThread();
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob)) {
            return;
        }
        UUID uuid = entity.getUniqueId();
        BossInstance instance = activeInstances.get(uuid);
        if (instance == null) {
            return;
        }
        if (instance.markDefeated()) {
            activeInstances.remove(uuid);
            Set<UUID> uuids = instancesByBossId.get(instance.bossId());
            if (uuids != null) {
                uuids.remove(uuid);
                if (uuids.isEmpty()) {
                    instancesByBossId.remove(instance.bossId());
                }
            }
            logger.info("[EventForge] BossManager: boss '" + instance.bossId()
                    + "' defeated (UUID: " + uuid + ")");
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityRemove(EntityRemoveEvent event) {
        checkServerThread();
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob)) {
            return;
        }
        UUID uuid = entity.getUniqueId();
        BossInstance instance = activeInstances.get(uuid);
        if (instance == null) {
            return;
        }
        if (instance.markRemoved()) {
            activeInstances.remove(uuid);
            Set<UUID> uuids = instancesByBossId.get(instance.bossId());
            if (uuids != null) {
                uuids.remove(uuid);
                if (uuids.isEmpty()) {
                    instancesByBossId.remove(instance.bossId());
                }
            }
            logger.info("[EventForge] BossManager: boss '" + instance.bossId()
                    + "' removed (UUID: " + uuid + ")");
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onChunkLoad(ChunkLoadEvent event) {
        checkServerThread();
        Chunk chunk = event.getChunk();
        if (chunk == null) {
            return;
        }
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof Mob)) {
                continue;
            }
            if (!ownershipMarker.isMarked(entity)) {
                continue;
            }
            UUID uuid = entity.getUniqueId();
            BossInstance instance = activeInstances.get(uuid);
            if (instance != null) {
                // Tracked entity — rebind the entity reference if needed
                Mob mob = (Mob) entity;
                if (!mob.equals(instance.entity())) {
                    instance.setEntity(mob);
                }
                continue;
            }
            // Stale marked entity not tracked by this manager — remove it
            entity.remove();
            logger.warning("[EventForge] Removed stale managed boss on chunk load "
                    + "(UUID: " + uuid + ", world: " + chunk.getWorld().getName() + ")");
        }
    }

    private void markManaged(Entity entity, BossId bossId) {
        ownershipMarker.mark(entity, bossId);
    }

    public boolean isManaged(Entity entity) {
        checkServerThread();
        if (entity == null) {
            return false;
        }
        return ownershipMarker.isMarked(entity);
    }

    public void cleanupStaleManagedEntities() {
        checkServerThread();
        int removed = 0;
        for (World world : worldProvider.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof Mob)) {
                    continue;
                }
                if (!ownershipMarker.isMarked(entity)) {
                    continue;
                }
                UUID uuid = entity.getUniqueId();
                if (activeInstances.containsKey(uuid)) {
                    continue;
                }
                entity.remove();
                removed++;
                logger.warning("[EventForge] Removed stale managed boss "
                        + "(UUID: " + uuid + ", world: " + world.getName() + ")");
            }
        }
        logger.info("[EventForge] Stale managed entity cleanup: removed "
                + removed + " stale boss(es)");
    }

    protected void checkServerThread() {
        if (!serverThreadChecker.isPrimaryThread()) {
            throw new IllegalStateException(
                    "BossManager operations must occur on the server thread");
        }
    }

    protected void checkNotClosed() {
        if (closed) {
            throw new IllegalStateException("BossManager is closed");
        }
    }

    /**
     * Production implementation of {@link BossOwnershipMarker} using
     * PersistentDataContainer with EventForge NamespacedKeys.
     */
    static class PdcOwnershipMarker implements BossOwnershipMarker {
        private final NamespacedKey managedKey;
        private final NamespacedKey bossIdKey;

        PdcOwnershipMarker(JavaPlugin plugin) {
            this.managedKey = new NamespacedKey(plugin, MANAGED_BOSS_KEY);
            this.bossIdKey = new NamespacedKey(plugin, BOSS_ID_KEY);
        }

        @Override
        public void mark(Entity entity, BossId bossId) {
            PersistentDataContainer pdc = entity.getPersistentDataContainer();
            pdc.set(managedKey, PersistentDataType.BYTE, (byte) 1);
            pdc.set(bossIdKey, PersistentDataType.STRING, bossId.value());
        }

        @Override
        public boolean isMarked(Entity entity) {
            PersistentDataContainer pdc = entity.getPersistentDataContainer();
            return pdc != null && pdc.has(managedKey, PersistentDataType.BYTE);
        }

        @Override
        public void clear(Entity entity) {
            PersistentDataContainer pdc = entity.getPersistentDataContainer();
            pdc.remove(managedKey);
            pdc.remove(bossIdKey);
        }
    }
}