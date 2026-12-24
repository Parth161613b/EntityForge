package com.eventforge.blueprint;

import com.eventforge.arena.Arena;
import com.eventforge.arena.service.ArenaManager;

import java.util.List;

/**
 * Validates event blueprint definitions.
 * <p>
 * Validation is separated from execution. Checks identity, arena,
 * participants, team settings, execution values, and uniqueness.
 */
public class EventBlueprintValidator {

    private final ArenaManager arenaManager;
    private final int maxParticipantsLimit;

    public EventBlueprintValidator(ArenaManager arenaManager, int maxParticipantsLimit) {
        this.arenaManager = arenaManager;
        this.maxParticipantsLimit = maxParticipantsLimit;
    }

    public EventValidationResult validate(EventBlueprint blueprint, List<EventBlueprint> existing) {
        EventValidationResult result = new EventValidationResult();
        validateDefinition(blueprint, result);
        validateArena(blueprint, result);
        validateParticipants(blueprint, result);
        validateTeamSettings(blueprint, result);
        validateExecution(blueprint, result);
        validateUniqueness(blueprint, existing, result);
        return result;
    }

    private void validateDefinition(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.id() == null) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_ID", "Blueprint ID cannot be null", "id");
        }
        if (blueprint.displayName() == null || blueprint.displayName().trim().isEmpty()) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_DISPLAY_NAME", "Display name cannot be empty", "displayName");
        }
        if (blueprint.schemaVersion() < 1) {
            result.add(EventValidationIssue.Severity.WARNING,
                    "OLD_SCHEMA", "Schema version is outdated", "schemaVersion");
        }
    }

    private void validateArena(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.arenaId() == null || blueprint.arenaId().isBlank()) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "MISSING_ARENA", "Arena ID is required", "arena");
            return;
        }
        try {
            com.eventforge.arena.ArenaId.of(blueprint.arenaId());
            Arena arena = arenaManager.getArena(com.eventforge.arena.ArenaId.of(blueprint.arenaId()));
            if (arena == null) {
                result.add(EventValidationIssue.Severity.ERROR,
                        "ARENA_NOT_FOUND", "Referenced arena not found: " + blueprint.arenaId(), "arena");
                return;
            }
            if (arena.bounds() == null) {
                result.add(EventValidationIssue.Severity.WARNING,
                        "ARENA_NO_BOUNDS", "Arena has no boundaries defined", "arena");
            }
            if (!arena.hasLobby()) {
                result.add(EventValidationIssue.Severity.WARNING,
                        "ARENA_NO_LOBBY", "Arena has no lobby location", "arena");
            }
            if (!arena.hasDefaultSpawn()) {
                result.add(EventValidationIssue.Severity.INFO,
                        "ARENA_NO_DEFAULT_SPAWN", "Arena has no default spawn", "arena");
            }
        } catch (IllegalArgumentException ex) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_ARENA_ID", "Invalid arena ID: " + blueprint.arenaId(), "arena");
        }
    }

    private void validateParticipants(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.minParticipants() < 1) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_MIN_PARTICIPANTS", "Minimum participants must be at least 1", "participants.minimum");
        }
        if (blueprint.maxParticipants() < blueprint.minParticipants()) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_MAX_PARTICIPANTS", "Maximum must be >= minimum", "participants.maximum");
        }
        if (blueprint.maxParticipants() > maxParticipantsLimit) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "MAX_PARTICIPANTS_EXCEEDED", "Maximum exceeds global limit of " + maxParticipantsLimit,
                    "participants.maximum");
        }
        if (blueprint.allowedModes() == null || blueprint.allowedModes().isEmpty()) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "NO_PARTICIPANT_MODES", "At least one participant mode must be enabled", "participants.allowed-modes");
        }
    }

    private void validateTeamSettings(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.teamProviderId() == null || blueprint.teamProviderId().isBlank()) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "MISSING_TEAM_PROVIDER", "Team provider ID is required", "team.provider");
        }
        if (blueprint.teamSpawnPolicy() == null) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_TEAM_SPAWN_POLICY", "Team spawn policy is required", "team.spawn-policy");
        }
        validateInventoryPolicy(blueprint, result);
    }

    private void validateInventoryPolicy(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.inventoryPolicy() == null) {
            result.add(EventValidationIssue.Severity.WARNING,
                    "MISSING_INVENTORY_POLICY",
                    "Inventory policy is not set, defaulting to PRESERVE",
                    "inventory-policy");
        } else {
            try {
                InventoryPolicy.fromYamlKey(blueprint.inventoryPolicy().getYamlKey());
            } catch (IllegalArgumentException ex) {
                result.add(EventValidationIssue.Severity.ERROR,
                        "INVALID_INVENTORY_POLICY",
                        "Invalid inventory policy: " + blueprint.inventoryPolicy(),
                        "inventory-policy");
            }
        }
    }

    private void validateExecution(EventBlueprint blueprint, EventValidationResult result) {
        if (blueprint.countdownSeconds() < 0) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_COUNTDOWN", "Countdown must be non-negative", "execution.countdown-seconds");
        }
        if (blueprint.maxDurationSeconds() < 0) {
            result.add(EventValidationIssue.Severity.ERROR,
                    "INVALID_DURATION", "Max duration must be non-negative", "execution.max-duration-seconds");
        }
        if (blueprint.maxDurationSeconds() > 0 && blueprint.maxDurationSeconds() < 60) {
            result.add(EventValidationIssue.Severity.WARNING,
                    "SHORT_DURATION", "Max duration is less than 60 seconds", "execution.max-duration-seconds");
        }
    }

    private void validateUniqueness(EventBlueprint blueprint, List<EventBlueprint> existing, EventValidationResult result) {
        if (blueprint.id() == null || existing == null) {
            return;
        }
        for (EventBlueprint existingBlueprint : existing) {
            if (existingBlueprint.id().equals(blueprint.id())) {
                result.add(EventValidationIssue.Severity.ERROR,
                        "DUPLICATE_ID", "Duplicate blueprint ID: " + blueprint.id(), "id");
            }
        }
    }
}