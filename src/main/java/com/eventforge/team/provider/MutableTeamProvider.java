package com.eventforge.team.provider;

import com.eventforge.team.Team;
import com.eventforge.team.TeamId;

import java.util.Optional;
import java.util.UUID;

/**
 * Interface for mutable team providers that support team creation,
 * modification, and deletion.
 * <p>
 * The built-in EventForge team provider implements this interface.
 * External providers should NOT implement this unless they explicitly
 * allow EventForge to edit their team database.
 */
public interface MutableTeamProvider extends TeamProvider {

    /**
     * Creates a new team.
     *
     * @return true if the team was created, false if it already exists
     */
    boolean createTeam(Team team);

    /**
     * Updates an existing team.
     *
     * @return true if the team was updated, false if not found
     */
    boolean updateTeam(Team team);

    /**
     * Deletes a team by ID.
     *
     * @return true if the team was deleted, false if not found
     */
    boolean deleteTeam(TeamId teamId);

    /**
     * Adds a player to a team.
     *
     * @return true if the player was added, false if already a member
     *         or if the player is in another exclusive team
     */
    boolean addMember(TeamId teamId, UUID playerUuid, String playerName);

    /**
     * Removes a player from a team.
     *
     * @return true if the player was removed, false if not a member
     */
    boolean removeMember(TeamId teamId, UUID playerUuid);
}