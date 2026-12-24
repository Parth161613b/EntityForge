package com.eventforge.arena.location;

import java.util.Objects;
import java.util.UUID;

/**
 * Reference to a Minecraft world by UUID.
 * <p>
 * World UUID is the authoritative identity. World name is stored for
 * diagnostics and administrator readability only.
 */
public record WorldReference(UUID uuid, String name) {

    public WorldReference {
        Objects.requireNonNull(uuid, "World UUID cannot be null");
        Objects.requireNonNull(name, "World name cannot be null");
    }

    @Override
    public String toString() {
        return name + " (" + uuid + ")";
    }
}