package com.theexpert9.savemykeys.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates safe, non-destructive keybind reassignment suggestions for conflicting mod bindings.
 * Never mutates core vanilla bindings or protected keys.
 */
public final class SmartAutoResolver {

    public record RebindSuggestion(
            KeyMapping mapping,
            String modName,
            String actionName,
            InputConstants.Key fromKey,
            InputConstants.Key toKey
    ) {
    }

    private static final int[] CANDIDATE_KEY_CODES = {
            // Ergonomic free letter keys
            InputConstants.KEY_J, InputConstants.KEY_K, InputConstants.KEY_L,
            InputConstants.KEY_H, InputConstants.KEY_N, InputConstants.KEY_Y,
            InputConstants.KEY_U, InputConstants.KEY_I, InputConstants.KEY_O,
            InputConstants.KEY_P, InputConstants.KEY_V, InputConstants.KEY_X,
            InputConstants.KEY_Z, InputConstants.KEY_B, InputConstants.KEY_G,
            InputConstants.KEY_F, InputConstants.KEY_R, InputConstants.KEY_C,
            InputConstants.KEY_M, InputConstants.KEY_T,
            // Punctuation & brackets
            InputConstants.KEY_MINUS, InputConstants.KEY_EQUALS,
            InputConstants.KEY_LBRACKET, InputConstants.KEY_RBRACKET,
            InputConstants.KEY_SEMICOLON, InputConstants.KEY_APOSTROPHE,
            InputConstants.KEY_COMMA, InputConstants.KEY_PERIOD,
            InputConstants.KEY_SLASH, InputConstants.KEY_BACKSLASH,
            InputConstants.KEY_GRAVE,
            // Free function keys (skipping F1-F5, F11)
            InputConstants.KEY_F6, InputConstants.KEY_F7, InputConstants.KEY_F8,
            InputConstants.KEY_F9, InputConstants.KEY_F10, InputConstants.KEY_F12,
            // Navigation & numpad keys
            InputConstants.KEY_INSERT, InputConstants.KEY_HOME, InputConstants.KEY_END,
            InputConstants.KEY_PAGEUP, InputConstants.KEY_PAGEDOWN, InputConstants.KEY_DELETE,
            InputConstants.KEY_NUMPAD0, InputConstants.KEY_NUMPAD1, InputConstants.KEY_NUMPAD2,
            InputConstants.KEY_NUMPAD3, InputConstants.KEY_NUMPAD4, InputConstants.KEY_NUMPAD5,
            InputConstants.KEY_NUMPAD6, InputConstants.KEY_NUMPAD7, InputConstants.KEY_NUMPAD8,
            InputConstants.KEY_NUMPAD9, InputConstants.KEY_ADD, InputConstants.KEY_MULTIPLY,
            InputConstants.KEY_NUMPADCOMMA, InputConstants.KEY_NUMPADEQUALS
    };

    private SmartAutoResolver() {
    }

    public static List<RebindSuggestion> computeSuggestions(Options options, KeyConflictAnalyzer.Snapshot snapshot) {
        Set<InputConstants.Key> reserved = new HashSet<>(snapshot.keyUsageMap().keySet());
        KeyboardLayout.LayoutData layout = KeyboardLayout.get(KeyboardLayout.Mode.TKL);
        Map<InputConstants.Key, KeyboardLayout.KeyCap> capMap = layout.byKey();

        List<RebindSuggestion> suggestions = new ArrayList<>();

        List<KeyConflictAnalyzer.KeyInfo> conflictKeys = snapshot.keyUsageMap().values().stream()
                .filter(info -> info.status() == KeyConflictAnalyzer.KeyStatus.CONFLICT)
                .sorted(Comparator.comparing(info -> info.key().getName()))
                .toList();

        for (KeyConflictAnalyzer.KeyInfo info : conflictKeys) {
            List<KeyMapping> bindings = info.bindings();
            boolean hasKeeper = false;

            // Prefer keeping a vanilla mapping on its original key.
            for (KeyMapping mapping : bindings) {
                if (KeyConflictAnalyzer.isVanillaMapping(mapping, options)) {
                    hasKeeper = true;
                    break;
                }
            }

            for (KeyMapping mapping : bindings) {
                if (KeyConflictAnalyzer.isVanillaMapping(mapping, options)) {
                    continue;
                }
                if (!hasKeeper) {
                    hasKeeper = true;
                    continue;
                }

                InputConstants.Key target = pickNearestFreeKey(info.key(), reserved, capMap);
                if (target == null) {
                    continue;
                }
                reserved.add(target);
                suggestions.add(new RebindSuggestion(
                        mapping,
                        KeyConflictAnalyzer.getModDisplayName(mapping),
                        KeyConflictAnalyzer.getActionDisplayName(mapping),
                        info.key(),
                        target
                ));
            }
        }

        return suggestions;
    }

    /**
     * Applies user-approved suggestions after creating a backup and undo snapshot.
     */
    public static int applySuggestions(Options options, List<RebindSuggestion> approved) {
        if (approved.isEmpty()) {
            return 0;
        }
        KeybindBackupManager.captureUndoSnapshot(options);
        KeybindBackupManager.createBackup();

        for (RebindSuggestion suggestion : approved) {
            suggestion.mapping().setKey(suggestion.toKey());
        }
        KeyMapping.resetMapping();
        options.save();
        return approved.size();
    }

    private static InputConstants.Key pickNearestFreeKey(
            InputConstants.Key origin,
            Set<InputConstants.Key> reserved,
            Map<InputConstants.Key, KeyboardLayout.KeyCap> capMap
    ) {
        KeyboardLayout.KeyCap originCap = capMap.get(origin);
        InputConstants.Key best = null;
        double bestScore = Double.MAX_VALUE;

        for (int i = 0; i < CANDIDATE_KEY_CODES.length; i++) {
            InputConstants.Key candidate = InputConstants.Type.KEYBOARD.getOrCreate(CANDIDATE_KEY_CODES[i]);
            if (reserved.contains(candidate) || KeyConflictAnalyzer.isProtectedKey(candidate)) {
                continue;
            }
            // Small tier penalty so ergonomic letters still beat numpad/punctuation when distances tie.
            double tierPenalty = (i < 20) ? 0.0 : (i < 31 ? 2.5 : (i < 37 ? 4.0 : 8.0));
            double distance = 6.0;
            KeyboardLayout.KeyCap candidateCap = capMap.get(candidate);
            if (originCap != null && candidateCap != null) {
                double dx = originCap.centerX() - candidateCap.centerX();
                double dy = originCap.centerY() - candidateCap.centerY();
                distance = Math.hypot(dx, dy);
            }
            double score = distance + tierPenalty + (i * 0.01);
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }
}
