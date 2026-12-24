package com.eventforge.team.validation;

/**
 * Represents a single team validation issue.
 */
public record TeamValidationIssue(
        Severity severity,
        String code,
        String message,
        String field
) {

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