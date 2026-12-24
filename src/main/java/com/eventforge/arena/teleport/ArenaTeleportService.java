package com.eventforge.arena.teleport;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.service.ArenaWorldResolver;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.logging.Level;

public class ArenaTeleportService {

    private final JavaPlugin plugin;
    private final ArenaManager arenaManager;
    private final ArenaWorldResolver worldResolver;
    private final EventForgeLogger logger;
    private final TpAllConfirmationManager confirmationManager;
    private final boolean respectExemptPermission;

    public ArenaTeleportService(JavaPlugin plugin, ArenaManager arenaManager,
                                ArenaWorldResolver worldResolver, EventForgeLogger logger,
                                TpAllConfirmationManager confirmationManager,
                                boolean respectExemptPermission) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.worldResolver = worldResolver;
        this.logger = logger;
        this.confirmationManager = confirmationManager;
        this.respectExemptPermission = respectExemptPermission;
    }

    public TeleportResult teleportSelf(Player sender, ArenaId arenaId) {
        Objects.requireNonNull(sender, "Sender cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        Arena arena = arenaManager.getArena(arenaId);
        if (arena == null) {
            return TeleportResult.failed(sender.getUniqueId(), sender.getName(),
                    "Arena not found: " + arenaId);
        }

        Optional<StoredLocation> lobby = arena.lobby();
        if (lobby.isEmpty()) {
            return TeleportResult.failed(sender.getUniqueId(), sender.getName(),
                    "Arena has no lobby configured: " + arenaId);
        }

        return teleportToLocation(sender, lobby.get(), arenaId.value());
    }

    public TeleportResult teleportOther(Player target, ArenaId arenaId, Player issuer) {
        Objects.requireNonNull(target, "Target cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(issuer, "Issuer cannot be null");

        if (!target.isOnline()) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Player is not online: " + target.getName());
        }

        Arena arena = arenaManager.getArena(arenaId);
        if (arena == null) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena not found: " + arenaId);
        }

        Optional<StoredLocation> lobby = arena.lobby();
        if (lobby.isEmpty()) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena has no lobby configured: " + arenaId);
        }

        return teleportToLocation(target, lobby.get(), arenaId.value());
    }

    public TeleportResult teleportAll(Player issuer, ArenaId arenaId, boolean confirmed) {
        Objects.requireNonNull(issuer, "Issuer cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Arena arena = arenaManager.getArena(arenaId);
        if (arena == null) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena not found: " + arenaId);
        }
        Optional<StoredLocation> lobby = arena.lobby();
        if (lobby.isEmpty()) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena has no lobby configured: " + arenaId);
        }
        List<Player> eligible = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (respectExemptPermission && player.hasPermission("eventforge.teleport.exempt")) {
                continue;
            }
            eligible.add(player);
        }
        if (eligible.isEmpty()) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "No eligible players to teleport");
        }
        if (confirmationManager.isConfirmationRequired(eligible.size()) && !confirmed) {
            String token = confirmationManager.createConfirmation(
                    issuer.getUniqueId().toString(),
                    arenaId.value(),
                    collectTargetUuids(eligible)
            );
            return new TeleportResult(
                    issuer.getUniqueId(), issuer.getName(), false,
                    "CONFIRMATION_REQUIRED:" + token + ":" + eligible.size()
            );
        }
        int successCount = 0;
        int failedCount = 0;
        List<String> failures = new ArrayList<>();
        for (Player player : eligible) {
            TeleportResult result = teleportToLocation(player, lobby.get(), arenaId.value());
            if (result.success()) {
                successCount++;
            } else {
                failedCount++;
                failures.add(player.getName() + ": " + result.reason());
            }
        }
        String reason = String.format("Teleported %d/%d players to %s",
                successCount, eligible.size(), arenaId);
        if (failedCount > 0) {
            reason += ". Failures: " + String.join(", ", failures);
        }
        return new TeleportResult(issuer.getUniqueId(), issuer.getName(),
                failedCount == 0, reason);
    }

    public TeleportResult confirmTeleportAll(Player issuer, ArenaId arenaId, String token) {
        Objects.requireNonNull(issuer, "Issuer cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");
        Objects.requireNonNull(token, "Token cannot be null");
        Arena arena = arenaManager.getArena(arenaId);
        if (arena == null) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena not found: " + arenaId);
        }
        Optional<StoredLocation> lobby = arena.lobby();
        if (lobby.isEmpty()) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Arena has no lobby configured: " + arenaId);
        }
        TpAllConfirmationManager.PendingConfirmation confirmation =
                confirmationManager.consumeConfirmation(token, issuer.getUniqueId().toString(), arenaId.value());
        if (confirmation == null) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Invalid or expired confirmation token");
        }
        List<Player> currentEligible = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (respectExemptPermission && player.hasPermission("eventforge.teleport.exempt")) {
                continue;
            }
            currentEligible.add(player);
        }
        Set<String> currentUuids = collectTargetUuids(currentEligible);
        if (!confirmationManager.targetSetMatches(confirmation, currentUuids)) {
            return TeleportResult.failed(issuer.getUniqueId(), issuer.getName(),
                    "Target player set has changed. Please re-confirm.");
        }
        int successCount = 0;
        int failedCount = 0;
        List<String> failures = new ArrayList<>();
        for (Player player : currentEligible) {
            TeleportResult result = teleportToLocation(player, lobby.get(), arenaId.value());
            if (result.success()) {
                successCount++;
            } else {
                failedCount++;
                failures.add(player.getName() + ": " + result.reason());
            }
        }
        String reason = String.format("Teleported %d/%d players to %s",
                successCount, currentEligible.size(), arenaId);
        if (failedCount > 0) {
            reason += ". Failures: " + String.join(", ", failures);
        }
        return new TeleportResult(issuer.getUniqueId(), issuer.getName(),
                failedCount == 0, reason);
    }

    private TeleportResult teleportToLocation(Player player, StoredLocation location, String arenaId) {
        Objects.requireNonNull(player, "Player cannot be null");
        Objects.requireNonNull(location, "Location cannot be null");
        World world = worldResolver.resolve(new com.eventforge.arena.location.WorldReference(
                location.worldUuid(), location.worldName()
        ));
        if (world == null) {
            return TeleportResult.failed(player.getUniqueId(), player.getName(),
                    "World not loaded: " + location.worldName());
        }
        Location bukkitLocation = new Location(world, location.x(), location.y(), location.z(),
                location.yaw(), location.pitch());
        if (!Double.isFinite(location.x()) || !Double.isFinite(location.y()) || !Double.isFinite(location.z())) {
            return TeleportResult.failed(player.getUniqueId(), player.getName(),
                    "Invalid coordinates");
        }
        try {
            player.teleport(bukkitLocation);
            logger.fine("Teleported " + player.getName() + " to arena " + arenaId + " lobby");
            return TeleportResult.success(player.getUniqueId(), player.getName());
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Teleport failed for " + player.getName(), ex);
            return TeleportResult.failed(player.getUniqueId(), player.getName(),
                    "Teleport failed: " + ex.getMessage());
        }
    }

    private Set<String> collectTargetUuids(List<Player> players) {
        Set<String> uuids = new HashSet<>();
        for (Player player : players) {
            uuids.add(player.getUniqueId().toString());
        }
        return uuids;
    }

    public void cleanup() {
        confirmationManager.cleanupExpired();
    }
}