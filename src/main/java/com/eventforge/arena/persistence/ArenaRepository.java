package com.eventforge.arena.persistence;

import com.eventforge.arena.Arena;
import com.eventforge.arena.ArenaId;
import com.eventforge.arena.validation.ArenaValidator;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;

/**
 * File-based arena repository.
 * <p>
 * Stores one YAML file per arena in plugins/EventForge/arenas/.
 * <p>
 * Persistence requirements:
 * <ul>
 *   <li>Load all arena files on startup</li>
 *   <li>Validate file identifiers against contents</li>
 *   <li>Prevent duplicate identifiers</li>
 *   <li>Reject malformed arena data without disabling the plugin</li>
 *   <li>Save through temporary files with atomic replacement</li>
 *   <li>Keep backups when modifying existing arena definitions</li>
 * </ul>
 */
public class ArenaRepository implements AutoCloseable {

    private static final String ARENAS_DIR = "arenas";
    private static final String BACKUP_DIR = "arenas-backup";

    private final JavaPlugin plugin;
    private final Path arenasDir;
    private final Path backupDir;
    private final ArenaSerializer serializer;
    private final ArenaValidator validator;
    private final Map<ArenaId, Arena> arenas = new java.util.TreeMap<>();

    public ArenaRepository(JavaPlugin plugin, ArenaSerializer serializer, ArenaValidator validator) {
        this.plugin = plugin;
        this.serializer = serializer;
        this.validator = validator;
        this.arenasDir = plugin.getDataFolder().toPath().resolve(ARENAS_DIR);
        this.backupDir = plugin.getDataFolder().toPath().resolve(BACKUP_DIR);
    }

    public void loadAll() {
        arenas.clear();
        try {
            Files.createDirectories(arenasDir);
            Files.createDirectories(backupDir);
        } catch (IOException ex) {
            plugin.getLogger().warning("[EventForge] Cannot create arenas directory: " + ex.getMessage());
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(arenasDir, "*.yml")) {
            for (Path file : stream) {
                try {
                    Arena arena = serializer.deserialize(file.toFile());
                    String fileId = file.getFileName().toString().replace(".yml", "");
                    if (!arena.id().value().equals(fileId)) {
                        plugin.getLogger().warning(
                                "[EventForge] Arena ID mismatch in " + file.getFileName()
                                        + ": file=" + fileId + ", content=" + arena.id()
                        );
                    }
                    if (arenas.containsKey(arena.id())) {
                        plugin.getLogger().warning(
                                "[EventForge] Duplicate arena ID: " + arena.id()
                                        + " in " + file.getFileName()
                        );
                        continue;
                    }
                    arenas.put(arena.id(), arena);
                    plugin.getLogger().info("[EventForge] Loaded arena: " + arena.id());
                } catch (Exception ex) {
                    plugin.getLogger().warning(
                            "[EventForge] Failed to load arena from " + file.getFileName()
                            + ": " + ex.getMessage()
                    );
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("[EventForge] Cannot read arenas directory: " + ex.getMessage());
        }
    }

    public void save(Arena arena) throws IOException {
        java.util.Objects.requireNonNull(arena, "Arena cannot be null");
        java.util.Objects.requireNonNull(arena.id(), "Arena ID cannot be null");

        Files.createDirectories(arenasDir);
        Files.createDirectories(backupDir);

        Path targetFile = arenasDir.resolve(arena.id().value() + ".yml");

        if (Files.exists(targetFile)) {
            Path backupFile = backupDir.resolve(arena.id().value() + ".yml.bak");
            try {
                Files.copy(targetFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                plugin.getLogger().warning(
                        "[EventForge] Cannot create backup for " + arena.id() + ": " + ex.getMessage()
                );
            }
        }

        Path tempFile = arenasDir.resolve(arena.id().value() + ".yml.tmp");
        try {
            serializer.serialize(arena, tempFile.toFile());
            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
            }
            throw ex;
        }

        arenas.put(arena.id(), arena);
    }

    public void delete(ArenaId id) throws IOException {
        java.util.Objects.requireNonNull(id, "Arena ID cannot be null");
        Path targetFile = arenasDir.resolve(id.value() + ".yml");
        if (Files.exists(targetFile)) {
            Files.delete(targetFile);
        }
        arenas.remove(id);
    }

    public Collection<Arena> getAllArenas() {
        return Collections.unmodifiableCollection(new ArrayList<>(arenas.values()));
    }

    public Arena getArena(ArenaId id) {
        return arenas.get(id);
    }

    public boolean contains(ArenaId id) {
        return arenas.containsKey(id);
    }

    public int size() {
        return arenas.size();
    }

    @Override
    public void close() {
        arenas.clear();
    }
}