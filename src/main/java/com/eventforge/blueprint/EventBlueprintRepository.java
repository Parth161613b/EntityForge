package com.eventforge.blueprint;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;

/**
 * File-based blueprint repository.
 * <p>
 * Stores one YAML file per blueprint in plugins/EventForge/events/.
 */
public class EventBlueprintRepository implements AutoCloseable {

    private static final String BLUEPRINTS_DIR = "events";

    private final JavaPlugin plugin;
    private final Path blueprintsDir;
    private final EventBlueprintSerializer serializer;
    private final Map<EventBlueprintId, EventBlueprint> blueprints = new java.util.TreeMap<>();

    public EventBlueprintRepository(JavaPlugin plugin, EventBlueprintSerializer serializer) {
        this.plugin = plugin;
        this.serializer = serializer;
        this.blueprintsDir = plugin.getDataFolder().toPath().resolve(BLUEPRINTS_DIR);
    }

    public void loadAll() {
        blueprints.clear();
        try {
            Files.createDirectories(blueprintsDir);
        } catch (IOException ex) {
            plugin.getLogger().warning("[EventForge] Cannot create events directory: " + ex.getMessage());
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(blueprintsDir, "*.yml")) {
            for (Path file : stream) {
                try {
                    EventBlueprint blueprint = serializer.deserialize(file.toFile());
                    String fileId = file.getFileName().toString().replace(".yml", "");
                    if (!blueprint.id().value().equals(fileId)) {
                        plugin.getLogger().warning(
                                "[EventForge] Blueprint ID mismatch in " + file.getFileName()
                                        + ": file=" + fileId + ", content=" + blueprint.id()
                        );
                    }
                    if (blueprints.containsKey(blueprint.id())) {
                        plugin.getLogger().warning(
                                "[EventForge] Duplicate blueprint ID: " + blueprint.id()
                                        + " in " + file.getFileName()
                        );
                        continue;
                    }
                    blueprints.put(blueprint.id(), blueprint);
                    plugin.getLogger().info("[EventForge] Loaded blueprint: " + blueprint.id());
                } catch (Exception ex) {
                    plugin.getLogger().warning(
                            "[EventForge] Failed to load blueprint from " + file.getFileName()
                            + ": " + ex.getMessage()
                    );
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("[EventForge] Cannot read blueprints directory: " + ex.getMessage());
        }
    }

    public void save(EventBlueprint blueprint) throws IOException {
        Objects.requireNonNull(blueprint, "Blueprint cannot be null");
        Objects.requireNonNull(blueprint.id(), "Blueprint ID cannot be null");

        Files.createDirectories(blueprintsDir);

        Path targetFile = blueprintsDir.resolve(blueprint.id().value() + ".yml");

        if (Files.exists(targetFile)) {
            Path backupFile = blueprintsDir.resolve(blueprint.id().value() + ".yml.bak");
            try {
                Files.copy(targetFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                plugin.getLogger().warning(
                        "[EventForge] Cannot create backup for " + blueprint.id() + ": " + ex.getMessage()
                );
            }
        }

        Path tempFile = blueprintsDir.resolve(blueprint.id().value() + ".yml.tmp");
        try {
            serializer.serialize(blueprint, tempFile.toFile());
            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
            }
            throw ex;
        }

        blueprints.put(blueprint.id(), blueprint);
    }

    public void delete(EventBlueprintId id) throws IOException {
        Objects.requireNonNull(id, "Blueprint ID cannot be null");
        Path targetFile = blueprintsDir.resolve(id.value() + ".yml");
        if (Files.exists(targetFile)) {
            Files.delete(targetFile);
        }
        blueprints.remove(id);
    }

    public Collection<EventBlueprint> getAllBlueprints() {
        return Collections.unmodifiableCollection(new ArrayList<>(blueprints.values()));
    }

    public EventBlueprint getBlueprint(EventBlueprintId id) {
        return blueprints.get(id);
    }

    public boolean contains(EventBlueprintId id) {
        return blueprints.containsKey(id);
    }

    public int size() {
        return blueprints.size();
    }

    @Override
    public void close() {
        blueprints.clear();
    }
}