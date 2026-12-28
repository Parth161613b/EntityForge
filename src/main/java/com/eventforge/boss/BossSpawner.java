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

import java.util.Objects;
import java.util.logging.Level;
import java.util.function.BooleanSupplier;
/**
 * Spawns a validated boss definition into a specified world location.
 * <p>
 * Performs pre-spawn validation, spawns using
 * {@link CreatureSpawnEvent.SpawnReason#CUSTOM}, verifies the result,
 * applies display name and visibility, and cleans up on failure.
 * <p>
 * This phase does NOT apply max-health, attributes, equipment, or other
 * boss-specific modifications. Those belong to subsequent development work.
 */
public final class BossSpawner {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final MiniMessage miniMessage;
    private final BooleanSupplier serverThreadSupplier;

    public BossSpawner(JavaPlugin plugin, EventForgeLogger logger) {
        this.plugin = Objects.requireNonNull(plugin, "Plugin cannot be null");
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.miniMessage = MiniMessage.miniMessage();
        // Fail-closed: a missing server or an undeterminable thread status
        // must not permit spawning.
        this.serverThreadSupplier = () -> {
            try {
                return plugin.getServer() != null && plugin.getServer().isPrimaryThread();
            } catch (Exception e) {
                throw new IllegalStateException(
                        "Cannot determine server thread status for BossSpawner", e);
            }
        };
    }

    /**
     * Test constructor that accepts a server thread supplier directly,
     * avoiding the need for a real JavaPlugin instance.
     */
    BossSpawner(EventForgeLogger logger, BooleanSupplier serverThreadSupplier) {
        this.plugin = null;
        this.logger = Objects.requireNonNull(logger, "Logger cannot be null");
        this.miniMessage = MiniMessage.miniMessage();
        this.serverThreadSupplier = Objects.requireNonNull(serverThreadSupplier, "Server thread supplier cannot be null");
    }

