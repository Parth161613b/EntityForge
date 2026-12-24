package com.eventforge.arena.geometry;

import com.eventforge.arena.location.WorldReference;

import java.util.Objects;

/**
 * Immutable cuboid arena bounds.
 * <p>
 * Represents a rectangular region defined by two corner positions.
 * Coordinates are normalized so min <= max on each axis.
 * Volume is calculated safely using long arithmetic to avoid overflow.
 */
public class ArenaBounds {

    private final WorldReference world;
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;

    public ArenaBounds(WorldReference world,
                       int minX, int minY, int minZ,
                       int maxX, int maxY, int maxZ) {
        Objects.requireNonNull(world, "World reference cannot be null");
        // Normalize coordinates so min <= max
        this.world = world;
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);

        if (this.minX == this.maxX && this.minY == this.maxY && this.minZ == this.maxZ) {
            throw new IllegalArgumentException("Arena bounds must have non-zero volume");
        }
    }

    /**
     * Creates ArenaBounds from two positions, normalizing coordinates.
     */
    public static ArenaBounds of(WorldReference world,
                                 int x1, int y1, int z1,
                                 int x2, int y2, int z2) {
        return new ArenaBounds(world, x1, y1, z1, x2, y2, z2);
    }

    public WorldReference world() {
        return world;
    }

    public int minX() {
        return minX;
    }

    public int minY() {
        return minY;
    }

    public int minZ() {
        return minZ;
    }

    public int maxX() {
        return maxX;
    }

    public int maxY() {
        return maxY;
    }

    public int maxZ() {
        return maxZ;
    }

    /**
     * Returns the width of the bounds (inclusive).
     */
    public int width() {
        return maxX - minX + 1;
    }

    /**
     * Returns the height of the bounds (inclusive).
     */
    public int height() {
        return maxY - minY + 1;
    }

    /**
     * Returns the depth of the bounds (inclusive).
     */
    public int depth() {
        return maxZ - minZ + 1;
    }

    /**
     * Returns the volume of the bounds, calculated as long to avoid overflow.
     */
    public long volume() {
        return (long) width() * (long) height() * (long) depth();
    }

    /**
     * Checks whether this bounds intersects with another bounds in the same world.
     */
    public boolean intersects(ArenaBounds other) {
        if (!world.uuid().equals(other.world.uuid())) {
            return false;
        }
        return minX <= other.maxX && maxX >= other.minX
                && minY <= other.maxY && maxY >= other.minY
                && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    /**
     * Checks whether a block coordinate is contained within these bounds.
     */
    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    @Override
    public String toString() {
        return "ArenaBounds{world=" + world.name() + "(" + world.uuid() + ")"
                + ", min=(" + minX + "," + minY + "," + minZ + ")"
                + ", max=(" + maxX + "," + maxY + "," + maxZ + ")"
                + ", volume=" + volume() + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ArenaBounds that = (ArenaBounds) o;
        return minX == that.minX && minY == that.minY && minZ == that.minZ
                && maxX == that.maxX && maxY == that.maxY && maxZ == that.maxZ
                && Objects.equals(world, that.world);
    }

    @Override
    public int hashCode() {
        return Objects.hash(world, minX, minY, minZ, maxX, maxY, maxZ);
    }
}