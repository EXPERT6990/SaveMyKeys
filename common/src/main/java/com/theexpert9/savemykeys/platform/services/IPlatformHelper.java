package com.theexpert9.savemykeys.platform.services;

import net.minecraft.client.KeyMapping;

import java.nio.file.Path;

public interface IPlatformHelper {
    /**
     * Gets the name of the current mod loader platform (e.g., "Fabric", "Quilt", "NeoForge").
     */
    String getPlatformName();

    /**
     * Checks whether a mod with the given ID is loaded.
     */
    boolean isModLoaded(String modId);

    /**
     * Returns the display name of the mod for the given ID/namespace, or the ID itself as fallback.
     */
    String getModName(String modId);

    /**
     * Checks whether the game is running in a development environment.
     */
    boolean isDevelopmentEnvironment();

    /**
     * Gets the game directory path (parent directory of {@code options.txt}).
     */
    Path getGameDir();

    /**
     * Returns a loader-provided conflict context name for the mapping when supported
     * (e.g., {@code "IN_GAME"}, {@code "GUI"}, {@code "UNIVERSAL"}), or {@code null} if unknown.
     */
    default String getKeyConflictContext(KeyMapping mapping) {
        return null;
    }

    /**
     * Returns a loader-provided key modifier name for the mapping when supported
     * (e.g., {@code "CONTROL"}, {@code "SHIFT"}, {@code "ALT"}), or {@code "NONE"} when unbound.
     */
    default String getKeyModifierName(KeyMapping mapping) {
        return "NONE";
    }
}
