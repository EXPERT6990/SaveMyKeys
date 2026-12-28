package com.theexpert9.savemykeys.mixin;

import com.theexpert9.savemykeys.core.KeyUsageStats;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Inject(method = "close", at = @At("HEAD"))
    private void savemykeys$saveStatsOnClose(CallbackInfo ci) {
        KeyUsageStats.saveIfDirty();
    }
}
