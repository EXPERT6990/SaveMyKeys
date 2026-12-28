package com.theexpert9.savemykeys.core;

import com.mojang.blaze3d.platform.InputConstants;
import com.theexpert9.savemykeys.platform.Services;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Groups {@link Options#keyMappings} by {@link InputConstants.Key} and classifies conflicts.
 */
public final class KeyConflictAnalyzer {

    public enum KeyStatus {
        FREE,
        SINGLE,
        CONTEXT_SEPARATED,
        CONFLICT
    }

    public enum KeyContext {
        WORLD,
        INVENTORY,
        CREATIVE,
        SPECTATOR,
        DEBUG
    }

    public record KeyInfo(InputConstants.Key key, List<KeyMapping> bindings, KeyStatus status) {
    }

    public record Snapshot(
            Map<InputConstants.Key, KeyInfo> keyUsageMap,
            List<KeyMapping> unboundMappings,
            int conflictKeyCount,
            int contextSeparatedKeyCount,
            int singleBoundKeyCount
    ) {
        public KeyInfo getInfo(InputConstants.Key key) {
            return keyUsageMap.getOrDefault(key, new KeyInfo(key, List.of(), KeyStatus.FREE));
        }

        public KeyStatus getStatus(InputConstants.Key key) {
            return getInfo(key).status();
        }
    }

    private static final Set<Integer> PROTECTED_KEY_CODES = Set.of(
            InputConstants.KEY_W,
            InputConstants.KEY_A,
            InputConstants.KEY_S,
            InputConstants.KEY_D,
            InputConstants.KEY_SPACE,
            InputConstants.KEY_LSHIFT,
            InputConstants.KEY_RSHIFT,
            InputConstants.KEY_LCONTROL,
            InputConstants.KEY_RCONTROL,
            InputConstants.KEY_LALT,
            InputConstants.KEY_RALT,
            InputConstants.KEY_LGUI,
            InputConstants.KEY_RGUI,
            InputConstants.KEY_E,
            InputConstants.KEY_Q,
            InputConstants.KEY_ESCAPE,
            InputConstants.KEY_RETURN,
            InputConstants.KEY_TAB,
            InputConstants.KEY_1,
            InputConstants.KEY_2,
            InputConstants.KEY_3,
            InputConstants.KEY_4,
            InputConstants.KEY_5,
            InputConstants.KEY_6,
            InputConstants.KEY_7,
            InputConstants.KEY_8,
            InputConstants.KEY_9,
            InputConstants.KEY_F1,
            InputConstants.KEY_F2,
            InputConstants.KEY_F3,
            InputConstants.KEY_F4,
            InputConstants.KEY_F5,
            InputConstants.KEY_F11
    );

    private KeyConflictAnalyzer() {
    }

    public static InputConstants.Key getBoundKey(KeyMapping mapping) {
        String saveString = mapping.saveString();
        if (saveString == null || saveString.isEmpty()) {
            return InputConstants.UNKNOWN;
        }
        return InputConstants.getKey(saveString);
    }

    public static Snapshot analyze(Options options) {
        Map<InputConstants.Key, List<KeyMapping>> grouped = new HashMap<>();
        List<KeyMapping> unbound = new ArrayList<>();

        for (KeyMapping mapping : options.keyMappings) {
            InputConstants.Key key = getBoundKey(mapping);
            if (mapping.isUnbound() || InputConstants.UNKNOWN.equals(key)) {
                unbound.add(mapping);
                continue;
            }
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(mapping);
        }

        Map<InputConstants.Key, KeyInfo> infoMap = new HashMap<>(grouped.size());
        int conflicts = 0;
        int contextSeparated = 0;
        int singles = 0;

        for (Map.Entry<InputConstants.Key, List<KeyMapping>> entry : grouped.entrySet()) {
            InputConstants.Key key = entry.getKey();
            List<KeyMapping> bindings = Collections.unmodifiableList(entry.getValue());
            KeyStatus status = classify(bindings);
            infoMap.put(key, new KeyInfo(key, bindings, status));

            switch (status) {
                case SINGLE -> singles++;
                case CONTEXT_SEPARATED -> contextSeparated++;
                case CONFLICT -> conflicts++;
                case FREE -> {
                }
            }
        }

        return new Snapshot(
                Collections.unmodifiableMap(infoMap),
                Collections.unmodifiableList(unbound),
                conflicts,
                contextSeparated,
                singles
        );
    }

    private static KeyStatus classify(List<KeyMapping> bindings) {
        if (bindings.isEmpty()) {
            return KeyStatus.FREE;
        }
        if (bindings.size() == 1) {
            return KeyStatus.SINGLE;
        }
        if (areContextSeparated(bindings)) {
            return KeyStatus.CONTEXT_SEPARATED;
        }
        return KeyStatus.CONFLICT;
    }

    /**
     * Returns {@code true} when every binding on a key belongs to a distinct non-overlapping context
     * (e.g., inventory-only vs. spectator-only vs. F3 debug chords).
     */
    private static boolean areContextSeparated(List<KeyMapping> bindings) {
        EnumSet<KeyContext> seen = EnumSet.noneOf(KeyContext.class);
        for (KeyMapping mapping : bindings) {
            KeyContext context = detectContext(mapping);
            if (!seen.add(context)) {
                return false;
            }
        }
        return true;
    }

    public static KeyContext detectContext(KeyMapping mapping) {
        KeyMapping.Category category = mapping.getCategory();
        if (KeyMapping.Category.INVENTORY.equals(category)) {
            return KeyContext.INVENTORY;
        }
        if (KeyMapping.Category.CREATIVE.equals(category)) {
            return KeyContext.CREATIVE;
        }
        if (KeyMapping.Category.SPECTATOR.equals(category)) {
            return KeyContext.SPECTATOR;
        }
        if (KeyMapping.Category.DEBUG.equals(category)) {
            return KeyContext.DEBUG;
        }

        String name = mapping.getName().toLowerCase();
        String categoryPath = category.id().getPath().toLowerCase();
        if (categoryPath.contains("inventory") || categoryPath.contains("gui") || name.contains("inventory")) {
            return KeyContext.INVENTORY;
        }
        if (categoryPath.contains("creative")) {
            return KeyContext.CREATIVE;
        }
        if (categoryPath.contains("spectator")) {
            return KeyContext.SPECTATOR;
        }
        if (categoryPath.contains("debug")) {
            return KeyContext.DEBUG;
        }
        return KeyContext.WORLD;
    }

    public static boolean isProtectedKey(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYBOARD && PROTECTED_KEY_CODES.contains(key.getValue());
    }

    public static Set<KeyMapping> getCoreVanillaMappings(Options options) {
        Set<KeyMapping> core = Collections.newSetFromMap(new IdentityHashMap<>());
        core.add(options.keyUp);
        core.add(options.keyLeft);
        core.add(options.keyDown);
        core.add(options.keyRight);
        core.add(options.keyJump);
        core.add(options.keyShift);
        core.add(options.keySprint);
        core.add(options.keyInventory);
        core.add(options.keySwapOffhand);
        core.add(options.keyDrop);
        core.add(options.keyUse);
        core.add(options.keyAttack);
        core.add(options.keyPickItem);
        core.add(options.keyChat);
        core.add(options.keyPlayerList);
        core.add(options.keyCommand);
        core.add(options.keyScreenshot);
        core.add(options.keyTogglePerspective);
        core.add(options.keyFullscreen);
        core.add(options.keyAdvancements);
        core.add(options.keyToggleGui);
        Collections.addAll(core, options.keyHotbarSlots);
        return core;
    }

    public static boolean isVanillaMapping(KeyMapping mapping, Options options) {
        if (getCoreVanillaMappings(options).contains(mapping)) {
            return true;
        }
        String categoryNamespace = mapping.getCategory().id().getNamespace();
        if ("minecraft".equals(categoryNamespace)) {
            return true;
        }
        String name = mapping.getName();
        return name.startsWith("key.hotbar.") || name.startsWith("key.debug.");
    }

    public static String extractModId(KeyMapping mapping) {
        String categoryNamespace = mapping.getCategory().id().getNamespace();
        if (!"minecraft".equals(categoryNamespace) && !categoryNamespace.isBlank()) {
            return categoryNamespace;
        }
        String name = mapping.getName();
        if (name.startsWith("key.")) {
            String rest = name.substring(4);
            int dot = rest.indexOf('.');
            if (dot > 0) {
                String candidate = rest.substring(0, dot);
                if (!candidate.equals("categories") && !candidate.equals("hotbar") && !candidate.equals("debug")) {
                    if (Services.PLATFORM.isModLoaded(candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return "minecraft";
    }

    public static String getModDisplayName(KeyMapping mapping) {
        String modId = extractModId(mapping);
        if ("minecraft".equals(modId)) {
            return "Minecraft";
        }
        return Services.PLATFORM.getModName(modId);
    }

    public static String getActionDisplayName(KeyMapping mapping) {
        return Component.translatable(mapping.getName()).getString();
    }

    public static String getCategoryDisplayName(KeyMapping mapping) {
        return mapping.getCategory().label().getString();
    }

    public static int countConflicts() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null) {
            return 0;
        }
        return analyze(minecraft.options).conflictKeyCount();
    }
}
