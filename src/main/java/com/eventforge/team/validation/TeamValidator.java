package com.eventforge.team.validation;

import com.eventforge.team.Team;
import com.eventforge.team.TeamId;

import java.util.List;
import java.util.UUID;

/**
 * Validates team definitions.
 */
public class TeamValidator {

    public TeamValidationResult validate(Team team, List<Team> existingTeams) {
        TeamValidationResult result = new TeamValidationResult();

        validateDefinition(team, result);
        validateMembership(team, result);
        validateUniqueness(team, existingTeams, result);

        return result;
    }

    private void validateDefinition(Team team, TeamValidationResult result) {
        if (team.id() == null) {
            result.add(TeamValidationIssue.Severity.ERROR, "INVALID_ID", "Team ID cannot be null", "id");
        }
        if (team.displayName() == null || team.displayName().trim().isEmpty()) {
            result.add(TeamValidationIssue.Severity.ERROR, "INVALID_DISPLAY_NAME", "Display name cannot be empty", "displayName");
        }
    }

    private void validateMembership(Team team, TeamValidationResult result) {
        if (team.memberUuids() == null) {
            result.add(TeamValidationIssue.Severity.WARNING, "NULL_MEMBERS", "Member set is null", "memberUuids");
        }
    }

    private void validateUniqueness(Team team, List<Team> existingTeams, TeamValidationResult result) {
        if (team.id() == null || existingTeams == null) return;

        for (Team existing : existingTeams) {
            if (!existing.id().equals(team.id())) continue;
            result.add(TeamValidationIssue.Severity.ERROR, "DUPLICATE_ID", "Duplicate team ID: " + team.id(), "id");
        }
    }

    public boolean isValid(Team team) {
        return validate(team, List.of()).isValid();
    }
}