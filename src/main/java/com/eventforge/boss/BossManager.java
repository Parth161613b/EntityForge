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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public class BossManager implements Listener {

    public static final String MANAGED_BOSS_KEY = "eventforge_managed_boss";
    public static final String BOSS_ID_KEY = "eventforge_boss_id";

    private final JavaPlugin plugin;
    protected final EventForgeLogger logger;
    private final BossSpawner spawner;
    private final NamespacedKey managedKey;
    private final NamespacedKey bossIdKey;

    protected final Map<UUID, BossInstance> activeInstances = new HashMap<>();
    protected final Map<BossId, Set<UUID>> instancesByBossId = new HashMap<>();
    protected volatile boolean closed = false;

    public BossManager(JavaPlugin plugin, EventForgeLogger logger, BossSpawner spawner) {
        this.plugin = Objects.requireNonNull(plugin, "Plugin cannot be null");
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.spawner = Objects.requireNonNull(spawner, "Spawner cannot be null");
        this.managedKey = new NamespacedKey(plugin, MANAGED_BOSS_KEY);
        this.bossIdKey = new NamespacedKey(plugin, BOSS_ID_KEY);
    }

    // Package-private constructor for testing without a real plugin
    BossManager(EventForgeLogger logger) {
        this.plugin = null;
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.spawner = null;
        this.managedKey = null;
        this.bossIdKey = null;
    }

    public BossInstance spawn(BossConfig config, Location location) {
        checkServerThread();
        checkNotClosed();
        Objects.requireNonNull(config, "Config cannot be null");
        Objects.requireNonNull(location, "Location cannot be null");

        Mob mob = spawner.spawn(config, location);
        if (mob == null) {
            return null;
        }

        BossInstance instance = new BossInstance(
                mob.getUniqueId(), config.id(), config, mob, location);

        markManaged(mob, config.id());

        activeInstances.put(instance.entityUuid(), instance);
        instancesByBossId.computeIfAbsent(config.id(), k -> new HashSet<>())
                .add(instance.entityUuid());

        logger.info("[EventForge] BossManager: tracked instance '" + config.id()
                + "' (UUID: " + instance.entityUuid() + ")");
        return instance;
    }

    public BossInstance getInstance(UUID entityUuid) {
        Objects.requireNonNull(entityUuid, "Entity UUID cannot be null");
        return activeInstances.get(entityUuid);
    }

    public Collection<BossInstance> getInstances(BossId bossId) {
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
        return Collections.unmodifiableCollection(
                new java.util.ArrayList<>(activeInstances.values()));
    }

    public int getActiveCount() {
        return activeInstances.size();
    }

    public int getActiveCount(BossId bossId) {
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

    public void removeAll() {
        checkServerThread();
        java.util.List<BossInstance> snapshot = new java.util.ArrayList<>(
                activeInstances.values());
        for (BossInstance instance : snapshot) {
            Mob entity = instance.entity();
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
            instance.markShutdown();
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
        if (managedKey == null) {
            return; // test mode
        }
        Chunk chunk = event.getChunk();
        if (chunk == null) {
            return;
        }
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof Mob)) {
                continue;
            }
            PersistentDataContainer pdc = entity.getPersistentDataContainer();
            if (!pdc.has(managedKey, PersistentDataType.BYTE)) {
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
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(managedKey, PersistentDataType.BYTE, (byte) 1);
        pdc.set(bossIdKey, PersistentDataType.STRING, bossId.value());
    }

    public boolean isManaged(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (managedKey == null) {
            return true; // test mode
        }
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        return pdc != null && pdc.has(managedKey, PersistentDataType.BYTE);
    }

    public void cleanupStaleManagedEntities() {
        checkServerThread();
        if (managedKey == null) {
            return; // test mode
        }
        int removed = 0;
        for (World world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof Mob)) {
                    continue;
                }
                PersistentDataContainer pdc = entity.getPersistentDataContainer();
                if (!pdc.has(managedKey, PersistentDataType.BYTE)) {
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
        if (!plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException(
                    "BossManager operations must occur on the server thread");
        }
    }

    protected void checkNotClosed() {
        if (closed) {
            throw new IllegalStateException("BossManager is closed");
        }
    }
}