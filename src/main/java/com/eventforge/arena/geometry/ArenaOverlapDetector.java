package com.eventforge.arena.geometry;

import com.eventforge.arena.Arena;

import java.util.*;

/**
 * Standalone arena overlap detector.
 * <p>
 * Two arena regions overlap when their world UUIDs match and their
 * X, Y, Z coordinate intervals intersect (inclusive block-coordinate
 * intersection).
 * <p>
 * This logic must be reused by the later Session/ArenaLock system so
 * that two physically overlapping arenas cannot run events simultaneously.
 */
public class ArenaOverlapDetector {

    /**
     * Finds all arenas that overlap with the given arena bounds.
     *
     * @param candidate the bounds to check
     * @param existing  list of existing arenas to check against
     * @return set of overlapping arena IDs
     */
    public Set<String> findOverlaps(ArenaBounds candidate, List<Arena> existing) {
        Set<String> overlaps = new HashSet<>();
        if (candidate == null || existing == null) {
            return overlaps;
        }
        for (Arena arena : existing) {
            if (arena.bounds() != null && candidate.intersects(arena.bounds())) {
                overlaps.add(arena.id().value());
            }
        }
        return overlaps;
    }

    /**
     * Checks whether the candidate bounds overlap with any existing arena.
     *
     * @return true if any overlap exists
     */
    public boolean hasOverlap(ArenaBounds candidate, List<Arena> existing) {
        return !findOverlaps(candidate, existing).isEmpty();
    }
}