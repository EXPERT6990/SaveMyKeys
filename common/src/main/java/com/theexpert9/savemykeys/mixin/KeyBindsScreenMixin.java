package com.theexpert9.savemykeys.mixin;

import com.theexpert9.savemykeys.core.KeyConflictAnalyzer;
import com.theexpert9.savemykeys.gui.KeyboardHeatmapScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(KeyBindsScreen.class)
public abstract class KeyBindsScreenMixin extends OptionsSubScreen {

    protected KeyBindsScreenMixin(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @ModifyArg(
            method = "addFooter",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToFooter(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"
            ),
            index = 0
    )
    private LayoutElement savemykeys$addHeatmapButton(LayoutElement element) {
        if (element instanceof LinearLayout footerRow) {
            int conflicts = KeyConflictAnalyzer.analyze(this.options).conflictKeyCount();
            Component label = conflicts > 0
                    ? Component.translatable("savemykeys.button.heatmap_conflicts", conflicts)
                    .withStyle(ChatFormatting.RED)
                    : Component.translatable("savemykeys.button.heatmap");

            Button heatmapButton = Button.builder(
                    label,
                    button -> {
                        if (this.minecraft != null) {
                            this.minecraft.gui.setScreen(new KeyboardHeatmapScreen(this, this.options));
                        }
                    }
            ).width(96).build();
            footerRow.addChild(heatmapButton);
        }
        return element;
    }
}
