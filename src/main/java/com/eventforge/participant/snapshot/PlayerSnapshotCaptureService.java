package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Instant;
import java.util.*;
import java.util.UUID;

/**
 * Captures player state on the server thread for EventForge event participation.
 * <p>
 * All capture operations must be performed on the main server thread to safely
 * access mutable Bukkit player state. The resulting PlayerSnapshot is an
 * immutable value object safe for serialization and database persistence.
 */
public class PlayerSnapshotCaptureService {

    private static final int SNAPSHOT_VERSION = PlayerSnapshot.CURRENT_VERSION;

    /**
     * Captures the complete state of a player at the moment of the call.
     * <p>
     * Must be called on the main server thread.
     *
     * @param player the player to capture
     * @param sessionId the session UUID this snapshot belongs to
     * @return a new PlayerSnapshot with CAPTURED status
     */
    public PlayerSnapshot capture(Player player, UUID sessionId) {
        return capture(player, sessionId, false);
    }

    public PlayerSnapshot capture(Player player, UUID sessionId, boolean captureEnderChest) {
        Objects.requireNonNull(player, "Player cannot be null");
        Objects.requireNonNull(sessionId, "Session UUID cannot be null");

        PlayerSnapshotId snapshotId = new PlayerSnapshotId(UUID.randomUUID());
        Instant now = Instant.now();

        LocationSnapshot location = captureLocation(player);
        InventorySnapshot inventory = captureInventory(player, captureEnderChest);
        HealthSnapshot health = captureHealth(player);
        HungerSnapshot hunger = captureHunger(player);
        ExperienceSnapshot experience = captureExperience(player);
        GameModeSnapshot gameMode = captureGameMode(player);
        PotionEffectsSnapshot potionEffects = capturePotionEffects(player);
        EnvironmentSnapshot environment = captureEnvironment(player);

        return new PlayerSnapshot(
                snapshotId,
                sessionId,
                player.getUniqueId(),
                player.getName(),
                SNAPSHOT_VERSION,
                location,
                inventory,
                health,
                hunger,
                experience,
                gameMode,
                potionEffects,
                environment,
                now,
                SnapshotStatus.CAPTURED
        );
    }

    private LocationSnapshot captureLocation(Player player) {
        var loc = player.getLocation();
        return new LocationSnapshot(
                loc.getWorld().getUID(),
                loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch()
        );
    }

    private InventorySnapshot captureInventory(Player player, boolean captureEnderChest) {
        var inv = player.getInventory();

        Map<Integer, byte[]> armorContents = new LinkedHashMap<>();
        var armor = inv.getArmorContents();
        for (int i = 0; i < armor.length; i++) {
            if (armor[i] != null) {
                armorContents.put(i, InventorySnapshot.serializeItemStack(armor[i]));
            } else {
                armorContents.put(i, new byte[0]);
            }
        }

        Map<Integer, byte[]> storageContents = new LinkedHashMap<>();
        var storage = inv.getStorageContents();
        for (int i = 0; i < storage.length; i++) {
            if (storage[i] != null) {
                storageContents.put(i, InventorySnapshot.serializeItemStack(storage[i]));
            } else {
                storageContents.put(i, new byte[0]);
            }
        }

        byte[] offhand = InventorySnapshot.serializeItemStack(inv.getItemInOffHand());

        Map<Integer, byte[]> enderChestContents = null;
        if (captureEnderChest) {
            enderChestContents = new LinkedHashMap<>();
            var enderChest = player.getEnderChest();
            var contents = enderChest.getContents();
            for (int i = 0; i < contents.length; i++) {
                if (contents[i] != null) {
                    enderChestContents.put(i, InventorySnapshot.serializeItemStack(contents[i]));
                } else {
                    enderChestContents.put(i, new byte[0]);
                }
            }
        }

        return new InventorySnapshot(
                armorContents,
                storageContents,
                offhand,
                inv.getHeldItemSlot(),
                enderChestContents,
                captureEnderChest
        );
    }

    private HealthSnapshot captureHealth(Player player) {
        return new HealthSnapshot(player.getHealth(), player.getAbsorptionAmount());
    }

    private HungerSnapshot captureHunger(Player player) {
        return new HungerSnapshot(player.getFoodLevel(), player.getSaturation(), player.getExhaustion());
    }

    private ExperienceSnapshot captureExperience(Player player) {
        return new ExperienceSnapshot(player.getLevel(), player.getExp(), player.getTotalExperience());
    }

    private GameModeSnapshot captureGameMode(Player player) {
        return new GameModeSnapshot(
                player.getGameMode(),
                player.getAllowFlight(),
                player.isFlying(),
                player.getWalkSpeed(),
                player.getFlySpeed()
        );
    }

    private PotionEffectsSnapshot capturePotionEffects(Player player) {
        List<PotionEffectsSnapshot.PotionEffectData> effects = new ArrayList<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            effects.add(new PotionEffectsSnapshot.PotionEffectData(
                    effect.getType().getKey().toString(),
                    effect.getDuration(),
                    effect.getAmplifier(),
                    effect.isAmbient(),
                    effect.hasParticles(),
                    effect.hasIcon()
            ));
        }
        return new PotionEffectsSnapshot(effects);
    }

    private EnvironmentSnapshot captureEnvironment(Player player) {
        return new EnvironmentSnapshot(
                player.getFireTicks(),
                player.getFreezeTicks(),
                player.getFallDistance()
        );
    }
}