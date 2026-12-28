package com.theexpert9.savemykeys.platform;

import com.theexpert9.savemykeys.platform.services.IPlatformHelper;
import net.minecraft.client.KeyMapping;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

import java.nio.file.Path;

public final class NeoForgePlatformHelper implements IPlatformHelper {
    @Override
    public String getPlatformName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public String getModName(String modId) {
        return ModList.get()
                .getModContainerById(modId)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.isProduction();
    }

    @Override
    public Path getGameDir() {
        return FMLLoader.getCurrent().getGameDir();
    }

    @Override
    public String getKeyConflictContext(KeyMapping mapping) {
        IKeyConflictContext context = mapping.getKeyConflictContext();
        if (context == KeyConflictContext.GUI) {
            return "GUI";
        }
        if (context == KeyConflictContext.IN_GAME) {
            return "IN_GAME";
        }
        if (context == KeyConflictContext.UNIVERSAL) {
            return "UNIVERSAL";
        }
        return context.toString();
    }

    @Override
    public String getKeyModifierName(KeyMapping mapping) {
        KeyModifier modifier = mapping.getKeyModifier();
        return modifier == null ? "NONE" : modifier.name();
    }
}
