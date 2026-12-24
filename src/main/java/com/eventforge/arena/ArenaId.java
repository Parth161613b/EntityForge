package com.eventforge.arena;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable, case-insensitive arena identifier.
 * <p>
 * Format: [a-z0-9_-]{1,32}
 * Normalized to lowercase on construction.
 */
public final class ArenaId {

    private static final int MAX_LENGTH = 32;
    private static final Pattern VALID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");

    private final String value;

    private ArenaId(String value) {
        this.value = value;
    }

    /**
     * Returns the normalized (lowercase) arena ID value.
     */
    public String value() {
        return value;
    }

    /**
     * Creates an ArenaId from a raw string, normalizing it.
     * Throws IllegalArgumentException if invalid.
     */
    public static ArenaId of(String value) {
        Objects.requireNonNull(value, "Arena ID cannot be null");
        String trimmed = value.trim();
        if (!VALID_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Invalid arena ID: '" + value + "'. Must match [a-z0-9_-]{1,32}"
            );
        }
        return new ArenaId(trimmed.toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        ArenaId arenaId = (ArenaId) obj;
        return value.equals(arenaId.value);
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