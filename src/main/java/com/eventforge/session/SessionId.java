package com.eventforge.session;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable session identifier.
 */
public record SessionId(UUID value) {

    public SessionId {
        Objects.requireNonNull(value, "Session UUID cannot be null");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}