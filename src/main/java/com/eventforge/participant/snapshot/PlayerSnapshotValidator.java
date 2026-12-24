package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.LocationSnapshot;
import com.eventforge.participant.snapshot.components.InventorySnapshot;
import com.eventforge.participant.snapshot.components.HealthSnapshot;
import com.eventforge.participant.snapshot.components.HungerSnapshot;
import com.eventforge.participant.snapshot.components.ExperienceSnapshot;

/**
 * Validates player snapshot data integrity.
 * <p>
 * Checks that all required fields are present, values are within valid
 * ranges, and the snapshot schema version is supported.
 */
public class PlayerSnapshotValidator {

    private static final int MAX_SCHEMA_VERSION = PlayerSnapshot.CURRENT_VERSION;

    /**
     * Validates a player snapshot.
     *
     * @param snapshot the snapshot to validate
     * @return validation result
     */
    public SnapshotValidationResult validate(PlayerSnapshot snapshot) {
        SnapshotValidationResult result = new SnapshotValidationResult();

        if (snapshot == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_SNAPSHOT", "Snapshot cannot be null", "snapshot");
            return result;
        }

        validateIdentity(snapshot, result);
        validateLocation(snapshot.location(), result);
        validateInventory(snapshot.inventory(), result);
        validateHealth(snapshot.health(), result);
        validateHunger(snapshot.hunger(), result);
        validateExperience(snapshot.experience(), result);
        validateVersion(snapshot, result);

        return result;
    }

    private void validateIdentity(PlayerSnapshot snapshot, SnapshotValidationResult result) {
        if (snapshot.id() == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_ID", "Snapshot ID cannot be null", "id");
        }
        if (snapshot.sessionId() == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_SESSION_ID", "Session UUID cannot be null", "sessionId");
        }
        if (snapshot.playerUuid() == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_PLAYER_UUID", "Player UUID cannot be null", "playerUuid");
        }
        if (snapshot.playerName() == null || snapshot.playerName().isBlank()) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_PLAYER_NAME", "Player name cannot be empty", "playerName");
        }
        if (snapshot.snapshotVersion() < 1 || snapshot.snapshotVersion() > MAX_SCHEMA_VERSION) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "INVALID_SCHEMA_VERSION", "Unsupported schema version: " + snapshot.snapshotVersion(), "snapshotVersion");
        }
    }

    private void validateLocation(LocationSnapshot location, SnapshotValidationResult result) {
        if (location == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_LOCATION", "Location cannot be null", "location");
            return;
        }
        if (!location.isWithinWorldBounds()) {
            result.add(SnapshotValidationIssue.Severity.WARNING,
                    "COORDINATES_OUT_OF_RANGE", "Location Y coordinate outside world bounds: " + location.y(), "location.y");
        }
    }

    private void validateInventory(InventorySnapshot inventory, SnapshotValidationResult result) {
        if (inventory == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_INVENTORY", "Inventory cannot be null", "inventory");
        }
    }

    private void validateHealth(HealthSnapshot health, SnapshotValidationResult result) {
        if (health == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_HEALTH", "Health cannot be null", "health");
        } else if (health.health() < 0) {
            result.add(SnapshotValidationIssue.Severity.WARNING,
                    "INVALID_HEALTH", "Health cannot be negative", "health");
        }
    }

    private void validateHunger(HungerSnapshot hunger, SnapshotValidationResult result) {
        if (hunger == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_HUNGER", "Hunger cannot be null", "hunger");
        }
    }

    private void validateExperience(ExperienceSnapshot experience, SnapshotValidationResult result) {
        if (experience == null) {
            result.add(SnapshotValidationIssue.Severity.ERROR,
                    "NULL_EXPERIENCE", "Experience cannot be null", "experience");
        }
    }

    private void validateVersion(PlayerSnapshot snapshot, SnapshotValidationResult result) {
        if (snapshot.snapshotVersion() != PlayerSnapshot.CURRENT_VERSION) {
            result.add(SnapshotValidationIssue.Severity.WARNING,
                    "SCHEMA_VERSION_MISMATCH",
                    "Snapshot schema version " + snapshot.snapshotVersion() + " differs from current " +
                            PlayerSnapshot.CURRENT_VERSION, "snapshotVersion");
        }
    }

    public static class SnapshotValidationIssue {
        public final Severity severity;
        public final String code;
        public final String message;
        public final String field;

        public SnapshotValidationIssue(Severity severity, String code, String message, String field) {
            this.severity = severity;
            this.code = code;
            this.message = message;
            this.field = field;
        }

        public enum Severity {
            ERROR, WARNING, INFO
        }

        public boolean isError() {
            return severity == Severity.ERROR;
        }

        @Override
        public String toString() {
            return "[" + severity + "] " + code + ": " + message
                    + (field != null ? " (field: " + field + ")" : "");
        }
    }

    public static class SnapshotValidationResult {
        private final java.util.List<SnapshotValidationIssue> issues = new java.util.ArrayList<>();

        public void add(SnapshotValidationIssue issue) {
            issues.add(issue);
        }

        public void add(SnapshotValidationIssue.Severity severity, String code, String message, String field) {
            issues.add(new SnapshotValidationIssue(severity, code, message, field));
        }

        public boolean isValid() {
            return issues.stream().noneMatch(SnapshotValidationIssue::isError);
        }

        public java.util.List<SnapshotValidationIssue> getIssues() {
            return java.util.Collections.unmodifiableList(issues);
        }

        public java.util.List<SnapshotValidationIssue> getErrors() {
            java.util.List<SnapshotValidationIssue> errors = new java.util.ArrayList<>();
            for (SnapshotValidationIssue issue : issues) {
                if (issue.isError()) errors.add(issue);
            }
            return java.util.Collections.unmodifiableList(errors);
        }

        public int errorCount() {
            return getErrors().size();
        }
    }
}