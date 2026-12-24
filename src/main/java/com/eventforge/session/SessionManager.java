package com.eventforge.session;

import com.eventforge.arena.ArenaId;
import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.teleport.ArenaTeleportService;
import com.eventforge.arena.location.StoredLocation;
import com.eventforge.arena.service.ArenaWorldResolver;
import com.eventforge.blueprint.EventBlueprint;
import com.eventforge.blueprint.EventBlueprintId;
import com.eventforge.blueprint.EventBlueprintManager;
import com.eventforge.blueprint.EventValidationResult;
import com.eventforge.team.TeamManager;
import com.eventforge.team.provider.TeamProviderRegistry;
import com.eventforge.util.EventForgeLogger;
import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.participant.snapshot.PlayerSnapshot;
import com.eventforge.participant.snapshot.PlayerSnapshotId;
import com.eventforge.participant.snapshot.PlayerSnapshotManager;
import com.eventforge.participant.snapshot.PlayerStateApplier;
import com.eventforge.participant.snapshot.SnapshotStatus;
import com.eventforge.participant.snapshot.BukkitPlayerStateAccess;
import com.eventforge.persistence.PendingRestorationsRepository;
import com.eventforge.blueprint.InventoryPolicy;
import com.eventforge.participant.snapshot.components.LocationSnapshot;
import com.eventforge.participant.snapshot.components.InventorySnapshot;
import com.eventforge.participant.snapshot.components.HealthSnapshot;
import com.eventforge.participant.snapshot.components.HungerSnapshot;
import com.eventforge.participant.snapshot.components.ExperienceSnapshot;
import com.eventforge.participant.snapshot.components.GameModeSnapshot;
import com.eventforge.participant.snapshot.components.PotionEffectsSnapshot;
import com.eventforge.participant.snapshot.components.EnvironmentSnapshot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;
import java.util.Objects;

public class SessionManager {

    private final EventForgeLogger logger;
    private final EventBlueprintManager blueprintManager;
    private final ArenaManager arenaManager;
    private final ArenaTeleportService teleportService;
    private final ArenaWorldResolver worldResolver;
    private final TeamManager teamManager;
    private final TeamProviderRegistry providerRegistry;
    private final ArenaLockManager arenaLockManager;
    private final PlayerSnapshotManager snapshotManager;
    private final PlayerRestorationService restorationService;
    private final SessionPreparationCoordinator preparationCoordinator;
    private final PlayerLookup playerLookup;
    private final ConfigProvider configProvider;
    private final PendingRestorationsRepository pendingRestorationsRepository;

    private final Map<SessionId, EventSession> sessions = new ConcurrentHashMap<>();
    private final SessionStateMachine stateMachine = new SessionStateMachine();

    public SessionManager(EventForgeLogger logger,
                          EventBlueprintManager blueprintManager,
                          ArenaManager arenaManager,
                          ArenaTeleportService teleportService,
                          ArenaWorldResolver worldResolver,
                          TeamManager teamManager,
                          TeamProviderRegistry providerRegistry,
                          ArenaLockManager arenaLockManager,
                          PlayerSnapshotManager snapshotManager,
                          PlayerRestorationService restorationService,
                          SessionPreparationCoordinator preparationCoordinator,
                          PlayerLookup playerLookup,
                          ConfigProvider configProvider,
                          PendingRestorationsRepository pendingRestorationsRepository) {
        this.logger = logger;
        this.blueprintManager = blueprintManager;
        this.arenaManager = arenaManager;
        this.teleportService = teleportService;
        this.worldResolver = worldResolver;
        this.teamManager = teamManager;
        this.providerRegistry = providerRegistry;
        this.arenaLockManager = arenaLockManager;
        this.snapshotManager = snapshotManager;
        this.restorationService = restorationService;
        this.preparationCoordinator = preparationCoordinator;
        this.playerLookup = playerLookup;
        this.configProvider = configProvider;
        this.pendingRestorationsRepository = pendingRestorationsRepository;
    }

