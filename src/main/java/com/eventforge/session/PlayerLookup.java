package com.eventforge.session;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Injectable lookup for Bukkit players.
 * <p>
 * Production wraps {@link org.bukkit.Bukkit#getPlayer(UUID)}.
 * Tests use a fake that returns controlled Player instances.
 */
@FunctionalInterface
public interface PlayerLookup {
    Player getPlayer(UUID uuid);
}