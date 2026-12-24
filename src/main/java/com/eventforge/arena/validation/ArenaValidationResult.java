package com.eventforge.arena.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result of arena validation.
 * <p>
 * Contains a list of validation issues. An arena is considered valid
 * only if there are no ERROR-level issues.
 */
public class ArenaValidationResult {

    private final List<ArenaValidationIssue> issues = new ArrayList<>();

    public void add(ArenaValidationIssue issue) {
        issues.add(issue);
    }

    public void add(ArenaValidationIssue.Severity severity, String code, String message, String field) {
        issues.add(new ArenaValidationIssue(severity, code, message, field));
    }

    public boolean isValid() {
        return issues.stream().noneMatch(ArenaValidationIssue::isError);
    }

    public List<ArenaValidationIssue> getIssues() {
        return Collections.unmodifiableList(issues);
    }

    public List<ArenaValidationIssue> getErrors() {
        List<ArenaValidationIssue> errors = new ArrayList<>();
        for (ArenaValidationIssue issue : issues) {
            if (issue.isError()) {
                errors.add(issue);
            }
        }
        return Collections.unmodifiableList(errors);
    }

    public List<ArenaValidationIssue> getWarnings() {
        List<ArenaValidationIssue> warnings = new ArrayList<>();
        for (ArenaValidationIssue issue : issues) {
            if (issue.severity() == ArenaValidationIssue.Severity.WARNING) {
                warnings.add(issue);
            }
        }
        return Collections.unmodifiableList(warnings);
    }

    public int errorCount() {
        return getErrors().size();
    }

    public int warningCount() {
        return getWarnings().size();
    }

    @Override
    public String toString() {
        return "ArenaValidationResult{valid=" + isValid()
                + ", errors=" + errorCount()
                + ", warnings=" + warningCount() + "}";
    }
}