    public CompletableFuture<EventSession> startSolo(EventBlueprintId blueprintId, ArenaId arenaId,
                                   UUID playerUuid, String playerName) {
        SessionCreationRequest request = new SessionCreationRequest(
                blueprintId, arenaId,
                SessionParticipantType.SOLO,
                playerName, playerUuid, playerName, null
        );
        return startSession(request);
    }

    public CompletableFuture<EventSession> startSession(SessionCreationRequest request) {
        EventBlueprint blueprint = blueprintManager.getBlueprint(request.blueprintId());
        if (blueprint == null) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Blueprint not found: " + request.blueprintId()));
        }

        EventValidationResult validation = blueprintManager.validateBlueprint(request.blueprintId());
        if (!validation.isValid()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Blueprint validation failed: " + validation));
        }

        com.eventforge.arena.Arena arena = arenaManager.getArena(request.arenaId());
        if (arena == null) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Arena not found: " + request.arenaId()));
        }

        int globalLimit = configProvider.getGlobalSessionLimit();
        int activeCount = (int) sessions.values().stream()
                .filter(EventSession::isActive)
                .count();
        if (activeCount >= globalLimit) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Global session limit reached: " + globalLimit));
        }

        if (!arenaLockManager.acquireLock(request.arenaId(), request.blueprintId())) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Arena is already locked: " + request.arenaId()));
        }

        SessionId sessionId = new SessionId(UUID.randomUUID());
        EventSession session = new EventSession(
                sessionId, request.blueprintId(), "1", request.arenaId()
        );

        List<UUID> participantUuids = resolveParticipants(request);
        if (participantUuids.isEmpty()) {
            arenaLockManager.releaseLock(request.arenaId());
            return CompletableFuture.failedFuture(
                    new IllegalStateException("No valid participants found"));
        }

        for (UUID uuid : participantUuids) {
            if (isPlayerInOtherSession(uuid, sessionId)) {
                arenaLockManager.releaseLock(request.arenaId());
                return CompletableFuture.failedFuture(
                        new IllegalStateException(
                                "Player is already in another session: " + uuid
                        ));
            }
        }

        Map<UUID, Player> onlinePlayers = new HashMap<>();
        for (UUID uuid : participantUuids) {
            Player player = playerLookup.getPlayer(uuid);
            String playerName = player != null ? player.getName() : uuid.toString();

            StoredLocation originalLoc = null;
            if (player != null && player.isOnline()) {
                originalLoc = new StoredLocation(
                        player.getLocation().getWorld().getUID(),
                        player.getLocation().getWorld().getName(),
                        player.getLocation().getX(),
                        player.getLocation().getY(),
                        player.getLocation().getZ(),
                        player.getLocation().getYaw(),
                        player.getLocation().getPitch()
                );
                onlinePlayers.put(uuid, player);
            }

            SessionParticipant participant = new SessionParticipant(
                    uuid, playerName,
                    request.participantType(),
                    request.teamId(),
                    originalLoc, null,
                    Instant.now(),
                    player != null && player.isOnline(),
                    false
            );
            session.addParticipant(participant);
        }

        if (request.isTeam()) {
            for (UUID uuid : participantUuids) {
                session.setTeamAssignment(uuid, request.teamId());
            }
        }

        stateMachine.requireValidTransition(SessionState.CREATED, SessionState.VALIDATING);
        session.setState(SessionState.VALIDATING);

        stateMachine.requireValidTransition(SessionState.VALIDATING, SessionState.PREPARING);
        session.setState(SessionState.PREPARING);

        final java.util.concurrent.atomic.AtomicReference<Map<UUID, PlayerSnapshotId>> snapshotIdsRef =
                new java.util.concurrent.atomic.AtomicReference<>();

        return captureAndPersistSnapshots(session, participantUuids, onlinePlayers)
                .thenCompose(snapshotIds -> {
                    snapshotIdsRef.set(snapshotIds);
                    return createRecoveryCommitments(sessionId, snapshotIds)
                            .thenCompose(ignored -> executePreparation(
                                    session, participantUuids, onlinePlayers, blueprint, arena, request, snapshotIds
                            ));
                })
                .thenApply(startedSession -> {
                    sessions.put(sessionId, startedSession);
                    logger.info("Session started: " + sessionId + " (" + participantUuids.size()
                            + " participants, arena=" + request.arenaId() + ")");
                    return startedSession;
                }).exceptionally(ex -> {
                    // Preparation failed: rollback teleports for any successfully teleported players,
                    // then mark recovery commitments based on per-player rollback outcome.
                    Map<UUID, PlayerStateApplier.RollbackOutcome> rollbackOutcomes = rollbackTeleports(session);
                    Map<UUID, PlayerSnapshotId> ids = snapshotIdsRef.get();
                    if (ids != null) {
                        for (Map.Entry<UUID, PlayerSnapshotId> entry : ids.entrySet()) {
                            UUID uuid = entry.getKey();
                            PlayerSnapshotId snapId = entry.getValue();
                            if (snapId == null) {
                                // Player never had a snapshot captured — nothing was modified,
                                // no restoration needed. Leave commitment untouched.
                                continue;
                            }
                            PlayerStateApplier.RollbackOutcome outcome =
                                    rollbackOutcomes.getOrDefault(uuid,
                                            PlayerStateApplier.RollbackOutcome.NOT_ATTEMPTED);
                            String targetStatus = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                                    ? "RESTORED" : "FAILED";
                            String failureCategory = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                                    ? null : "ROLLBACK_FAILED";
                            String failureDetails = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                                    ? null : "Compensating rollback failed during preparation cleanup";
                            boolean updated = pendingRestorationsRepository.updatePendingRestorationStatus(
                                    uuid, session.getId().value(), targetStatus, failureCategory, failureDetails);
                            if (!updated) {
                                logger.warning("Failed to update recovery commitment for player " + uuid
                                        + " in session " + session.getId() + " after rollback");
                            }
                        }
                    }
                    arenaLockManager.releaseLock(request.arenaId());
                    throw new CompletionException(
                            new IllegalStateException("Session preparation failed: "
                                    + (ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage()), ex));
                });
    }

    private List<UUID> resolveParticipants(SessionCreationRequest request) {
        List<UUID> uuids = new ArrayList<>();

        if (request.isSolo()) {
            uuids.add(request.targetUuid());
        } else if (request.isTeam()) {
            com.eventforge.team.TeamSnapshot snapshot =
                    providerRegistry.getActiveProvider().findTeam(request.targetId()).orElse(null);
            if (snapshot != null) {
                for (var member : snapshot.members()) {
                    uuids.add(member.uuid());
                }
            }
        }

        return uuids;
    }

    private StoredLocation resolveSpawnLocation(EventBlueprint blueprint,
                                                com.eventforge.arena.Arena arena,
                                                SessionCreationRequest request) {
        return arena.defaultSpawn()
                .orElse(arena.lobby().orElse(null));
    }

    /**
     * Captures and persists snapshots for all online participants.
     * All snapshots must be persisted before any participant is teleported.
     * Updates participants with their snapshot IDs.
     */
    private CompletableFuture<Map<UUID, PlayerSnapshotId>> captureAndPersistSnapshots(
            EventSession session,
            List<UUID> participantUuids,
            Map<UUID, Player> onlinePlayers) {

        List<CompletableFuture<PlayerSnapshot>> futures = new ArrayList<>();
        Map<UUID, CompletableFuture<PlayerSnapshot>> futureByUuid = new HashMap<>();

        for (UUID uuid : participantUuids) {
            Player player = onlinePlayers.get(uuid);
            if (player == null) {
                continue;
            }

            CompletableFuture<PlayerSnapshot> future =
                    snapshotManager.captureAndPersist(player, session.getId().value());
            futures.add(future);
            futureByUuid.put(uuid, future);
        }

        return CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0])
        ).thenApply(v -> {
            Map<UUID, PlayerSnapshotId> result = new HashMap<>();
            for (var entry : futureByUuid.entrySet()) {
                PlayerSnapshot snapshot = entry.getValue().getNow(null);
                if (snapshot != null) {
                    result.put(entry.getKey(), snapshot.id());
                    // Update participant with snapshot ID
                    SessionParticipant old = session.getParticipant(entry.getKey());
                    if (old != null) {
                        SessionParticipant updated = new SessionParticipant(
                                old.playerUuid(), old.playerName(),
                                old.type(), old.teamId(),
                                old.originalLocation(), old.eventLocation(),
                                old.snapshotTime(), old.online(), old.restored(),
                                snapshot.id()
                        );
                        session.addParticipant(updated);
                    }
                }
            }
            return result;
        });
    }

    /**
     * Creates durable recovery commitments for every participant whose state
     * will be modified during event preparation.
     * <p>
     * Called AFTER all snapshots are persisted but BEFORE any inventory policy
     * or teleport is applied. If commitment creation fails for any participant,
     * no player state is modified and preparation is aborted.
     *
     * @param sessionId   the session UUID
     * @param snapshotIds mapping of player UUID to snapshot ID
     * @return completable future that completes when all commitments are persisted
     */
    private CompletableFuture<Void> createRecoveryCommitments(
            SessionId sessionId, Map<UUID, PlayerSnapshotId> snapshotIds) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (Map.Entry<UUID, PlayerSnapshotId> entry : snapshotIds.entrySet()) {
            UUID playerUuid = entry.getKey();
            PlayerSnapshotId snapshotId = entry.getValue();
            futures.add(CompletableFuture.runAsync(() -> {
                pendingRestorationsRepository.createPendingRestoration(
                        playerUuid, sessionId.value(), snapshotId.value(), "PENDING"
                );
            }));
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    /**
     * Executes participant preparation: applies inventory policy and teleports.
     * Returns the session with state set to RUNNING on success.
     */
    private CompletableFuture<EventSession> executePreparation(
            EventSession session,
            List<UUID> participantUuids,
            Map<UUID, Player> onlinePlayers,
            EventBlueprint blueprint,
            com.eventforge.arena.Arena arena,
            SessionCreationRequest request,
            Map<UUID, PlayerSnapshotId> snapshotIds) {

        StoredLocation spawnLoc = resolveSpawnLocation(blueprint, arena, request);
        InventoryPolicy policy = blueprint.inventoryPolicy();

        List<UUID> failedPlayers = new ArrayList<>();

        for (UUID uuid : participantUuids) {
            Player player = onlinePlayers.get(uuid);
            if (player == null || !player.isOnline()) {
                failedPlayers.add(uuid);
                continue;
            }

            if (!player.getUniqueId().equals(uuid)) {
                failedPlayers.add(uuid);
                continue;
            }

            // Apply inventory policy
            applyInventoryPolicy(player, policy);

            // Teleport
            boolean teleported = teleportPlayer(player, spawnLoc, session);
            if (!teleported) {
                failedPlayers.add(uuid);
            }
        }

        if (!failedPlayers.isEmpty()) {
            // Rollback teleports for successfully teleported players,
            // then mark recovery commitments based on per-player rollback outcome.
            Map<UUID, PlayerStateApplier.RollbackOutcome> rollbackOutcomes = rollbackTeleports(session);
            for (Map.Entry<UUID, PlayerSnapshotId> entry : snapshotIds.entrySet()) {
                UUID uuid = entry.getKey();
                PlayerSnapshotId snapId = entry.getValue();
                if (snapId == null) {
                    continue;
                }
                PlayerStateApplier.RollbackOutcome outcome =
                        rollbackOutcomes.getOrDefault(uuid,
                                PlayerStateApplier.RollbackOutcome.NOT_ATTEMPTED);
                String targetStatus = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                        ? "RESTORED" : "FAILED";
                String failureCategory = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                        ? null : "ROLLBACK_FAILED";
                String failureDetails = (outcome == PlayerStateApplier.RollbackOutcome.SUCCEEDED)
                        ? null : "Compensating rollback failed during preparation cleanup";
                boolean updated = pendingRestorationsRepository.updatePendingRestorationStatus(
                        uuid, session.getId().value(), targetStatus, failureCategory, failureDetails);
                if (!updated) {
                    logger.warning("Failed to update recovery commitment for player " + uuid
                            + " in session " + session.getId() + " after rollback");
                }
            }
            return CompletableFuture.failedFuture(
                    new IllegalStateException(
                            "Teleport failed for " + failedPlayers.size() + " player(s)"
                    ));
        }

        stateMachine.requireValidTransition(SessionState.PREPARING, SessionState.RUNNING);
        session.setState(SessionState.RUNNING);
        session.setStartedAt(Instant.now());

        return CompletableFuture.completedFuture(session);
    }

    private void applyInventoryPolicy(Player player, InventoryPolicy policy) {
        if (policy == InventoryPolicy.PRESERVE) {
            return;
        }
        if (policy == InventoryPolicy.CLEAR) {
            PlayerInventory inv = player.getInventory();
            if (inv == null) return;
            inv.clear();
            inv.setItemInOffHand(null);
        }
    }

    private boolean teleportPlayer(Player player, StoredLocation location, EventSession session) {
        if (location == null) {
            return false;
        }

        var world = worldResolver.resolve(new com.eventforge.arena.location.WorldReference(
                location.worldUuid(), location.worldName()
        ));
        if (world == null) {
            return false;
        }

        org.bukkit.Location bukkitLoc = new org.bukkit.Location(
                world, location.x(), location.y(), location.z(),
                location.yaw(), location.pitch()
        );

        try {
            player.teleport(bukkitLoc);
            return true;
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Teleport failed for " + player.getName(), ex);
            return false;
        }
    }

    private Map<UUID, PlayerStateApplier.RollbackOutcome> rollbackTeleports(EventSession session) {
        PlayerStateApplier stateApplier = new PlayerStateApplier(null, logger);
        Map<UUID, PlayerStateApplier.RollbackOutcome> outcomes = new HashMap<>();
        for (var participant : session.getParticipants().values()) {
            UUID playerUuid = participant.playerUuid();
            Player player = playerLookup.getPlayer(playerUuid);
            if (player == null || !player.isOnline()) {
                outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.NOT_ATTEMPTED);
                continue;
            }
            PlayerSnapshotId snapshotId = participant.snapshotId();
            if (snapshotId == null || participant.originalLocation() == null) {
                var loc = participant.originalLocation();
                var world = worldResolver.resolve(
                        new com.eventforge.arena.location.WorldReference(
                                loc.worldUuid(), loc.worldName()
                        )
                );
                if (world != null) {
                    org.bukkit.Location bukkitLoc = new org.bukkit.Location(
                            world, loc.x(), loc.y(), loc.z(), loc.yaw(), loc.pitch()
                    );
                    try {
                        player.teleport(bukkitLoc);
                        outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.SUCCEEDED);
                    } catch (Exception ex) {
                        logger.warning("Rollback teleport failed for " + player.getName());
                        outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.FAILED);
                    }
                } else {
                    outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.FAILED);
                }
                continue;
            }
            PlayerSnapshot snapshot;
            try {
                snapshot = snapshotManager.loadSnapshot(snapshotId).join();
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Failed to load snapshot for rollback of " + player.getName(), ex);
                outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.FAILED);
                continue;
            }
            if (snapshot == null) {
                logger.warning("Snapshot payload not found for rollback of " + player.getName());
                outcomes.put(playerUuid, PlayerStateApplier.RollbackOutcome.FAILED);
                continue;
            }
            BukkitPlayerStateAccess access = new BukkitPlayerStateAccess(player);
            PlayerStateApplier.RollbackOutcome outcome = stateApplier.rollback(access, buildRollbackBaseline(snapshot));
            outcomes.put(playerUuid, outcome);
            if (outcome == PlayerStateApplier.RollbackOutcome.FAILED) {
                logger.severe("Full rollback failed for " + player.getName()
                        + " - player state may be inconsistent");
            }
        }
        return outcomes;
    }

    private PlayerStateApplier.RollbackBaseline buildRollbackBaseline(PlayerSnapshot snapshot) {
        InventorySnapshot inv = snapshot.inventory();
        ItemStack[] inventoryContents = new ItemStack[41];
        for (Map.Entry<Integer, byte[]> entry : inv.storageContents().entrySet()) {
            if (entry.getValue() != null && entry.getValue().length > 0) {
                int slot = entry.getKey();
                if (slot >= 0 && slot < 41) {
                    inventoryContents[slot] = InventorySnapshot.deserializeItemStack(entry.getValue());
                }
            }
        }
        ItemStack[] armorContents = new ItemStack[4];
        for (Map.Entry<Integer, byte[]> entry : inv.armorContents().entrySet()) {
            if (entry.getValue() != null && entry.getValue().length > 0) {
                int slot = entry.getKey();
                if (slot >= 0 && slot < 4) {
                    armorContents[slot] = InventorySnapshot.deserializeItemStack(entry.getValue());
                }
            }
        }
        ItemStack offhandItem = null;
        if (inv.offhand() != null && inv.offhand().length > 0) {
            offhandItem = InventorySnapshot.deserializeItemStack(inv.offhand());
        }
        ItemStack[] enderChestContents = null;
        if (inv.isEnderChestCaptured() && inv.getEnderChestContents() != null) {
            enderChestContents = new ItemStack[27];
            for (Map.Entry<Integer, byte[]> entry : inv.getEnderChestContents().entrySet()) {
                if (entry.getValue() != null && entry.getValue().length > 0) {
                    int slot = entry.getKey();
                    if (slot >= 0 && slot < 27) {
                        enderChestContents[slot] = InventorySnapshot.deserializeItemStack(entry.getValue());
                    }
                }
            }
        }
        LocationSnapshot locSnap = snapshot.location();
        org.bukkit.Location loc = new org.bukkit.Location(
                null, locSnap.x(), locSnap.y(), locSnap.z(), locSnap.yaw(), locSnap.pitch()
        );
        return new PlayerStateApplier.RollbackBaseline(
                snapshot.playerUuid(),
                loc,
                snapshot.gameMode().gameMode(),
                snapshot.gameMode().allowFlight(),
                snapshot.gameMode().flying(),
                snapshot.gameMode().walkSpeed(),
                snapshot.gameMode().flySpeed(),
                snapshot.health().health(),
                snapshot.health().absorption(),
                snapshot.hunger().foodLevel(),
                snapshot.hunger().saturation(),
                snapshot.hunger().exhaustion(),
                snapshot.experience().totalExperience(),
                snapshot.experience().level(),
                snapshot.experience().progress(),
                inventoryContents,
                armorContents,
                offhandItem,
                inv.selectedHotbarSlot(),
                enderChestContents,
                new ArrayList<>(),
                snapshot.environment().fireTicks(),
                snapshot.environment().freezeTicks(),
                snapshot.environment().fallDistance()
        );
    }

    private boolean isPlayerInOtherSession(UUID playerUuid, SessionId currentSessionId) {
        for (var session : sessions.values()) {
            if (session.getId().equals(currentSessionId)) continue;
            if (session.isActive() && session.hasParticipant(playerUuid)) {
                return true;
            }
        }
        return false;
    }

    public boolean cancelSession(SessionId sessionId, String reason) {
        EventSession session = sessions.get(sessionId);
        if (session == null) {
            return false;
        }

        if (!session.isActive() && !session.getState().equals(SessionState.PREPARING)) {
            return false;
        }

        stateMachine.requireValidTransition(session.getState(), SessionState.CANCELLED);
        session.setState(SessionState.CANCELLED);
        session.setCancellationReason(reason);

        // Initiate restoration for all participants
        List<UUID> participantUuids = new ArrayList<>(session.getParticipants().keySet());
        Map<UUID, PlayerSnapshotId> snapshotIds = new HashMap<>();
        for (UUID uuid : participantUuids) {
            SessionParticipant participant = session.getParticipant(uuid);
            if (participant != null && participant.hasSnapshot()) {
                snapshotIds.put(uuid, participant.snapshotId());
            }
        }

        if (!snapshotIds.isEmpty()) {
            for (UUID uuid : participantUuids) {
                PlayerSnapshotId snapId = snapshotIds.get(uuid);
                if (snapId != null) {
                    Player player = playerLookup.getPlayer(uuid);
                    if (player != null && player.isOnline()) {
                        restorationService.restorePlayer(uuid, snapId)
                                .exceptionally(ex -> {
                                    logger.log(Level.SEVERE,
                                            "Restoration failed during session cancellation for " + uuid, ex);
                                    return null;
                                });
                    } else {
                        pendingRestorationsRepository.createPendingRestoration(
                                uuid, session.getId().value(), snapId.value(), "PENDING"
                        );
                    }
                }
            }
        }

        arenaLockManager.releaseLock(session.getArenaId());

        logger.info("Session cancelled: " + sessionId + " (" + reason + ")");
        return true;
    }

    /**
     * Completes a session normally and initiates restoration for all participants.
     * Online participants are restored asynchronously; offline participants retain
     * durable pending restoration records.
     */
    public void completeSession(SessionId sessionId, String completionMessage) {
        finalizeSession(sessionId, SessionState.COMPLETING, SessionState.COMPLETED,
                completionMessage, null);
    }

    /**
     * Marks a session as failed and initiates restoration for all participants.
     */
    public void failSession(SessionId sessionId, String failureReason) {
        finalizeSession(sessionId, SessionState.COMPLETING, SessionState.FAILED,
                null, failureReason);
    }

    private void finalizeSession(SessionId sessionId,
                                 SessionState intermediate, SessionState terminal,
                                 String completionMessage, String failureReason) {
        EventSession session = sessions.get(sessionId);
        if (session == null) {
            return;
        }

        if (session.isTerminal()) {
            return;
        }

        stateMachine.requireValidTransition(session.getState(), intermediate);
        session.setState(intermediate);

        // Initiate restoration for all participants
        List<UUID> participantUuids = new ArrayList<>(session.getParticipants().keySet());
        Map<UUID, PlayerSnapshotId> snapshotIds = new HashMap<>();
        for (UUID uuid : participantUuids) {
            SessionParticipant participant = session.getParticipant(uuid);
            if (participant != null && participant.hasSnapshot()) {
                snapshotIds.put(uuid, participant.snapshotId());
            }
        }

        if (!snapshotIds.isEmpty()) {
            for (UUID uuid : participantUuids) {
                PlayerSnapshotId snapId = snapshotIds.get(uuid);
                if (snapId != null) {
                    Player player = playerLookup.getPlayer(uuid);
                    if (player != null && player.isOnline()) {
                        // Online player: restore asynchronously
                        restorationService.restorePlayer(uuid, snapId)
                                .exceptionally(ex -> {
                                    logger.log(Level.SEVERE,
                                            "Restoration failed during session finalization for " + uuid, ex);
                                    return null;
                                });
                    } else {
                        // Offline player: create durable pending restoration record
                        pendingRestorationsRepository.createPendingRestoration(
                                uuid, session.getId().value(), snapId.value(), "PENDING"
                        );
                    }
                }
            }
        }

        stateMachine.requireValidTransition(intermediate, terminal);
        session.setState(terminal);
        session.setCompletedAt(Instant.now());

        if (completionMessage != null) {
            session.setCompletionMessage(completionMessage);
        }
        if (failureReason != null) {
            session.setFailureReason(failureReason);
        }

        // Release arena lock after pending restoration records are durably stored
        arenaLockManager.releaseLock(session.getArenaId());

        logger.info("Session finalized: " + sessionId + " -> " + terminal
                + " (" + participantUuids.size() + " participants)");
    }

    public List<EventSession> getActiveSessions() {
        return sessions.values().stream()
                .filter(EventSession::isActive)
                .collect(Collectors.toList());
    }

    public EventSession getSession(SessionId id) {
        return sessions.get(id);
    }

    public boolean isPlayerInSession(UUID playerUuid) {
        return sessions.values().stream()
                .filter(EventSession::isActive)
                .anyMatch(s -> s.hasParticipant(playerUuid));
    }

    public EventSession getSessionForPlayer(UUID playerUuid) {
        return sessions.values().stream()
                .filter(EventSession::isActive)
                .filter(s -> s.hasParticipant(playerUuid))
                .findFirst()
                .orElse(null);
    }
}



