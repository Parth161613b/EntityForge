package com.eventforge.arena.validation;

import com.eventforge.arena.Arena;
import com.eventforge.arena.geometry.ArenaBounds;
import com.eventforge.arena.location.ArenaLocationType;
import com.eventforge.arena.location.StoredLocation;

import java.util.List;

/**
 * Validates arena definitions.
 * <p>
 * Validation is separated into four categories:
 * <ol>
 *   <li>Definition validation - ID, display name, schema</li>
 *   <li>World availability - world exists and is loaded</li>
 *   <li>Location safety - coordinates are valid and safe</li>
 *   <li>Event-readiness - required fields for event execution</li>
 * </ol>
 * <p>
 * An arena can be saved as an unfinished definition but must not be
 * considered ready for event execution until required fields validate.
 */
public class ArenaValidator {

    private final int maxArenaVolume;
    private final boolean overlapValidationEnabled;

    public ArenaValidator(int maxArenaVolume, boolean overlapValidationEnabled) {
        this.maxArenaVolume = maxArenaVolume;
        this.overlapValidationEnabled = overlapValidationEnabled;
    }

    public ArenaValidationResult validate(Arena arena, List<Arena> existingArenas) {
        ArenaValidationResult result = new ArenaValidationResult();
        validateDefinition(arena, result);
        validateBounds(arena, result);
        validateLocations(arena, result);
        if (overlapValidationEnabled && arena.bounds() != null && existingArenas != null) {
            validateOverlap(arena, existingArenas, result);
        }
        return result;
    }

    private void validateDefinition(Arena arena, ArenaValidationResult result) {
        if (arena.id() == null) {
            result.add(ArenaValidationIssue.Severity.ERROR,
                    "INVALID_ID", "Arena ID cannot be null", "id");
        }
        if (arena.displayName() == null || arena.displayName().trim().isEmpty()) {
            result.add(ArenaValidationIssue.Severity.ERROR,
                    "INVALID_DISPLAY_NAME", "Display name cannot be empty", "displayName");
        }
        if (arena.schemaVersion() < 1) {
            result.add(ArenaValidationIssue.Severity.WARNING,
                    "OLD_SCHEMA", "Schema version is outdated", "schemaVersion");
        }
    }

    private void validateBounds(Arena arena, ArenaValidationResult result) {
        if (arena.bounds() == null) {
            result.add(ArenaValidationIssue.Severity.WARNING,
                    "MISSING_BOUNDS", "Arena boundaries are not defined", "bounds");
            return;
        }
        ArenaBounds bounds = arena.bounds();
        if (bounds.volume() > maxArenaVolume) {
            result.add(ArenaValidationIssue.Severity.ERROR,
                    "BOUNDS_TOO_LARGE",
                    "Arena volume " + bounds.volume() + " exceeds maximum " + maxArenaVolume,
                    "bounds");
        }
        if (bounds.width() < 1 || bounds.height() < 1 || bounds.depth() < 1) {
            result.add(ArenaValidationIssue.Severity.ERROR,
                    "INVALID_DIMENSIONS", "Arena bounds have invalid dimensions", "bounds");
        }
    }

    private void validateLocations(Arena arena, ArenaValidationResult result) {
        if (!arena.hasLobby()) {
            result.add(ArenaValidationIssue.Severity.WARNING,
                    "MISSING_LOBBY", "Lobby location is not configured", "locations.lobby");
        }
        if (!arena.hasDefaultSpawn()) {
            result.add(ArenaValidationIssue.Severity.INFO,
                    "MISSING_DEFAULT_SPAWN", "Default participant spawn is not configured", "locations.default-spawn");
        }
        for (var entry : arena.locations().entrySet()) {
            ArenaLocationType type = entry.getKey();
            StoredLocation loc = entry.getValue();
            if (!loc.isWithinWorldBounds()) {
                result.add(ArenaValidationIssue.Severity.WARNING,
                        "COORDINATES_OUT_OF_RANGE",
                        "Location '" + type.getYamlKey() + "' has Y coordinate outside world bounds",
                        "locations." + type.getYamlKey());
            }
        }
    }

    private void validateOverlap(Arena arena, List<Arena> existingArenas, ArenaValidationResult result) {
        for (Arena other : existingArenas) {
            if (other.id().equals(arena.id())) {
                continue;
            }
            if (other.bounds() != null && arena.bounds().intersects(other.bounds())) {
                result.add(ArenaValidationIssue.Severity.ERROR,
                        "ARENA_OVERLAP",
                        "Arena overlaps with existing arena: " + other.id(),
                        "bounds");
            }
        }
    }

    public boolean isEventReady(Arena arena) {
        if (arena.id() == null || arena.displayName() == null || arena.world() == null) {
            return false;
        }
        if (arena.bounds() == null) {
            return false;
        }
        if (!arena.hasLobby()) {
            return false;
        }
        if (!arena.hasDefaultSpawn()) {
            return false;
        }
        return true;
    }
}