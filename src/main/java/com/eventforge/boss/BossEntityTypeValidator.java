package com.eventforge.boss;

import org.bukkit.entity.EntityType;

import java.util.Objects;

/**
 * Validates whether a given {@link EntityType} is suitable for use as an
 * EntityForge boss.
 * <p>
 * A valid boss type must:
 * <ul>
 *   <li>Have an available entity class</li>
 *   <li>Be a living entity</li>
 *   <li>Be spawnable through the supported Paper API</li>
 *   <li>Be assignable to {@link org.bukkit.entity.Mob}</li>
 * </ul>
 * <p>
 * This is the single source of truth for boss entity type validation.
 * {@link BossSpawner} still defensively verifies the type before spawning.
 */
public final class BossEntityTypeValidator {

    private BossEntityTypeValidator() {
        // Utility class — prevent instantiation
    }

    /**
     * Checks whether the given entity type is a valid boss type.
     *
     * @param entityType the entity type to validate
     * @return true if the type is a valid boss entity type
     */
    public static boolean isValidBossType(EntityType entityType) {
        Objects.requireNonNull(entityType, "EntityType cannot be null");

        // Must have an available entity class
        Class<?> entityClass = entityType.getEntityClass();
        if (entityClass == null) {
            return false;
        }

        // Must be a living entity
        if (!entityType.isAlive()) {
            return false;
        }

        // Must be spawnable through the supported Paper API
        if (!entityType.isSpawnable()) {
            return false;
        }

        // Must be compatible with Mob
        return org.bukkit.entity.Mob.class.isAssignableFrom(entityClass);
    }
}