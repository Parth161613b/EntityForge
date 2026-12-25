package com.eventforge.bootstrap;

import com.eventforge.arena.service.ArenaManager;
import com.eventforge.arena.teleport.ArenaTeleportService;
import com.eventforge.arena.persistence.ArenaRepository;
import com.eventforge.arena.persistence.ArenaSerializer;
import com.eventforge.arena.service.ArenaRegistry;
import com.eventforge.arena.service.ArenaWorldResolver;
import com.eventforge.arena.validation.ArenaValidator;
import com.eventforge.command.EventForgeCommand;
import com.eventforge.config.ConfigLoader;
import com.eventforge.config.PluginConfig;
import com.eventforge.core.ServiceRegistry;
import com.eventforge.team.TeamManager;
import com.eventforge.team.TeamRepository;
import com.eventforge.team.TeamSerializer;
import com.eventforge.team.validation.TeamValidator;
import com.eventforge.team.provider.TeamProviderRegistry;
import com.eventforge.util.EventForgeLogger;
import com.eventforge.blueprint.EventBlueprintManager;
import com.eventforge.blueprint.EventBlueprintRegistry;
import com.eventforge.blueprint.EventBlueprintRepository;
import com.eventforge.blueprint.EventBlueprintSerializer;
import com.eventforge.blueprint.EventBlueprintValidator;
import com.eventforge.session.SessionManager;
import com.eventforge.session.ArenaLockManager;
import com.eventforge.session.PlayerLookup;
import com.eventforge.session.ServerScheduler;
import com.eventforge.session.ConfigProvider;
import com.eventforge.session.SessionPreparationCoordinator;
import com.eventforge.persistence.DatabaseBackupManager;
import com.eventforge.persistence.DatabaseManager;
import com.eventforge.persistence.DatabaseExecutor;
import com.eventforge.persistence.DatabaseConfig;
import com.eventforge.persistence.PendingRestorationsRepository;
import com.eventforge.persistence.SQLiteSnapshotRepository;
import com.eventforge.participant.snapshot.PlayerRestorationService;
import com.eventforge.participant.snapshot.PlayerSnapshotCaptureService;
import com.eventforge.participant.snapshot.PlayerSnapshotSerializer;
import com.eventforge.participant.snapshot.PlayerSnapshotValidator;
import com.eventforge.participant.snapshot.PlayerSnapshotManager;
import com.eventforge.boss.BossConfigLoader;
import com.eventforge.boss.BossConfigRegistry;
import com.eventforge.boss.BossConfig;
import com.eventforge.boss.BossSpawner;
import com.eventforge.boss.BossManager;
import com.eventforge.boss.BossSummonSubCommand;
import com.eventforge.recovery.RecoveryCoordinator;
import com.eventforge.recovery.PlayerJoinRecoveryListener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.logging.Level;
import java.nio.file.Path;

/**
 * Main plugin class for EventForge.
 * <p>
 * Controls the plugin lifecycle: startup, configuration loading, service
 * initialization, command registration, and graceful shutdown.
 */
public class EventForgePlugin extends JavaPlugin {

    private ServiceRegistry serviceRegistry;
    private ConfigLoader configLoader;
    private PluginConfig pluginConfig;
    private EventForgeCommand commandManager;
    private EventForgeLogger logger;
    private ArenaManager arenaManager;
    private ArenaTeleportService teleportService;
    private ArenaRepository arenaRepository;
    private ArenaSerializer arenaSerializer;
    private ArenaRegistry arenaRegistry;
    private ArenaValidator arenaValidator;
    private ArenaWorldResolver arenaWorldResolver;
    private TeamManager teamManager;
    private TeamRepository teamRepository;
    private TeamSerializer teamSerializer;
    private TeamValidator teamValidator;
    private TeamProviderRegistry teamProviderRegistry;
    private EventBlueprintManager blueprintManager;
    private EventBlueprintRepository blueprintRepository;
    private EventBlueprintSerializer blueprintSerializer;
    private EventBlueprintValidator blueprintValidator;
    private EventBlueprintRegistry blueprintRegistry;
    private SessionManager sessionManager;
    private ArenaLockManager arenaLockManager;
    private DatabaseManager databaseManager;
    private DatabaseExecutor databaseExecutor;
    private DatabaseBackupManager databaseBackupManager;
    private PlayerSnapshotCaptureService snapshotCaptureService;
    private PlayerSnapshotSerializer snapshotSerializer;
    private PlayerSnapshotValidator snapshotValidator;
    private PlayerSnapshotManager snapshotManager;
    private PlayerRestorationService restorationService;
    private PendingRestorationsRepository pendingRestorationsRepository;
    private RecoveryCoordinator recoveryCoordinator;
    private BossConfigLoader bossConfigLoader;
    private BossConfigRegistry bossConfigRegistry;
    private BossSpawner bossSpawner;
    private BossManager bossManager;

