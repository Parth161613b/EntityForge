package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.NamespacedKey;

import java.util.*;
import java.util.logging.Level;

public class PlayerStateApplier {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;

    public PlayerStateApplier(JavaPlugin plugin, EventForgeLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public record ApplyResult(
            boolean success,
            String errorMessage,
            Throwable error,
            RollbackOutcome rollbackOutcome
    ) {
        public static ApplyResult ofSuccess() {
            return new ApplyResult(true, null, null, null);
        }
        public static ApplyResult ofFailed(String errorMessage, Throwable error, RollbackOutcome rollbackOutcome) {
            return new ApplyResult(false, errorMessage, error, rollbackOutcome);
        }
    }

    public enum RollbackOutcome {
        NOT_ATTEMPTED,
        SUCCEEDED,
        FAILED
    }

    public record RollbackBaseline(
            UUID playerUuid,
            Location location,
            GameMode gameMode,
            boolean allowFlight,
            boolean flying,
            double walkSpeed,
            double flySpeed,
            double health,
            double absorption,
            int foodLevel,
            float saturation,
            float exhaustion,
            int totalExperience,
            int level,
            float expProgress,
            ItemStack[] inventoryContents,
            ItemStack[] armorContents,
            ItemStack offhandItem,
            int heldItemSlot,
            ItemStack[] enderChestContents,
            List<PotionEffect> potionEffects,
            int fireTicks,
            int freezeTicks,
            float fallDistance
    ) { }

    public RollbackBaseline captureBaseline(PlayerStateAccess access) {
        ItemStack[] inventoryContents = access.getInventoryContents().clone();
        ItemStack[] armorContents = access.getArmorContents().clone();
        ItemStack offhandItem = access.getItemInOffHand();
        ItemStack[] enderChestContents = access.getEnderChestContents().clone();
        List<PotionEffect> potionEffects = new ArrayList<>(access.getActivePotionEffects());
        return new RollbackBaseline(
                access.getPlayerUuid(),
                access.getLocation(),
                access.getGameMode(),
                access.getAllowFlight(),
                access.isFlying(),
                access.getWalkSpeed(),
                access.getFlySpeed(),
                access.getHealth(),
                access.getAbsorptionAmount(),
                access.getFoodLevel(),
                access.getSaturation(),
                access.getExhaustion(),
                access.getTotalExperience(),
                access.getLevel(),
                access.getExp(),
                inventoryContents,
                armorContents,
                offhandItem,
                access.getHeldItemSlot(),
                enderChestContents,
                potionEffects,
                access.getFireTicks(),
                access.getFreezeTicks(),
                access.getFallDistance()
        );
    }

    public ApplyResult applyPlayerState(PlayerStateAccess access, PlayerSnapshot snapshot) {
        RollbackBaseline baseline = captureBaseline(access);

        try {
            applyLocation(access, snapshot);
            applyInventory(access, snapshot);
            applyEnderChest(access, snapshot);
            applyHealth(access, snapshot);
            applyHunger(access, snapshot);
            applyExperience(access, snapshot);
            applyGameMode(access, snapshot);
            applyPotionEffects(access, snapshot);
            applyEnvironment(access, snapshot);

            return ApplyResult.ofSuccess();

        } catch (Exception ex) {
            if (logger != null) {
                logger.log(Level.SEVERE,
                        "Failed to apply player state for " + access.getPlayerName()
                                + " (UUID=" + access.getPlayerUuid() + ")", ex);
            }

            RollbackOutcome rollbackOutcome = rollback(access, baseline);

            return ApplyResult.ofFailed(
                    "Failed to apply player state: " + ex.getMessage(),
                    ex,
                    rollbackOutcome);
        }
    }

    public RollbackOutcome rollback(PlayerStateAccess access, RollbackBaseline baseline) {
        try {
            World world = baseline.location().getWorld();
            if (world != null) {
                Location loc = baseline.location();
                access.teleport(loc.getWorld().getUID(), loc.getX(), loc.getY(), loc.getZ(),
                        loc.getYaw(), loc.getPitch());
            }
            access.clearInventory();
            access.setInventoryContents(baseline.inventoryContents());
            access.setArmorContents(baseline.armorContents());
            if (baseline.offhandItem() != null) {
                access.setItemInOffHand(baseline.offhandItem());
            }
            access.setHeldItemSlot(baseline.heldItemSlot());
            if (baseline.enderChestContents() != null) {
                access.setEnderChestContents(baseline.enderChestContents());
            }
            double maxHealth = access.getMaxHealth();
            double targetHealth = Math.min(Math.max(0.0, baseline.health()), maxHealth);
            access.setHealth(targetHealth);
            access.setAbsorptionAmount(Math.max(0.0, baseline.absorption()));
            access.setFoodLevel(Math.max(0, Math.min(20, baseline.foodLevel())));
            access.setSaturation(Math.max(0.0f, baseline.saturation()));
            access.setExhaustion(Math.max(0.0f, baseline.exhaustion()));
            access.setTotalExperience(baseline.totalExperience());
            access.setLevel(baseline.level());
            access.setExp(Math.max(0.0f, Math.min(1.0f, baseline.expProgress())));
            access.setGameMode(baseline.gameMode());
            if (baseline.gameMode() == GameMode.CREATIVE || baseline.gameMode() == GameMode.SPECTATOR) {
                access.setAllowFlight(true);
            } else {
                access.setAllowFlight(baseline.allowFlight());
            }
            if (baseline.gameMode() == GameMode.CREATIVE || baseline.gameMode() == GameMode.SPECTATOR) {
                access.setFlying(baseline.flying());
            } else if (baseline.gameMode() == GameMode.SURVIVAL || baseline.gameMode() == GameMode.ADVENTURE) {
                access.setFlying(baseline.allowFlight() && baseline.flying());
            }
            access.setWalkSpeed((float) baseline.walkSpeed());
            access.setFlySpeed((float) baseline.flySpeed());
            access.clearPotionEffects();
            for (PotionEffect effect : baseline.potionEffects()) {
                access.addPotionEffect(effect, true);
            }
            access.setFireTicks(baseline.fireTicks());
            access.setFreezeTicks(baseline.freezeTicks());
            access.setFallDistance(baseline.fallDistance());
            return RollbackOutcome.SUCCEEDED;
        } catch (Exception ex) {
            if (logger != null) {
                logger.log(Level.SEVERE, "Rollback failed for player " + baseline.playerUuid(), ex);
            }
            return RollbackOutcome.FAILED;
        }
    }

    private void applyLocation(PlayerStateAccess access, PlayerSnapshot snapshot) {
        LocationSnapshot loc = snapshot.location();
        if (!access.teleport(loc.worldUuid(), loc.x(), loc.y(), loc.z(), loc.yaw(), loc.pitch())) {
            throw new IllegalStateException(
                    "Teleport failed to world " + loc.worldName() + " at (" + loc.x() + "," + loc.y() + "," + loc.z() + ")");
        }
    }

    private void applyInventory(PlayerStateAccess access, PlayerSnapshot snapshot) {
        InventorySnapshot inv = snapshot.inventory();
        access.clearInventory();

        var armor = inv.armorContents();
        for (Map.Entry<Integer, byte[]> entry : armor.entrySet()) {
            ItemStack item = deserializeItemStack(entry.getValue());
            if (item != null) {
                access.setItem(entry.getKey(), item);
            }
        }

        var storage = inv.storageContents();
        for (Map.Entry<Integer, byte[]> entry : storage.entrySet()) {
            ItemStack item = deserializeItemStack(entry.getValue());
            if (item != null) {
                access.setItem(entry.getKey(), item);
            }
        }

        byte[] offhandData = inv.offhand();
        if (offhandData != null && offhandData.length > 0) {
            ItemStack offhand = deserializeItemStack(offhandData);
            access.setItemInOffHand(offhand);
        }

        int selectedSlot = inv.selectedHotbarSlot();
        if (selectedSlot >= 0 && selectedSlot <= 8) {
            access.setHeldItemSlot(selectedSlot);
        }
    }

    private void applyEnderChest(PlayerStateAccess access, PlayerSnapshot snapshot) {
        InventorySnapshot inv = snapshot.inventory();
        if (!inv.isEnderChestCaptured() || inv.getEnderChestContents() == null) {
            return;
        }

        access.clearEnderChest();

        var ecContents = inv.getEnderChestContents();
        for (Map.Entry<Integer, byte[]> entry : ecContents.entrySet()) {
            ItemStack item = deserializeItemStack(entry.getValue());
            if (item != null) {
                access.setEnderChestItem(entry.getKey(), item);
            }
        }
    }

    private void applyHealth(PlayerStateAccess access, PlayerSnapshot snapshot) {
        HealthSnapshot health = snapshot.health();

        double maxHealth = access.getMaxHealth();

        double targetHealth = Math.min(Math.max(0.0, health.health()), maxHealth);
        if (!Double.isFinite(targetHealth)) {
            targetHealth = maxHealth;
        }
        access.setHealth(targetHealth);

        double absorption = Math.max(0.0, health.absorption());
        if (!Double.isFinite(absorption)) {
            absorption = 0.0;
        }
        access.setAbsorptionAmount(absorption);
    }

    private void applyHunger(PlayerStateAccess access, PlayerSnapshot snapshot) {
        HungerSnapshot hunger = snapshot.hunger();
        access.setFoodLevel(Math.max(0, Math.min(20, hunger.foodLevel())));
        access.setSaturation(Math.max(0.0f, hunger.saturation()));
        access.setExhaustion(Math.max(0.0f, hunger.exhaustion()));
    }

    private void applyExperience(PlayerStateAccess access, PlayerSnapshot snapshot) {
        ExperienceSnapshot exp = snapshot.experience();
        access.setTotalExperience(exp.totalExperience());
        access.setLevel(exp.level());
        access.setExp(Math.max(0.0f, Math.min(1.0f, exp.progress())));
    }

    private void applyGameMode(PlayerStateAccess access, PlayerSnapshot snapshot) {
        GameModeSnapshot gm = snapshot.gameMode();
        GameMode targetMode = gm.gameMode();

        access.setGameMode(targetMode);

        boolean allowFlight = gm.allowFlight();
        if (targetMode == GameMode.CREATIVE || targetMode == GameMode.SPECTATOR) {
            access.setAllowFlight(true);
        } else {
            access.setAllowFlight(allowFlight);
        }

        boolean targetFlying = gm.flying();
        if (targetMode == GameMode.CREATIVE || targetMode == GameMode.SPECTATOR) {
            access.setFlying(targetFlying);
        } else if (targetMode == GameMode.SURVIVAL || targetMode == GameMode.ADVENTURE) {
            access.setFlying(allowFlight && targetFlying);
        }

        access.setWalkSpeed(gm.walkSpeed());
        access.setFlySpeed(gm.flySpeed());
    }

    private void applyPotionEffects(PlayerStateAccess access, PlayerSnapshot snapshot) {
        access.clearPotionEffects();

        for (PotionEffectsSnapshot.PotionEffectData data : snapshot.potionEffects().effects()) {
            PotionEffectType type = null;
            try {
                type = PotionEffectType.getByKey(NamespacedKey.fromString(data.effectType()));
            } catch (Exception ex) {
                if (logger != null) {
                    logger.log(Level.WARNING,
                            "Failed to resolve potion effect type: " + data.effectType(), ex);
                }
            }
            if (type != null) {
                access.addPotionEffect(new PotionEffect(
                        type,
                        data.duration(),
                        data.amplifier(),
                        data.ambient(),
                        data.hasParticles(),
                        data.hasIcon()
                ), true);
            }
        }
    }

    private void applyEnvironment(PlayerStateAccess access, PlayerSnapshot snapshot) {
        EnvironmentSnapshot env = snapshot.environment();
        access.setFireTicks(env.fireTicks());
        access.setFreezeTicks(env.freezeTicks());
        access.setFallDistance(env.fallDistance());
    }

    private ItemStack deserializeItemStack(byte[] data) {
        return InventorySnapshot.deserializeItemStack(data);
    }

    private double getEffectiveMaxHealth(PlayerStateAccess access) {
        return access.getMaxHealth();
    }

}