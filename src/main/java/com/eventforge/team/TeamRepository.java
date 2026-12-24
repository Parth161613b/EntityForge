package com.eventforge.team;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.logging.Level;

/**
 * File-based team repository.
 * <p>
 * Stores all teams in plugins/EventForge/teams.yml.
 */
public class TeamRepository implements AutoCloseable {

    private static final String TEAMS_FILE = "teams.yml";

    private final JavaPlugin plugin;
    private final Path dataFolder;
    private final Path teamsFile;
    private final Map<TeamId, Team> teams = new java.util.TreeMap<>();

    public TeamRepository(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dataFolder = plugin.getDataFolder().toPath();
        this.teamsFile = dataFolder.resolve(TEAMS_FILE);
    }

    public void loadAll() {
        teams.clear();
        try {
            Files.createDirectories(dataFolder);
        } catch (IOException ex) {
            plugin.getLogger().warning("[EventForge] Cannot create data folder: " + ex.getMessage());
            return;
        }

        if (!Files.exists(teamsFile)) {
            plugin.getLogger().info("[EventForge] No teams file found, starting with empty teams");
            return;
        }

        try {
            org.bukkit.configuration.file.YamlConfiguration config =
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(teamsFile.toFile());
            org.bukkit.configuration.ConfigurationSection teamsSection = config.getConfigurationSection("teams");
            if (teamsSection == null) {
                plugin.getLogger().warning("[EventForge] No 'teams' section in teams.yml");
                return;
            }

            for (String teamIdStr : teamsSection.getKeys(false)) {
                try {
                    TeamId teamId = TeamId.of(teamIdStr);
                    org.bukkit.configuration.ConfigurationSection teamSection = teamsSection.getConfigurationSection(teamIdStr);
                    if (teamSection == null) continue;

                    String displayName = teamSection.getString("display-name", teamIdStr);
                    String description = teamSection.getString("description", "");

                    Set<UUID> memberUuids = new HashSet<>();
                    List<?> membersList = teamSection.getList("members", Collections.emptyList());
                    for (Object obj : membersList) {
                        if (obj instanceof String uuidStr) {
                            try {
                                memberUuids.add(UUID.fromString(uuidStr.trim()));
                            } catch (IllegalArgumentException ex) {
                                // Skip invalid UUIDs
                            }
                        }
                    }

                    Instant createdAt = Instant.ofEpochMilli(teamSection.getLong("created-at", System.currentTimeMillis()));
                    Instant modifiedAt = Instant.ofEpochMilli(teamSection.getLong("modified-at", System.currentTimeMillis()));

                    Team team = new Team.Builder()
                            .id(teamId)
                            .displayName(displayName)
                            .description(description)
                            .memberUuids(memberUuids)
                            .createdAt(createdAt)
                            .modifiedAt(modifiedAt)
                            .build();

                    if (teams.containsKey(teamId)) {
                        plugin.getLogger().warning("[EventForge] Duplicate team ID: " + teamId);
                    } else {
                        teams.put(teamId, team);
                        plugin.getLogger().info("[EventForge] Loaded team: " + teamId);
                    }
                } catch (Exception ex) {
                    plugin.getLogger().warning("[EventForge] Failed to load team " + teamIdStr + ": " + ex.getMessage());
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("[EventForge] Failed to load teams: " + ex.getMessage());
        }
    }

    public void saveAll() throws IOException {
        Files.createDirectories(dataFolder);

        if (teams.isEmpty()) {
            if (Files.exists(teamsFile)) {
                Files.delete(teamsFile);
            }
            return;
        }

        if (Files.exists(teamsFile)) {
            Path backupFile = dataFolder.resolve("teams.yml.bak");
            try {
                Files.copy(teamsFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                plugin.getLogger().warning("[EventForge] Cannot create teams backup: " + ex.getMessage());
            }
        }

        org.bukkit.configuration.file.YamlConfiguration config = new org.bukkit.configuration.file.YamlConfiguration();
        config.set("schema-version", 1);

        org.bukkit.configuration.ConfigurationSection teamsSection = config.createSection("teams");
        for (Team team : teams.values()) {
            org.bukkit.configuration.ConfigurationSection teamSection = teamsSection.createSection(team.id().value());
            teamSection.set("display-name", team.displayName());
            teamSection.set("description", team.description());
            teamSection.set("created-at", team.createdAt().toEpochMilli());
            teamSection.set("modified-at", team.modifiedAt().toEpochMilli());

            List<String> members = new ArrayList<>(team.memberUuids().stream()
                    .map(UUID::toString)
                    .sorted()
                    .toList());
            teamSection.set("members", members);
        }

        Path tempFile = dataFolder.resolve(TEAMS_FILE + ".tmp");
        try {
            config.save(tempFile.toFile());
            Files.move(tempFile, teamsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
            throw ex;
        }
    }

    public void save(Team team) throws IOException {
        java.util.Objects.requireNonNull(team, "Team cannot be null");
        java.util.Objects.requireNonNull(team.id(), "Team ID cannot be null");

        Files.createDirectories(dataFolder);

        if (Files.exists(teamsFile)) {
            Path backupFile = dataFolder.resolve("teams.yml.bak");
            try {
                Files.copy(teamsFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                plugin.getLogger().warning("[EventForge] Cannot create teams backup: " + ex.getMessage());
            }
        }

        org.bukkit.configuration.file.YamlConfiguration config = new org.bukkit.configuration.file.YamlConfiguration();
        if (Files.exists(teamsFile)) {
            config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(teamsFile.toFile());
        }

        config.set("schema-version", 1);

        org.bukkit.configuration.ConfigurationSection teamsSection = config.createSection("teams");
        for (Team t : teams.values()) {
            org.bukkit.configuration.ConfigurationSection teamSection = teamsSection.createSection(t.id().value());
            teamSection.set("display-name", t.displayName());
            teamSection.set("description", t.description());
            teamSection.set("created-at", t.createdAt().toEpochMilli());
            teamSection.set("modified-at", t.modifiedAt().toEpochMilli());

            List<String> members = new ArrayList<>(t.memberUuids().stream()
                    .map(UUID::toString)
                    .sorted()
                    .toList());
            teamSection.set("members", members);
        }

        Path tempFile = dataFolder.resolve(TEAMS_FILE + ".tmp");
        try {
            config.save(tempFile.toFile());
            Files.move(tempFile, teamsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
            throw ex;
        }

        teams.put(team.id(), team);
    }

    public Collection<Team> getAllTeams() {
        return Collections.unmodifiableCollection(new ArrayList<>(teams.values()));
    }

    public Team getTeam(TeamId id) {
        return teams.get(id);
    }

    public boolean contains(TeamId id) {
        return teams.containsKey(id);
    }

    public int size() {
        return teams.size();
    }

    public void addTeam(Team team) {
        teams.put(team.id(), team);
    }

    public void removeTeam(TeamId id) {
        teams.remove(id);
    }

    @Override
    public void close() {
        teams.clear();
    }
}