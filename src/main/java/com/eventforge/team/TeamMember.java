package com.eventforge.team;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents a team member with their UUID and optional display name.
 * <p>
 * UUID is the authoritative identity. Name is retained for diagnostics
 * and display only.
 */
public record TeamMember(
        UUID uuid,
        String name
) {

    public TeamMember {
        Objects.requireNonNull(uuid, "Player UUID cannot be null");
    }

    /**
     * Returns the display name, falling back to the UUID string if null.
     */
    public String displayName() {
        return name != null ? name : uuid.toString();
    }

    @Override
    public String toString() {
        return displayName() + " (" + uuid + ")";
    }
}