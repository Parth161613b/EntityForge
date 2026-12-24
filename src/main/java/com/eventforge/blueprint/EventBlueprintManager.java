package com.eventforge.blueprint;

import com.eventforge.arena.service.ArenaManager;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.*;
import java.util.logging.Level;

public class EventBlueprintManager {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final EventBlueprintRegistry registry;
    private final EventBlueprintRepository repository;
    private final EventBlueprintValidator validator;
    private final ArenaManager arenaManager;

    public EventBlueprintManager(JavaPlugin plugin, EventForgeLogger logger,
                                 EventBlueprintRegistry registry,
                                 EventBlueprintRepository repository,
                                 EventBlueprintValidator validator,
                                 ArenaManager arenaManager) {
        this.plugin = plugin;
        this.logger = logger;
        this.registry = registry;
        this.repository = repository;
        this.validator = validator;
        this.arenaManager = arenaManager;
    }

    public boolean createBlueprint(String idStr, String displayName, String arenaId) {
        try {
            EventBlueprintId id = EventBlueprintId.of(idStr);
            if (registry.contains(id)) {
                logger.warning("Blueprint already exists: " + id);
                return false;
            }

            EventBlueprint blueprint = new EventBlueprint.Builder()
                    .id(id)
                    .displayName(displayName)
                    .arenaId(arenaId)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            EventValidationResult result = validator.validate(blueprint, registry.getAll());
            if (!result.isValid()) {
                logger.warning("Blueprint validation failed: " + result);
                return false;
            }

            boolean created = registry.register(blueprint);
            if (created) {
                repository.save(blueprint);
                logger.info("Created blueprint: " + id + " (" + displayName + ")");
            }
            return created;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid blueprint ID: " + idStr + " - " + ex.getMessage());
            return false;
        } catch (Exception ex) {
            logger.log(Level.SEVERE, "Failed to create blueprint: " + idStr, ex);
            return false;
        }
    }

    public boolean deleteBlueprint(String idStr) {
        try {
            EventBlueprintId id = EventBlueprintId.of(idStr);
            if (!registry.contains(id)) {
                logger.warning("Blueprint not found: " + id);
                return false;
            }

            boolean removed = registry.remove(id);
            if (removed) {
                try {
                    repository.delete(id);
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Failed to persist blueprint deletion: " + id, ex);
                }
                logger.info("Deleted blueprint: " + id);
            }
            return removed;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid blueprint ID: " + idStr);
            return false;
        }
    }

    public boolean setArena(EventBlueprintId id, String arenaId) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        Objects.requireNonNull(arenaId, "Arena ID cannot be null");

        EventBlueprint blueprint = registry.get(id);
        if (blueprint == null) {
            return false;
        }

        EventBlueprint updated = blueprint.toBuilder()
                .arenaId(arenaId)
                .updatedAt(Instant.now())
                .build();

        return saveBlueprint(updated);
    }

    public boolean setDisplayName(EventBlueprintId id, String displayName) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        Objects.requireNonNull(displayName, "Display name cannot be null");

        EventBlueprint blueprint = registry.get(id);
        if (blueprint == null) {
            return false;
        }

        EventBlueprint updated = blueprint.toBuilder()
                .displayName(displayName)
                .updatedAt(Instant.now())
                .build();

        return saveBlueprint(updated);
    }

    public EventValidationResult validateBlueprint(EventBlueprintId id) {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");

        EventBlueprint blueprint = registry.get(id);
        if (blueprint == null) {
            EventValidationResult result = new EventValidationResult();
            result.add(EventValidationIssue.Severity.ERROR,
                    "BLUEPRINT_NOT_FOUND", "Blueprint not found: " + id, "id");
            return result;
        }

        return validator.validate(blueprint, registry.getAll());
    }

    public List<EventBlueprint> getAllBlueprints() {
        return registry.getAll();
    }

    public EventBlueprint getBlueprint(EventBlueprintId id) {
        return registry.get(id);
    }

    public boolean containsBlueprint(EventBlueprintId id) {
        return registry.contains(id);
    }

    public void loadAll() {
        repository.loadAll();
        for (EventBlueprint blueprint : repository.getAllBlueprints()) {
            registry.register(blueprint);
        }
        logger.info("Loaded " + registry.size() + " blueprint(s)");
    }

    public boolean saveBlueprint(EventBlueprint blueprint) {
        try {
            repository.save(blueprint);
            registry.update(blueprint);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "[EventForge] Failed to save blueprint: " + blueprint.id(), ex);
            return false;
        }
    }
}