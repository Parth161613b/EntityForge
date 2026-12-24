package com.eventforge.team;

import com.eventforge.team.provider.BuiltInTeamProvider;
import com.eventforge.team.provider.MutableTeamProvider;
import com.eventforge.team.provider.TeamProviderRegistry;
import com.eventforge.team.validation.TeamValidator;
import com.eventforge.team.validation.TeamValidationResult;
import com.eventforge.util.EventForgeLogger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.OfflinePlayer;

import java.time.Instant;
import java.util.*;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class TeamManager {

    private final JavaPlugin plugin;
    private final EventForgeLogger logger;
    private final TeamRepository repository;
    private final TeamValidator validator;
    private final TeamProviderRegistry providerRegistry;
    private final BuiltInTeamProvider builtInProvider;

    public TeamManager(JavaPlugin plugin, EventForgeLogger logger,
                       TeamRepository repository, TeamValidator validator,
                       TeamProviderRegistry providerRegistry) {
        this.plugin = plugin;
        this.logger = logger;
        this.repository = repository;
        this.validator = validator;
        this.providerRegistry = providerRegistry;

        this.builtInProvider = new BuiltInTeamProvider();
        providerRegistry.registerProvider(builtInProvider);
        providerRegistry.setActiveProvider("BUILTIN");
        providerRegistry.setProviderPriority(List.of("BUILTIN"));

        logger.info("Team manager initialized with built-in provider");
    }

    public boolean createTeam(String teamIdStr, String displayName) {
        try {
            TeamId id = TeamId.of(teamIdStr);
            if (repository.contains(id)) {
                logger.warning("Team already exists: " + id);
                return false;
            }

            Team team = new Team.Builder()
                    .id(id)
                    .displayName(displayName)
                    .createdAt(Instant.now())
                    .modifiedAt(Instant.now())
                    .build();

            TeamValidationResult result = validator.validate(team, new java.util.ArrayList<>(repository.getAllTeams()));
            if (!result.isValid()) {
                logger.warning("Team validation failed: " + result);
                return false;
            }

            boolean created = builtInProvider.createTeam(team);
            if (created) {
                repository.addTeam(team);
                repository.save(team);
                logger.info("Created team: " + id + " (" + displayName + ")");
            }
            return created;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid team ID: " + teamIdStr + " - " + ex.getMessage());
            return false;
        } catch (Exception ex) {
            logger.log(Level.SEVERE, "Failed to create team: " + teamIdStr, ex);
            return false;
        }
    }

    public boolean disbandTeam(String teamIdStr) {
        try {
            TeamId id = TeamId.of(teamIdStr);
            Team team = repository.getTeam(id);
            if (team == null) {
                logger.warning("Team not found: " + id);
                return false;
            }

            boolean deleted = builtInProvider.deleteTeam(id);
            if (deleted) {
                repository.removeTeam(id);
                try {
                    repository.saveAll();
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Failed to persist team deletion: " + id, ex);
                }
                logger.info("Disbanded team: " + id);
            }
            return deleted;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid team ID: " + teamIdStr);
            return false;
        }
    }

    public boolean addMember(String teamIdStr, UUID playerUuid, String playerName) {
        try {
            TeamId id = TeamId.of(teamIdStr);
            Team team = repository.getTeam(id);
            if (team == null) {
                logger.warning("Team not found: " + id);
                return false;
            }

            Optional<TeamId> currentTeam = findPlayerTeam(playerUuid);
            if (currentTeam.isPresent() && !currentTeam.get().equals(id)) {
                logger.warning("Player " + playerUuid + " is already in team " + currentTeam.get());
                return false;
            }

            boolean added = builtInProvider.addMember(id, playerUuid, playerName);
            if (added) {
                Team updated = team.toBuilder()
                        .addMember(playerUuid)
                        .modifiedAt(Instant.now())
                        .build();
                repository.addTeam(updated);
                try {
                    repository.save(updated);
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Failed to persist team member addition", ex);
                    return false;
                }
                logger.info("Added " + playerName + " to team " + id);
            }
            return added;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid team ID: " + teamIdStr);
            return false;
        }
    }

    public boolean removeMember(String teamIdStr, UUID playerUuid) {
        try {
            TeamId id = TeamId.of(teamIdStr);
            Team team = repository.getTeam(id);
            if (team == null) {
                logger.warning("Team not found: " + id);
                return false;
            }

            boolean removed = builtInProvider.removeMember(id, playerUuid);
            if (removed) {
                Team updated = team.toBuilder()
                        .removeMember(playerUuid)
                        .modifiedAt(Instant.now())
                        .build();
                repository.addTeam(updated);
                try {
                    repository.save(updated);
                } catch (Exception ex) {
                    logger.log(Level.SEVERE, "Failed to persist team member removal", ex);
                    return false;
                }
                logger.info("Removed player from team " + id);
            }
            return removed;
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid team ID: " + teamIdStr);
            return false;
        }
    }

    public Optional<TeamId> findPlayerTeam(UUID playerUuid) {
        return Optional.ofNullable(builtInProvider.findTeamOf(playerUuid)
                .map(snapshot -> snapshot.id())
                .orElse(null));
    }

    public Collection<Team> getAllTeams() {
        return repository.getAllTeams();
    }

    public Team getTeam(TeamId id) {
        return repository.getTeam(id);
    }

    public boolean containsTeam(TeamId id) {
        return repository.contains(id);
    }

    public TeamProviderRegistry getProviderRegistry() {
        return providerRegistry;
    }

    public MutableTeamProvider getBuiltInProvider() {
        return builtInProvider;
    }

    public void loadAll() {
        repository.loadAll();
        for (Team team : repository.getAllTeams()) {
            for (UUID uuid : team.memberUuids()) {
                builtInProvider.addMember(team.id(), uuid, null);
            }
        }
        logger.info("Loaded " + repository.size() + " team(s)");
    }

    public Optional<UUID> resolvePlayerUuid(String playerName) {
        java.util.Objects.requireNonNull(playerName, "Player name cannot be null");

        Player online = Bukkit.getPlayer(playerName);
        if (online != null && online.isOnline()) {
            return Optional.of(online.getUniqueId());
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(playerName);
        if (offline != null) {
            UUID uuid = offline.getUniqueId();
            if (uuid != null) {
                return Optional.of(uuid);
            }
        }

        return Optional.empty();
    }
}