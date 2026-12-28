package com.theexpert9.savemykeys.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.theexpert9.savemykeys.Constants;
import com.theexpert9.savemykeys.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tracks client-side in-world key press frequencies and persists them to
 * {@code config/savemykeys/key_stats.json}.
 */
public final class KeyUsageStats {

    public enum FrequencyTier {
        NEVER("Never Pressed"),
        RARE("Extremely Rare"),
        MEDIUM("Medium Usage"),
        FREQUENT("Most Used");

        private final String displayName;

        FrequencyTier(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public record StatsSnapshot(
            Map<String, Long> counts,
            long totalPresses,
            long maxCount,
            long rareUpperThreshold,
            long mediumUpperThreshold,
            long firstTrackedEpochMs
    ) {
        public long getCount(InputConstants.Key key) {
            return counts.getOrDefault(key.getName(), 0L);
        }

        public double getSharePercent(InputConstants.Key key) {
            if (totalPresses <= 0L) {
                return 0.0;
            }
            return (getCount(key) * 100.0) / totalPresses;
        }

        public FrequencyTier getTier(InputConstants.Key key) {
            long count = getCount(key);
            if (count <= 0L) {
                return FrequencyTier.NEVER;
            }
            if (maxCount <= 0L) {
                return FrequencyTier.RARE;
            }
            if (count <= rareUpperThreshold) {
                return FrequencyTier.RARE;
            }
            if (count <= mediumUpperThreshold) {
                return FrequencyTier.MEDIUM;
            }
            return FrequencyTier.FREQUENT;
        }
    }

    private static final class PersistedData {
        int version = 1;
        long firstTrackedEpochMs = 0L;
        Map<String, Long> pressCounts = new HashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long AUTO_SAVE_INTERVAL_MS = 20_000L;

    private static final Map<String, Long> PRESS_COUNTS = new HashMap<>();
    private static long firstTrackedEpochMs = 0L;
    private static boolean loaded = false;
    private static boolean dirty = false;
    private static long lastSaveTimeMs = 0L;

    private KeyUsageStats() {
    }

    public static Path getStatsFile() {
        return Services.PLATFORM.getGameDir().resolve("config").resolve(Constants.MOD_ID).resolve("key_stats.json");
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = getStatsFile();
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            PersistedData data = GSON.fromJson(reader, PersistedData.class);
            if (data != null && data.pressCounts != null) {
                PRESS_COUNTS.clear();
                for (Map.Entry<String, Long> entry : data.pressCounts.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                        PRESS_COUNTS.put(entry.getKey(), entry.getValue());
                    }
                }
                firstTrackedEpochMs = data.firstTrackedEpochMs;
            }
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn("Could not read key usage stats from {}", file, e);
        }
    }

    public static synchronized void recordPress(InputConstants.Key key) {
        if (key == null || InputConstants.UNKNOWN.equals(key)) {
            return;
        }
        if (!loaded) {
            load();
        }
        if (firstTrackedEpochMs == 0L) {
            firstTrackedEpochMs = System.currentTimeMillis();
        }
        PRESS_COUNTS.merge(key.getName(), 1L, Long::sum);
        dirty = true;

        long now = System.currentTimeMillis();
        if (now - lastSaveTimeMs >= AUTO_SAVE_INTERVAL_MS) {
            saveInternal(now);
        }
    }

    public static synchronized void saveIfDirty() {
        if (!dirty) {
            return;
        }
        saveInternal(System.currentTimeMillis());
    }

    public static synchronized void reset() {
        PRESS_COUNTS.clear();
        firstTrackedEpochMs = 0L;
        dirty = true;
        saveInternal(System.currentTimeMillis());
    }

    public static synchronized StatsSnapshot snapshot() {
        if (!loaded) {
            load();
        }
        Map<String, Long> copy = new HashMap<>(PRESS_COUNTS);
        long total = 0L;
        long max = 0L;
        List<Long> activeCounts = new ArrayList<>(copy.size());

        for (long count : copy.values()) {
            if (count > 0L) {
                total += count;
                if (count > max) {
                    max = count;
                }
                activeCounts.add(count);
            }
        }

        long rareUpper = 0L;
        long mediumUpper = 0L;
        if (!activeCounts.isEmpty()) {
            Collections.sort(activeCounts);
            if (activeCounts.size() < 3) {
                // With very few distinct keys pressed, split proportionally by max count.
                rareUpper = Math.max(1L, Math.round(max * 0.25));
                mediumUpper = Math.max(rareUpper, Math.round(max * 0.65));
            } else {
                // Quantile split keeps Frequent / Medium / Rare balanced across any playtime length.
                int n = activeCounts.size();
                rareUpper = activeCounts.get(Math.min(n - 1, Math.max(0, (n - 1) / 3)));
                mediumUpper = activeCounts.get(Math.min(n - 1, Math.max(0, (2 * (n - 1)) / 3)));
                // Guard against flat distributions where rareUpper == mediumUpper == max.
                if (rareUpper == max && max > 1L) {
                    rareUpper = max - 1L;
                }
                if (mediumUpper == max && max > 1L) {
                    mediumUpper = max - 1L;
                }
            }
        }

        return new StatsSnapshot(
                Collections.unmodifiableMap(copy),
                total,
                max,
                rareUpper,
                mediumUpper,
                firstTrackedEpochMs
        );
    }

    public static String formatCompact(long count) {
        if (count < 1_000L) {
            return Long.toString(count);
        }
        if (count < 1_000_000L) {
            double k = count / 1_000.0;
            return k >= 100.0
                    ? String.format(Locale.ROOT, "%.0fk", k)
                    : String.format(Locale.ROOT, "%.1fk", k);
        }
        double m = count / 1_000_000.0;
        return m >= 100.0
                ? String.format(Locale.ROOT, "%.0fM", m)
                : String.format(Locale.ROOT, "%.1fM", m);
    }

    private static void saveInternal(long nowMs) {
        Path file = getStatsFile();
        try {
            Files.createDirectories(file.getParent());
            PersistedData data = new PersistedData();
            data.firstTrackedEpochMs = firstTrackedEpochMs;
            data.pressCounts = new HashMap<>(PRESS_COUNTS);
            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(data, writer);
            }
            dirty = false;
            lastSaveTimeMs = nowMs;
        } catch (IOException e) {
            Constants.LOG.warn("Could not save key usage stats to {}", file, e);
        }
    }
}
