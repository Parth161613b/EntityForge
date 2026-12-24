package com.eventforge.blueprint;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable, case-insensitive event blueprint identifier.
 * <p>
 * Format: [a-z0-9_-]{1,32}
 * Normalized to lowercase on construction.
 */
public final class EventBlueprintId {

    private static final Pattern VALID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");

    private final String value;

    private EventBlueprintId(String value) {
        this.value = value;
    }

    /**
     * Returns the normalized (lowercase) blueprint ID value.
     */
    public String value() {
        return value;
    }

    /**
     * Creates an EventBlueprintId from a raw string, normalizing it.
     * Throws IllegalArgumentException if invalid.
     */
    public static EventBlueprintId of(String value) {
        Objects.requireNonNull(value, "Event blueprint ID cannot be null");
        String trimmed = value.trim();
        if (!VALID_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Invalid event blueprint ID: '" + value + "'. Must match [a-z0-9_-]{1,32}"
            );
        }
        return new EventBlueprintId(trimmed.toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        EventBlueprintId other = (EventBlueprintId) obj;
        return value.equals(other.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}