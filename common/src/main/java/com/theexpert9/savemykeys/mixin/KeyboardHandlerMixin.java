package com.theexpert9.savemykeys.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.theexpert9.savemykeys.core.KeyUsageStats;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void savemykeys$trackKeyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
        // Count only fresh key presses (action == 1) during active gameplay so chat typing does not skew stats.
        if (action == 1
                && window == this.minecraft.getWindow().handle()
                && this.minecraft.gui.screen() == null) {
            KeyUsageStats.recordPress(InputConstants.getKey(event));
        }
    }
}
