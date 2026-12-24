package com.eventforge.blueprint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result of blueprint validation.
 */
public class EventValidationResult {

    private final List<EventValidationIssue> issues = new ArrayList<>();

    public void add(EventValidationIssue issue) {
        issues.add(issue);
    }

    public void add(EventValidationIssue.Severity severity, String code, String message, String field) {
        issues.add(new EventValidationIssue(severity, code, message, field));
    }

    public boolean isValid() {
        return issues.stream().noneMatch(EventValidationIssue::isError);
    }

    public List<EventValidationIssue> getIssues() {
        return Collections.unmodifiableList(issues);
    }

    public List<EventValidationIssue> getErrors() {
        List<EventValidationIssue> errors = new ArrayList<>();
        for (EventValidationIssue issue : issues) {
            if (issue.isError()) {
                errors.add(issue);
            }
        }
        return Collections.unmodifiableList(errors);
    }

    public List<EventValidationIssue> getWarnings() {
        List<EventValidationIssue> warnings = new ArrayList<>();
        for (EventValidationIssue issue : issues) {
            if (issue.severity() == EventValidationIssue.Severity.WARNING) {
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
        return "EventValidationResult{valid=" + isValid()
                + ", errors=" + errorCount()
                + ", warnings=" + warningCount() + "}";
    }
}