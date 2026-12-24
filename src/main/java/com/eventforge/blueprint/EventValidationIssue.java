package com.eventforge.blueprint;

/**
 * Represents a single blueprint validation issue.
 */
public record EventValidationIssue(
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