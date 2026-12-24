package com.eventforge.boss;

import java.util.Objects;

/**
 * Immutable boss attribute definition.
 * <p>
 * Maps a YAML attribute key (e.g. "attack-damage") to a numeric value.
 * Validation against the Paper {@link org.bukkit.attribute.Attribute} enum
 * is performed by the loader.
 */
public record BossAttribute(
        String attribute,
        double value
) {

    public BossAttribute {
        Objects.requireNonNull(attribute, "Attribute cannot be null");
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException("Attribute value must be finite: " + attribute + "=" + value);
        }
    }
}
