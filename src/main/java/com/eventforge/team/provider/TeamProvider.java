package com.eventforge.team.provider;

import com.eventforge.team.TeamSnapshot;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Interface for team providers that resolve team membership.
 * <p>
 * Providers are read-only by default. EventForge does not edit
 * external plugin team databases. External providers must use
 * documented APIs; no arbitrary reflection is performed.
 */
public interface TeamProvider {

    /**
     * Returns the unique provider identifier.
     */
    String getProviderId();

    /**
     * Returns whether this provider is currently available.
     */
    boolean isAvailable();

    /**
     * Returns the current status of this provider.
     */
    TeamProviderStatus getStatus();

    /**
     * Finds a team by its ID.
     *
     * @return the team snapshot if found, or empty
     */
    Optional<TeamSnapshot> findTeam(String teamId);

    /**
     * Finds the team that a player belongs to.
     *
     * @return the team snapshot if the player is in a team, or empty
     */
    Optional<TeamSnapshot> findTeamOf(UUID playerId);

    /**
     * Returns all teams known to this provider.
     */
    Collection<TeamSnapshot> getTeams();

    /**
     * Returns a human-readable name for this provider.
     */
    String getProviderName();
}