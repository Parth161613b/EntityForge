package com.eventforge.participant.snapshot;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Abstraction over Bukkit Player state for {@link PlayerStateApplier}.
 * <p>
 * All player-state reads and writes are funneled through this interface so
 * that:
 * <ul>
 *   <li>The production implementation ({@link BukkitPlayerStateAccess})
 *       delegates to real Bukkit/Paper APIs.</li>
 *   <li>Tests can use a fake implementation ({@code TestPlayerStateAccess})
 *       that records every call for deterministic assertions.</li>
 *   <li>No live Bukkit objects cross into database worker threads.</li>
 * </ul>
 */
public interface PlayerStateAccess {

    // ── Identity ──
    UUID getPlayerUuid();
    String getPlayerName();

    // ── Location ──
    Location getLocation();
    UUID getWorldUuid();

    boolean teleport(UUID worldUuid, double x, double y, double z, float yaw, float pitch);

    // ── Inventory ──
    ItemStack[] getInventoryContents();
    ItemStack[] getArmorContents();
    ItemStack getItemInOffHand();
    void clearInventory();
    void setInventoryContents(ItemStack[] contents);
    void setArmorContents(ItemStack[] contents);
    void setItem(int slot, ItemStack item);
    void setItemInOffHand(ItemStack item);
    int getHeldItemSlot();
    void setHeldItemSlot(int slot);

    // ── Ender chest ──
    void clearEnderChest();
    void setEnderChestContents(ItemStack[] contents);
    void setEnderChestItem(int slot, ItemStack item);
    ItemStack[] getEnderChestContents();

    // ── Health ──
    double getHealth();
    void setHealth(double health);
    double getAbsorptionAmount();
    void setAbsorptionAmount(double amount);
    double getMaxHealth();

    // ── Hunger ──
    int getFoodLevel();
    void setFoodLevel(int level);
    float getSaturation();
    void setSaturation(float saturation);
    float getExhaustion();
    void setExhaustion(float exhaustion);

    // ── Experience ──
    int getTotalExperience();
    void setTotalExperience(int totalExperience);
    int getLevel();
    void setLevel(int level);
    float getExp();
    void setExp(float exp);

    // ── Game mode & movement ──
    GameMode getGameMode();
    void setGameMode(GameMode mode);
    boolean getAllowFlight();
    void setAllowFlight(boolean allowFlight);
    boolean isFlying();
    void setFlying(boolean flying);
    float getWalkSpeed();
    void setWalkSpeed(float walkSpeed);
    float getFlySpeed();
    void setFlySpeed(float flySpeed);

    // ── Potion effects ──
    Collection<PotionEffect> getActivePotionEffects();
    void clearPotionEffects();
    void addPotionEffect(PotionEffect effect, boolean force);

    // ── Environment ──
    int getFireTicks();
    void setFireTicks(int ticks);
    int getFreezeTicks();
    void setFreezeTicks(int ticks);
    float getFallDistance();
    void setFallDistance(float distance);
}