    /**
     * Spawns a boss definition at the given location.
     * <p>
     * All operations must occur on the server thread. Asynchronous callers
     * are rejected before any Bukkit world/entity API is touched.
     *
     * @param config  the boss configuration (must be enabled and valid)
     * @param location the spawn location (chunk must be loaded, inside border)
     * @return the spawned Mob, or null if spawning failed
     */
    public Mob spawn(BossConfig config, Location location) {
        checkServerThread();
        if (config == null) {
            logger.warning("[EventForge] BossSpawner: config is null");
            return null;
        }
        if (!config.enabled()) {
            logger.warning("[EventForge] BossSpawner: boss '" + config.id()
                    + "' is disabled, cannot spawn");
            return null;
        }

        EntityType entityType = config.entityType();
        if (!BossEntityTypeValidator.isValidBossType(entityType)) {
            logger.warning("[EventForge] BossSpawner: entity type '"
                    + entityType + "' is not a valid boss type for '"
                    + config.id() + "'");
            return null;
        }

        if (location == null) {
            logger.warning("[EventForge] BossSpawner: location is null");
            return null;
        }
        World world = location.getWorld();
        if (world == null) {
            logger.warning("[EventForge] BossSpawner: location world is null");
            return null;
        }
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            logger.warning("[EventForge] BossSpawner: non-finite coordinates "
                    + "(" + x + ", " + y + ", " + z + ")");
            return null;
        }
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            logger.warning("[EventForge] BossSpawner: chunk not loaded at "
                    + location.getBlockX() + ", " + location.getBlockZ());
            return null;
        }

        WorldBorder border = world.getWorldBorder();
        if (border != null && !border.isInside(location)) {
            logger.warning("[EventForge] BossSpawner: location outside world border");
            return null;
        }

        Mob spawnedMob = null;
        Entity originalEntity = null;  // Retained outside try for all cleanup paths
        try {
            Entity spawned = world.spawnEntity(location, entityType,
                    CreatureSpawnEvent.SpawnReason.CUSTOM);

            if (spawned == null) {
                logger.warning("[EventForge] BossSpawner: spawn returned null entity "
                        + "for '" + config.id() + "'");
                return null;
            }

            // Retain the original Entity independently of the Mob cast so that
            // a non-Mob entity may still be removed on cleanup.
            originalEntity = spawned;

            if (!(spawned instanceof Mob)) {
                String typeInfo;
                try {
                    typeInfo = spawned.getType().toString();
                } catch (Exception ex) {
                    typeInfo = "<type lookup failed>";
                    logger.log(Level.SEVERE,
                            "[EventForge] BossSpawner: failed to read entity type during rejection",
                            ex);
                }
                logger.warning("[EventForge] BossSpawner: spawned entity is not a Mob: "
                        + typeInfo);
                cleanupEntity(originalEntity, "non-Mob spawn result");
                return null;
            }

            spawnedMob = (Mob) spawned;

            if (spawnedMob.getType() != entityType) {
                logger.warning("[EventForge] BossSpawner: spawned type '"
                        + spawnedMob.getType() + "' does not match configured '"
                        + entityType + "'");
                cleanupEntity(originalEntity, "wrong entity type");
                spawnedMob = null;
                return null;
            }

            if (spawnedMob.getWorld() != world) {
                logger.warning("[EventForge] BossSpawner: spawned entity in wrong world");
                cleanupEntity(originalEntity, "wrong world");
                spawnedMob = null;
                return null;
            }

            if (!spawnedMob.isValid()) {
                logger.warning("[EventForge] BossSpawner: spawned entity is not valid");
                cleanupEntity(originalEntity, "invalid entity");
                spawnedMob = null;
                return null;
            }

            if (spawnedMob.isDead()) {
                logger.warning("[EventForge] BossSpawner: spawned entity is dead");
                cleanupEntity(originalEntity, "dead entity");
                spawnedMob = null;
                return null;
            }

            applyDisplayName(spawnedMob, config);

            logger.info("[EventForge] Spawned boss '" + config.id()
                    + "' as " + entityType + " at " + location.toString()
                    + " (UUID: " + spawnedMob.getUniqueId() + ")");
            return spawnedMob;

        } catch (Exception ex) {
            logger.log(Level.SEVERE, "[EventForge] BossSpawner: failed to spawn boss '"
                    + config.id() + "'", ex);
            // Clean up any entity that was created before the exception,
            // using the retained original Entity reference.
            if (originalEntity != null) {
                cleanupEntity(originalEntity, "exception during spawn");
            }
            return null;
        }
    }

    /**
     * Best-effort cleanup of a spawned entity. Validity inspection and removal
     * are independently protected so one failure does not prevent the other.
     * Exceptions from cleanup do not escape; they are logged.
     */
    private void cleanupEntity(Entity entity, String reason) {
        if (entity == null) {
            return;
        }
        boolean valid = false;
        try {
            valid = entity.isValid();
        } catch (Exception ex) {
            logger.log(Level.SEVERE,
                    "[EventForge] BossSpawner: validity check failed during cleanup ("
                            + reason + ")", ex);
        }
        // Attempt removal even if validity inspection failed - best effort cleanup
        try {
            entity.remove();
        } catch (Exception ex) {
            logger.log(Level.SEVERE,
                    "[EventForge] BossSpawner: removal failed during cleanup ("
                            + reason + ")", ex);
        }
    }

    private void checkServerThread() {
        try {
            if (!serverThreadSupplier.getAsBoolean()) {
                throw new IllegalStateException(
                        "BossSpawner.spawn() must be called on the server thread");
            }
        } catch (Exception e) {
            throw new IllegalStateException(
                    "BossSpawner.spawn() thread check failed: " + e.getMessage(), e);
        }
    }

    private void applyDisplayName(Mob mob, BossConfig config) {
        String displayName = config.displayName();
        boolean showName = config.isShowName();

        try {
            if (showName && displayName != null && !displayName.isEmpty()) {
                Component component = miniMessage.deserialize(displayName);
                mob.customName(component);
            } else {
                mob.customName(null);
            }
        } catch (Exception ex) {
            logger.warning("[EventForge] Failed to apply display name to boss '"
                    + config.id() + "': " + ex.getMessage());
        }
    }
}