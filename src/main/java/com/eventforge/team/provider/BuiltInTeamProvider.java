package com.eventforge.team.provider;

import com.eventforge.team.Team;
import com.eventforge.team.TeamId;
import com.eventforge.team.TeamMember;
import com.eventforge.team.TeamSnapshot;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

/**
 * Built-in EventForge team provider.
 * <p>
 * Supports exclusive membership: a player can belong to only one
 * built-in team at a time. All mutations are atomic and validated
 * before committing.
 */
public class BuiltInTeamProvider implements MutableTeamProvider {

    private static final String PROVIDER_ID = "BUILTIN";
    private static final String PROVIDER_NAME = "EventForge Built-in Teams";

    private final Map<TeamId, Team> teams = new ConcurrentHashMap<>();
    private final Map<UUID, TeamId> playerToTeam = new ConcurrentHashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private volatile boolean available = true;

    @Override
    public String getProviderId() { return PROVIDER_ID; }

    @Override
    public String getProviderName() { return PROVIDER_NAME; }

    @Override
    public boolean isAvailable() { return available; }

    @Override
    public TeamProviderStatus getStatus() {
        return available ? TeamProviderStatus.AVAILABLE : TeamProviderStatus.UNAVAILABLE;
    }

    @Override
    public Optional<TeamSnapshot> findTeam(String teamId) {
        try {
            TeamId id = TeamId.of(teamId);
            lock.readLock().lock();
            try {
                Team team = teams.get(id);
                if (team == null) return Optional.empty();
                return Optional.of(team.toSnapshot(Collections.emptyMap()));
            } finally { lock.readLock().unlock(); }
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<TeamSnapshot> findTeamOf(UUID playerId) {
        java.util.Objects.requireNonNull(playerId, "Player UUID cannot be null");
        lock.readLock().lock();
        try {
            TeamId teamId = playerToTeam.get(playerId);
            if (teamId == null) return Optional.empty();
            Team team = teams.get(teamId);
            if (team == null) return Optional.empty();
            return Optional.of(team.toSnapshot(Collections.emptyMap()));
        } finally { lock.readLock().unlock(); }
    }

    @Override
    public Collection<TeamSnapshot> getTeams() {
        lock.readLock().lock();
        try {
            return teams.values().stream()
                    .map(t -> t.toSnapshot(Collections.emptyMap()))
                    .collect(Collectors.collectingAndThen(
                            java.util.stream.Collectors.toList(),
                            Collections::unmodifiableList
                    ));
        } finally { lock.readLock().unlock(); }
    }

    @Override
    public boolean createTeam(Team team) {
        java.util.Objects.requireNonNull(team, "Team cannot be null");
        lock.writeLock().lock();
        try {
            if (teams.containsKey(team.id())) return false;
            teams.put(team.id(), team);
            return true;
        } finally { lock.writeLock().unlock(); }
    }

    @Override
    public boolean updateTeam(Team team) {
        java.util.Objects.requireNonNull(team, "Team cannot be null");
        lock.writeLock().lock();
        try {
            if (!teams.containsKey(team.id())) return false;
            teams.put(team.id(), team);
            return true;
        } finally { lock.writeLock().unlock(); }
    }

    @Override
    public boolean deleteTeam(TeamId teamId) {
        java.util.Objects.requireNonNull(teamId, "Team ID cannot be null");
        lock.writeLock().lock();
        try {
            Team team = teams.remove(teamId);
            if (team == null) return false;
            team.memberUuids().forEach(playerToTeam::remove);
            return true;
        } finally { lock.writeLock().unlock(); }
    }

    @Override
    public boolean addMember(TeamId teamId, UUID playerUuid, String playerName) {
        java.util.Objects.requireNonNull(teamId, "Team ID cannot be null");
        java.util.Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        lock.writeLock().lock();
        try {
            Team team = teams.get(teamId);
            if (team == null) return false;

            TeamId currentTeam = playerToTeam.get(playerUuid);
            if (currentTeam != null && !currentTeam.equals(teamId)) return false;
            if (team.memberUuids().contains(playerUuid)) return false;

            Team updated = team.toBuilder()
                    .addMember(playerUuid)
                    .modifiedAt(Instant.now())
                    .build();
            teams.put(teamId, updated);
            playerToTeam.put(playerUuid, teamId);
            return true;
        } finally { lock.writeLock().unlock(); }
    }

    @Override
    public boolean removeMember(TeamId teamId, UUID playerUuid) {
        java.util.Objects.requireNonNull(teamId, "Team ID cannot be null");
        java.util.Objects.requireNonNull(playerUuid, "Player UUID cannot be null");
        lock.writeLock().lock();
        try {
            Team team = teams.get(teamId);
            if (team == null) return false;
            if (!team.memberUuids().contains(playerUuid)) return false;

            Team updated = team.toBuilder()
                    .removeMember(playerUuid)
                    .modifiedAt(Instant.now())
                    .build();
            teams.put(teamId, updated);
            playerToTeam.remove(playerUuid);
            return true;
        } finally { lock.writeLock().unlock(); }
    }

    public void setAvailable(boolean available) { this.available = available; }

    public int teamCount() {
        lock.readLock().lock();
        try { return teams.size(); }
        finally { lock.readLock().unlock(); }
    }
}