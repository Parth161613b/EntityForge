package com.eventforge.boss;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable, case-insensitive boss identifier.
 * <p>
 * Format: [a-z0-9_-]{1,32}
 * Normalized to lowercase on construction.
 */
public final class BossId {

    private static final int MAX_LENGTH = 32;
    private static final Pattern VALID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");

    private final String value;

    private BossId(String value) {
        this.value = value;
    }

    /**
     * Returns the normalized (lowercase) boss ID value.
     */
    public String value() {
        return value;
    }

    /**
     * Creates a BossId from a raw string, normalizing it.
     * Throws IllegalArgumentException if invalid.
     */
    public static BossId of(String value) {
        Objects.requireNonNull(value, "Boss ID cannot be null");
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (!VALID_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    "Invalid boss ID: '" + value + "'. Must match [a-z0-9_-]{1,32}"
            );
        }
        return new BossId(trimmed);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        BossId bossId = (BossId) obj;
        return value.equals(bossId.value);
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
