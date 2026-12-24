package com.eventforge.team.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result of team validation.
 */
public class TeamValidationResult {

    private final List<TeamValidationIssue> issues = new ArrayList<>();

    public void add(TeamValidationIssue issue) {
        issues.add(issue);
    }

    public void add(TeamValidationIssue.Severity severity, String code, String message, String field) {
        issues.add(new TeamValidationIssue(severity, code, message, field));
    }

    public boolean isValid() {
        return issues.stream().noneMatch(TeamValidationIssue::isError);
    }

    public List<TeamValidationIssue> getIssues() {
        return Collections.unmodifiableList(issues);
    }

    public List<TeamValidationIssue> getErrors() {
        List<TeamValidationIssue> errors = new ArrayList<>();
        for (TeamValidationIssue issue : issues) {
            if (issue.isError()) errors.add(issue);
        }
        return Collections.unmodifiableList(errors);
    }

    public int errorCount() {
        return getErrors().size();
    }

    @Override
    public String toString() {
        return "TeamValidationResult{valid=" + isValid()
                + ", errors=" + errorCount() + "}";
    }
}