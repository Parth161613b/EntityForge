package com.eventforge.participant.snapshot;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Production implementation of {@link PlayerStateAccess} that delegates to a
 * live Bukkit {@link Player}. Used on the Paper server thread for all
 * player-state mutations during restoration and rollback.
 */
public class BukkitPlayerStateAccess implements PlayerStateAccess {

    private final Player player;

    public BukkitPlayerStateAccess(Player player) {
        this.player = player;
    }

    // ── Location ──
    @Override
    public UUID getPlayerUuid() {
        return player.getUniqueId();
    }

    @Override
    public String getPlayerName() {
        return player.getName();
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public UUID getWorldUuid() {
        return player.getLocation().getWorld().getUID();
    }

    @Override
    public boolean teleport(UUID worldUuid, double x, double y, double z, float yaw, float pitch) {
        var world = org.bukkit.Bukkit.getWorld(worldUuid);
        if (world == null) {
            return false;
        }
        var target = new org.bukkit.Location(world, x, y, z, yaw, pitch);
        return player.teleport(target);
    }

    // ── Inventory ──
    @Override
    public ItemStack[] getInventoryContents() {
        return player.getInventory().getContents();
    }

    @Override
    public ItemStack[] getArmorContents() {
        return player.getInventory().getArmorContents();
    }

    @Override
    public ItemStack getItemInOffHand() {
        return player.getInventory().getItemInOffHand();
    }

    @Override
    public void clearInventory() {
        player.getInventory().clear();
    }

    @Override
    public void setInventoryContents(ItemStack[] contents) {
        player.getInventory().setContents(contents);
    }

    @Override
    public void setArmorContents(ItemStack[] contents) {
        player.getInventory().setArmorContents(contents);
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        player.getInventory().setItem(slot, item);
    }

    @Override
    public void setItemInOffHand(ItemStack item) {
        player.getInventory().setItemInOffHand(item);
    }

    @Override
    public int getHeldItemSlot() {
        return player.getInventory().getHeldItemSlot();
    }

    @Override
    public void setHeldItemSlot(int slot) {
        player.getInventory().setHeldItemSlot(slot);
    }

    // ── Ender chest ──
    @Override
    public void clearEnderChest() {
        player.getEnderChest().clear();
    }

    @Override
    public void setEnderChestContents(ItemStack[] contents) {
        player.getEnderChest().setContents(contents);
    }

    @Override
    public void setEnderChestItem(int slot, ItemStack item) {
        player.getEnderChest().setItem(slot, item);
    }

    @Override
    public ItemStack[] getEnderChestContents() {
        return player.getEnderChest().getContents();
    }

    // ── Health ──
    @Override
    public double getHealth() {
        return player.getHealth();
    }

    @Override
    public void setHealth(double health) {
        player.setHealth(health);
    }

    @Override
    public double getAbsorptionAmount() {
        return player.getAbsorptionAmount();
    }

    @Override
    public void setAbsorptionAmount(double amount) {
        player.setAbsorptionAmount(amount);
    }

    @Override
    public double getMaxHealth() {
        var attr = player.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            double value = attr.getValue();
            if (java.lang.Double.isFinite(value) && value > 0) {
                return value;
            }
        }
        return 20.0;
    }

    // ── Hunger ──
    @Override
    public int getFoodLevel() {
        return player.getFoodLevel();
    }

    @Override
    public void setFoodLevel(int level) {
        player.setFoodLevel(level);
    }

    @Override
    public float getSaturation() {
        return player.getSaturation();
    }

    @Override
    public void setSaturation(float saturation) {
        player.setSaturation(saturation);
    }

    @Override
    public float getExhaustion() {
        return player.getExhaustion();
    }

    @Override
    public void setExhaustion(float exhaustion) {
        player.setExhaustion(exhaustion);
    }

    // ── Experience ──
    @Override
    public int getTotalExperience() {
        return player.getTotalExperience();
    }

    @Override
    public void setTotalExperience(int totalExperience) {
        player.setTotalExperience(totalExperience);
    }

    @Override
    public int getLevel() {
        return player.getLevel();
    }

    @Override
    public void setLevel(int level) {
        player.setLevel(level);
    }

    @Override
    public float getExp() {
        return player.getExp();
    }

    @Override
    public void setExp(float exp) {
        player.setExp(exp);
    }

    // ── Game mode & movement ──
    @Override
    public GameMode getGameMode() {
        return player.getGameMode();
    }

    @Override
    public void setGameMode(GameMode mode) {
        player.setGameMode(mode);
    }

    @Override
    public boolean getAllowFlight() {
        return player.getAllowFlight();
    }

    @Override
    public void setAllowFlight(boolean allowFlight) {
        player.setAllowFlight(allowFlight);
    }

    @Override
    public boolean isFlying() {
        return player.isFlying();
    }

    @Override
    public void setFlying(boolean flying) {
        player.setFlying(flying);
    }

    @Override
    public float getWalkSpeed() {
        return player.getWalkSpeed();
    }

    @Override
    public void setWalkSpeed(float walkSpeed) {
        player.setWalkSpeed(walkSpeed);
    }

    @Override
    public float getFlySpeed() {
        return player.getFlySpeed();
    }

    @Override
    public void setFlySpeed(float flySpeed) {
        player.setFlySpeed(flySpeed);
    }

    // ── Potion effects ──
    @Override
    public Collection<PotionEffect> getActivePotionEffects() {
        return player.getActivePotionEffects();
    }

    @Override
    public void clearPotionEffects() {
        player.getActivePotionEffects().forEach(e ->
                player.removePotionEffect(e.getType()));
    }

    @Override
    public void addPotionEffect(PotionEffect effect, boolean force) {
        player.addPotionEffect(effect, force);
    }

    // ── Environment ──
    @Override
    public int getFireTicks() {
        return player.getFireTicks();
    }

    @Override
    public void setFireTicks(int ticks) {
        player.setFireTicks(ticks);
    }

    @Override
    public int getFreezeTicks() {
        return player.getFreezeTicks();
    }

    @Override
    public void setFreezeTicks(int ticks) {
        player.setFreezeTicks(ticks);
    }

    @Override
    public float getFallDistance() {
        return player.getFallDistance();
    }

    @Override
    public void setFallDistance(float distance) {
        player.setFallDistance(distance);
    }
}
