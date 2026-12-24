package com.eventforge.arena.validation;

/**
 * Represents a single arena validation issue.
 */
public record ArenaValidationIssue(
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