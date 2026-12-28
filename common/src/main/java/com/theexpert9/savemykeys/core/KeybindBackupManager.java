package com.theexpert9.savemykeys.core;

import com.mojang.blaze3d.platform.InputConstants;
import com.theexpert9.savemykeys.Constants;
import com.theexpert9.savemykeys.platform.Services;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Manages timestamped {@code options.txt} backups, {@code options.txt.bak} sync,
 * and fast in-memory undo snapshots for Smart Auto-Resolve.
 */
public final class KeybindBackupManager {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final int MAX_BACKUPS = 10;

    private static Map<String, String> lastUndoSnapshot = null;

    private KeybindBackupManager() {
    }

    public static Path getOptionsFile() {
        return Services.PLATFORM.getGameDir().resolve("options.txt");
    }

    public static Path getQuickBackupFile() {
        return Services.PLATFORM.getGameDir().resolve("options.txt.bak");
    }

    public static Path getBackupDir() {
        return Services.PLATFORM.getGameDir().resolve("config").resolve(Constants.MOD_ID).resolve("backups");
    }

    public static void captureUndoSnapshot(Options options) {
        Map<String, String> snapshot = new HashMap<>(options.keyMappings.length);
        for (KeyMapping mapping : options.keyMappings) {
            snapshot.put(mapping.getName(), mapping.saveString());
        }
        lastUndoSnapshot = snapshot;
    }

    public static boolean canUndoOrRestore() {
        return lastUndoSnapshot != null || findLatestBackup().isPresent();
    }

    public static boolean hasUndoSnapshot() {
        return lastUndoSnapshot != null;
    }

    /**
     * Writes both a quick {@code options.txt.bak} beside {@code options.txt}
     * and a timestamped copy under {@code config/savemykeys/backups/}.
     */
    public static Optional<Path> createBackup() {
        Path optionsFile = getOptionsFile();
        if (!Files.exists(optionsFile)) {
            Constants.LOG.warn("options.txt not found at {}, skipping file backup.", optionsFile);
            return Optional.empty();
        }
        try {
            Path quickBackup = getQuickBackupFile();
            Files.copy(optionsFile, quickBackup, StandardCopyOption.REPLACE_EXISTING);

            Path backupDir = getBackupDir();
            Files.createDirectories(backupDir);
            String stamp = LocalDateTime.now().format(TIMESTAMP);
            Path versioned = backupDir.resolve("options-" + stamp + ".txt.bak");
            Files.copy(optionsFile, versioned, StandardCopyOption.REPLACE_EXISTING);
            pruneOldBackups(backupDir);

            Constants.LOG.info("Backed up options.txt to {}", versioned);
            return Optional.of(versioned);
        } catch (IOException e) {
            Constants.LOG.error("Failed to create options.txt backup", e);
            return Optional.empty();
        }
    }

    /**
     * Restores from the in-memory undo snapshot when available, otherwise falls back
     * to the newest backup file on disk.
     */
    public static Optional<String> undoOrRestore(Options options) {
        if (lastUndoSnapshot != null) {
            Map<String, String> snapshot = lastUndoSnapshot;
            lastUndoSnapshot = null;
            int restored = 0;
            for (KeyMapping mapping : options.keyMappings) {
                String saved = snapshot.get(mapping.getName());
                if (saved != null) {
                    InputConstants.Key key = InputConstants.getKey(saved);
                    mapping.setKey(key);
                    restored++;
                }
            }
            KeyMapping.resetMapping();
            options.save();
            return Optional.of("Reverted " + restored + " bindings");
        }

        Optional<Path> latest = findLatestBackup();
        if (latest.isEmpty()) {
            return Optional.empty();
        }
        try {
            Path source = latest.get();
            Files.copy(source, getOptionsFile(), StandardCopyOption.REPLACE_EXISTING);
            options.load();
            KeyMapping.resetMapping();
            Constants.LOG.info("Restored options.txt from {}", source);
            return Optional.of("Restored " + source.getFileName());
        } catch (IOException e) {
            Constants.LOG.error("Failed to restore options.txt backup", e);
            return Optional.empty();
        }
    }

    public static Optional<Path> findLatestBackup() {
        Path backupDir = getBackupDir();
        if (Files.isDirectory(backupDir)) {
            try (Stream<Path> stream = Files.list(backupDir)) {
                Optional<Path> newest = stream
                        .filter(p -> p.getFileName().toString().endsWith(".bak"))
                        .max(Comparator.comparing(p -> p.getFileName().toString()));
                if (newest.isPresent()) {
                    return newest;
                }
            } catch (IOException e) {
                Constants.LOG.warn("Could not list backup directory {}", backupDir, e);
            }
        }
        Path quick = getQuickBackupFile();
        return Files.exists(quick) ? Optional.of(quick) : Optional.empty();
    }

    private static void pruneOldBackups(Path backupDir) {
        try (Stream<Path> stream = Files.list(backupDir)) {
            List<Path> sorted = stream
                    .filter(p -> p.getFileName().toString().endsWith(".bak"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
            int toDelete = sorted.size() - MAX_BACKUPS;
            for (int i = 0; i < toDelete; i++) {
                Files.deleteIfExists(sorted.get(i));
            }
        } catch (IOException e) {
            Constants.LOG.warn("Could not prune old backups", e);
        }
    }
}