    @Override
    public void onEnable() {
        logger = new EventForgeLogger(this);
        logger.info("=== EventForge starting ===");

        try {
            // 1. Initialize service registry
            serviceRegistry = new ServiceRegistry();
            logger.info("Service registry initialized");

            // 2. Load configuration
            configLoader = new ConfigLoader(this);
            pluginConfig = configLoader.load();
            logger.info("Configuration loaded");

            // 3. Initialize arena services
            arenaSerializer = new ArenaSerializer();
            arenaRepository = new ArenaRepository(this, arenaSerializer, null);
            arenaValidator = new ArenaValidator(1000000, true);
            arenaRegistry = new ArenaRegistry(arenaValidator);
            arenaWorldResolver = new ArenaWorldResolver(this);
            arenaManager = new ArenaManager(this, arenaRegistry, arenaRepository,
                    arenaValidator, arenaWorldResolver);

            // Load existing arenas from disk
            arenaManager.loadAll();
            logger.info("Arena services initialized");

            // 4. Initialize teleport service
            int tpallThreshold = pluginConfig.getArenaConfig() != null
                    ? ((Number) pluginConfig.getArenaConfig().getOrDefault("tpall-confirmation-threshold", 5)).intValue()
                    : 5;
            long tpallTimeout = 15;
            boolean respectExempt = true;
            var confirmationManager = new com.eventforge.arena.teleport.TpAllConfirmationManager(tpallThreshold, tpallTimeout);
            teleportService = new ArenaTeleportService(this, arenaManager, arenaWorldResolver,
                    logger, confirmationManager, respectExempt);
            logger.info("Teleport service initialized");

            // 5. Initialize team services
            teamSerializer = new TeamSerializer();
            teamRepository = new TeamRepository(this);
            teamValidator = new TeamValidator();
            teamProviderRegistry = new TeamProviderRegistry();
            teamManager = new TeamManager(this, logger, teamRepository, teamValidator, teamProviderRegistry);
            teamManager.loadAll();
            logger.info("Team services initialized");

            // 6. Initialize blueprint services
            blueprintSerializer = new EventBlueprintSerializer();
            blueprintRepository = new EventBlueprintRepository(this, blueprintSerializer);
            blueprintValidator = new EventBlueprintValidator(arenaManager, 1000);
            blueprintRegistry = new EventBlueprintRegistry();
            blueprintManager = new EventBlueprintManager(this, logger,
                    blueprintRegistry, blueprintRepository, blueprintValidator, arenaManager);
            blueprintManager.loadAll();
            logger.info("Blueprint services initialized");

            // 7. Initialize session services
            ConfigProvider configProvider = () -> getConfig().getInt("global-session-limit", 1);
            PlayerLookup playerLookup = uuid -> getServer().getPlayer(uuid);
            ServerScheduler scheduler = runnable -> getServer().getScheduler().runTask(this, runnable);
            var preparationCoordinator = new SessionPreparationCoordinator(
                    logger, snapshotManager, restorationService, playerLookup, scheduler
            );
            arenaLockManager = new ArenaLockManager(configProvider, arenaManager);
            logger.info("Session services initialized");

            // 8. Initialize database and snapshot services
            databaseManager = new DatabaseManager(this, DatabaseConfig.defaults(), logger);
            databaseManager.initialize();
            databaseExecutor = new DatabaseExecutor(this, logger, databaseManager);
            SQLiteSnapshotRepository snapshotRepository = new SQLiteSnapshotRepository(databaseManager);
            snapshotCaptureService = new PlayerSnapshotCaptureService();
            snapshotSerializer = new PlayerSnapshotSerializer();
            snapshotValidator = new PlayerSnapshotValidator();
            snapshotManager = new PlayerSnapshotManager(this, logger,
                    snapshotCaptureService, snapshotSerializer, snapshotValidator, snapshotRepository);
            logger.info("Database and snapshot services initialized");

            // Initialize player restoration service
            restorationService = new PlayerRestorationService(this, logger,
                    databaseExecutor, snapshotRepository, snapshotSerializer, snapshotValidator);
            logger.info("Player restoration service initialized");

            // Initialize pending restorations repository and session manager
            pendingRestorationsRepository = new PendingRestorationsRepository(databaseManager, logger);
            sessionManager = new SessionManager(logger,
                    blueprintManager, arenaManager, teleportService,
                    arenaWorldResolver, teamManager, teamProviderRegistry,
                    arenaLockManager,
                    snapshotManager, restorationService,
                    preparationCoordinator, playerLookup, configProvider,
                    pendingRestorationsRepository);
            logger.info("Session manager and pending restorations repository initialized");

            // Initialize recovery coordinator
            recoveryCoordinator = new RecoveryCoordinator(
                    pendingRestorationsRepository, restorationService, logger, this);
            logger.info("Recovery coordinator initialized");

            // Initialize boss configuration loader
            bossConfigLoader = new BossConfigLoader(this);
            bossConfigRegistry = new BossConfigRegistry();
            List<BossConfig> bossConfigs = bossConfigLoader.loadAll();
            for (BossConfig config : bossConfigs) {
                bossConfigRegistry.register(config);
            }
            logger.info("Boss configurations loaded: "
                    + bossConfigRegistry.enabledCount() + " enabled, "
                    + bossConfigRegistry.size() + " total");

            // Initialize boss spawner and manager
            bossSpawner = new BossSpawner(this, logger);
            bossManager = new BossManager(this, logger, bossSpawner);
            getServer().getPluginManager().registerEvents(bossManager, this);
            logger.info("Boss spawner and manager initialized");

            // Clean up stale managed entities from previous runs
            bossManager.cleanupStaleManagedEntities();

            // Startup recovery scan — reconcile abandoned RESTORING records,
            // then report unresolved recovery records.
            getServer().getScheduler().runTaskAsynchronously(this, () -> {
                try {
                    // First, reconcile abandoned RESTORING records back to PENDING
                    // so they can be retried on player reconnect or by admin commands.
                    if (recoveryCoordinator != null) {
                        recoveryCoordinator.reconcileStaleRestoringRecords();
                    }
                    // Then report current unresolved counts
                    int pending = pendingRestorationsRepository.findPendingRestorationsByStatus("PENDING").size();
                    int restoring = pendingRestorationsRepository.findPendingRestorationsByStatus("RESTORING").size();
                    if (pending > 0 || restoring > 0) {
                        logger.info("Startup recovery scan: " + pending + " PENDING, " + restoring + " RESTORING records found");
                    }
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Startup recovery scan failed", ex);
                }
            });


            // Initialize database backup manager
            Path backupDir = getDataFolder().toPath().resolve("backups");
            databaseBackupManager = new DatabaseBackupManager(
                    databaseManager, databaseExecutor, logger, backupDir, 5);
            logger.info("Database backup manager initialized");

            // 9. Register core services
            registerCoreServices();
            logger.info("Core services registered");

            // 7. Register commands
            commandManager = new EventForgeCommand(this, arenaManager, teleportService, teamManager, sessionManager, blueprintManager, bossConfigLoader, bossConfigRegistry);
            // Register recovery subcommand
            var recoveryCommand = new com.eventforge.command.recovery.RecoveryCommand(
                    commandManager, sessionManager, restorationService, logger, this);
            commandManager.getSubCommands().put("recovery", recoveryCommand);
            // Register summon root subcommand
            var summonCommand = new BossSummonSubCommand(
                    this, bossConfigRegistry, bossManager, logger);
            commandManager.getSubCommands().put("summon", summonCommand);
            getCommand("eventforge").setExecutor(commandManager);
            getCommand("eventforge").setTabCompleter(commandManager);
            logger.info("Commands registered (/eventforge, /ef)");

            // Register player join recovery listener
            getServer().getPluginManager().registerEvents(
                    new PlayerJoinRecoveryListener(recoveryCoordinator, logger, this, scheduler), this);
            logger.info("Player join recovery listener registered");

            logger.info("=== EventForge enabled ===");
        } catch (Exception ex) {
            logger.log(Level.SEVERE, "Failed to enable EventForge", ex);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        logger.info("=== EventForge shutting down ===");

        // Shutdown recovery coordinator
        if (recoveryCoordinator != null) {
            recoveryCoordinator.close();
            logger.info("Recovery coordinator shut down");
        }

        // Shutdown boss manager
        if (bossManager != null) {
            bossManager.close();
            logger.info("Boss manager shut down");
        }

        // Shutdown all services in reverse order
        if (databaseBackupManager != null) {
            databaseBackupManager.close();
            logger.info("Database backup manager closed");
        }
        if (snapshotManager != null) {
            snapshotManager.close();
            logger.info("Snapshot manager closed");
        }
        if (restorationService != null) {
            restorationService.close();
            logger.info("Player restoration service closed");
        }
        if (databaseExecutor != null) {
            databaseExecutor.close();
            logger.info("Database executor closed");
        }
        if (databaseManager != null) {
            databaseManager.close();
            logger.info("Database manager closed");
        }
        if (serviceRegistry != null) {
            serviceRegistry.shutdownAll();
            logger.info("All services shut down");
        }

        logger.info("=== EventForge disabled ===");
    }

    /**
     * Registers core services into the service registry.
     */
    private void registerCoreServices() {
        serviceRegistry.register(ConfigLoader.class, configLoader);
        serviceRegistry.register(PluginConfig.class, pluginConfig);
        serviceRegistry.register(EventForgeLogger.class, logger);
    }

    public ServiceRegistry getServiceRegistry() {
        return serviceRegistry;
    }

    public ConfigLoader getConfigLoader() {
        return configLoader;
    }

    public PluginConfig getPluginConfig() {
        return pluginConfig;
    }

    public EventForgeCommand getCommandManager() {
        return commandManager;
    }

    public EventForgeLogger getEventForgeLogger() {
        return logger;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public ArenaTeleportService getTeleportService() {
        return teleportService;
    }

    public ArenaRepository getArenaRepository() {
        return arenaRepository;
    }

    public ArenaSerializer getArenaSerializer() {
        return arenaSerializer;
    }

    public ArenaRegistry getArenaRegistry() {
        return arenaRegistry;
    }

    public ArenaValidator getArenaValidator() {
        return arenaValidator;
    }

    public ArenaWorldResolver getArenaWorldResolver() {
        return arenaWorldResolver;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public TeamRepository getTeamRepository() {
        return teamRepository;
    }

    public TeamSerializer getTeamSerializer() {
        return teamSerializer;
    }

    public TeamValidator getTeamValidator() {
        return teamValidator;
    }

    public TeamProviderRegistry getTeamProviderRegistry() {
        return teamProviderRegistry;
    }

    public EventBlueprintManager getBlueprintManager() {
        return blueprintManager;
    }

    public EventBlueprintRepository getBlueprintRepository() {
        return blueprintRepository;
    }

    public EventBlueprintSerializer getBlueprintSerializer() {
        return blueprintSerializer;
    }

    public EventBlueprintValidator getBlueprintValidator() {
        return blueprintValidator;
    }

    public EventBlueprintRegistry getBlueprintRegistry() {
        return blueprintRegistry;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public ArenaLockManager getArenaLockManager() {
        return arenaLockManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public DatabaseExecutor getDatabaseExecutor() {
        return databaseExecutor;
    }

    public PlayerSnapshotCaptureService getSnapshotCaptureService() {
        return snapshotCaptureService;
    }

    public PlayerSnapshotSerializer getSnapshotSerializer() {
        return snapshotSerializer;
    }

    public PlayerSnapshotValidator getSnapshotValidator() {
        return snapshotValidator;
    }

    public PlayerSnapshotManager getSnapshotManager() {
        return snapshotManager;
    }

    public PlayerRestorationService getRestorationService() {
        return restorationService;
    }

    public DatabaseBackupManager getDatabaseBackupManager() {
        return databaseBackupManager;
    }

    public BossConfigLoader getBossConfigLoader() {
        return bossConfigLoader;
    }

    public BossConfigRegistry getBossConfigRegistry() {
        return bossConfigRegistry;
    }

    public BossSpawner getBossSpawner() {
        return bossSpawner;
    }

    public BossManager getBossManager() {
        return bossManager;
    }
}