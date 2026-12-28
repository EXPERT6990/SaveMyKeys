package com.theexpert9.savemykeys.gui;

import com.theexpert9.savemykeys.core.SmartAutoResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Confirmation diff screen displayed before Smart Auto-Resolve modifies any keybinds.
 * Allows toggling individual suggestions and automatically backs up {@code options.txt} on apply.
 */
public class AutoResolvePreviewScreen extends Screen {

    private static final int ROW_HEIGHT = 24;
    private static final int COLOR_BG = 0xD8141820;
    private static final int COLOR_BORDER = 0xFF313A4B;
    private static final int COLOR_TEXT = 0xFFF2F5F9;
    private static final int COLOR_MUTED = 0xFF9AA7B8;
    private static final int COLOR_FROM = 0xFFF26666;
    private static final int COLOR_TO = 0xFF4FD18B;

    private final Screen parent;
    private final Options options;
    private final List<SmartAutoResolver.RebindSuggestion> suggestions;
    private final boolean[] enabled;
    private final IntConsumer onApplied;

    private int scroll = 0;
    private int listX;
    private int listY;
    private int listW;
    private int listH;

    private Button applyButton;

    public AutoResolvePreviewScreen(
            Screen parent,
            Options options,
            List<SmartAutoResolver.RebindSuggestion> suggestions,
            IntConsumer onApplied
    ) {
        super(Component.translatable("savemykeys.screen.preview.title"));
        this.parent = parent;
        this.options = options;
        this.suggestions = suggestions;
        this.enabled = new boolean[suggestions.size()];
        for (int i = 0; i < this.enabled.length; i++) {
            this.enabled[i] = true;
        }
        this.onApplied = onApplied;
    }

    @Override
    protected void init() {
        super.init();
        int pad = Math.max(12, this.width / 12);
        this.listX = pad;
        this.listW = this.width - pad * 2;
        this.listY = 44;
        this.listH = Math.max(60, this.height - 82);

        int footerY = this.height - 28;
        int btnW = Math.min(160, (this.width - 36) / 2);
        int startX = (this.width - (btnW * 2 + 8)) / 2;

        this.applyButton = this.addRenderableWidget(Button.builder(
                applyLabel(),
                btn -> applySelected()
        ).bounds(startX, footerY, btnW, 20).build());

        this.addRenderableWidget(Button.builder(
                CommonComponents.GUI_CANCEL,
                btn -> onClose()
        ).bounds(startX + btnW + 8, footerY, btnW, 20).build());
    }

    private int countEnabled() {
        int count = 0;
        for (boolean b : this.enabled) {
            if (b) {
                count++;
            }
        }
        return count;
    }

    private Component applyLabel() {
        return Component.literal("Backup & Apply (" + countEnabled() + ")");
    }

    private void applySelected() {
        List<SmartAutoResolver.RebindSuggestion> approved = new ArrayList<>();
        for (int i = 0; i < this.suggestions.size(); i++) {
            if (this.enabled[i]) {
                approved.add(this.suggestions.get(i));
            }
        }
        int applied = SmartAutoResolver.applySuggestions(this.options, approved);
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
        this.onApplied.accept(applied);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractBackground(graphics, mouseX, mouseY, partialTick);

        graphics.centeredText(this.font, this.title, this.width / 2, 12, COLOR_TEXT);
        graphics.centeredText(this.font,
                Component.translatable("savemykeys.screen.preview.subtitle"),
                this.width / 2, 26, COLOR_MUTED);

        KeyboardHeatmapScreen.drawCard(graphics, this.listX, this.listY, this.listW, this.listH, COLOR_BG, COLOR_BORDER);

        int innerX = this.listX + 6;
        int innerW = this.listW - 12;
        int innerY = this.listY + 6;
        int innerH = this.listH - 12;
        int totalH = this.suggestions.size() * ROW_HEIGHT;
        int maxScroll = Math.max(0, totalH - innerH);
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll));

        graphics.enableScissor(innerX, innerY, innerX + innerW, innerY + innerH);
        int rowY = innerY - this.scroll;
        for (int i = 0; i < this.suggestions.size(); i++) {
            if (rowY + ROW_HEIGHT >= innerY && rowY <= innerY + innerH) {
                SmartAutoResolver.RebindSuggestion s = this.suggestions.get(i);
                boolean checked = this.enabled[i];
                boolean hovered = mouseX >= innerX && mouseX < innerX + innerW
                        && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2
                        && mouseY >= innerY && mouseY < innerY + innerH;

                int rowBg = hovered ? 0xFF283244 : (checked ? 0x66223042 : 0x441B1F27);
                graphics.fill(innerX, rowY, innerX + innerW, rowY + ROW_HEIGHT - 2, rowBg);

                // Toggle box
                int boxX = innerX + 6;
                int boxY = rowY + 6;
                KeyboardHeatmapScreen.drawCard(graphics, boxX, boxY, 10, 10,
                        checked ? 0xFF2E7D4F : 0xFF242A35, checked ? COLOR_TO : 0xFF5A6577);
                if (checked) {
                    graphics.centeredText(this.font, "✓", boxX + 5, boxY + 1, 0xFFFFFFFF);
                }

                // Diff line: From -> To (right-aligned)
                String fromText = s.fromKey().getDisplayName().getString();
                String toText = s.toKey().getDisplayName().getString();
                Component diff = Component.empty()
                        .append(Component.literal(fromText).withColor(COLOR_FROM))
                        .append(Component.literal(" → ").withColor(COLOR_MUTED))
                        .append(Component.literal(toText).withColor(COLOR_TO).withStyle(ChatFormatting.BOLD));
                int diffW = this.font.width(diff);
                graphics.text(this.font, diff, innerX + innerW - diffW - 6, rowY + 7, COLOR_TEXT, false);

                // Mod + Action name (left-aligned)
                int maxLeftW = Math.max(40, innerW - diffW - 32);
                String label = s.modName() + ": " + s.actionName();
                if (this.font.width(label) > maxLeftW) {
                    label = this.font.plainSubstrByWidth(label, maxLeftW - 6) + "...";
                }
                graphics.text(this.font, label, innerX + 22, rowY + 7,
                        checked ? COLOR_TEXT : COLOR_MUTED, false);
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();

        if (maxScroll > 0) {
            int barX = innerX + innerW - 2;
            int barH = Math.max(12, innerH * innerH / totalH);
            int barY = innerY + (innerH - barH) * this.scroll / maxScroll;
            graphics.fill(barX, barY, barX + 2, barY + barH, 0xAA9AA7B8);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int innerX = this.listX + 6;
        int innerW = this.listW - 12;
        int innerY = this.listY + 6;
        int innerH = this.listH - 12;
        if (event.x() >= innerX && event.x() < innerX + innerW
                && event.y() >= innerY && event.y() < innerY + innerH) {
            int idx = (int) ((event.y() - innerY + this.scroll) / ROW_HEIGHT);
            if (idx >= 0 && idx < this.enabled.length) {
                this.enabled[idx] = !this.enabled[idx];
                if (this.applyButton != null) {
                    this.applyButton.active = countEnabled() > 0;
                    this.applyButton.setMessage(applyLabel());
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.listX && mouseX <= this.listX + this.listW
                && mouseY >= this.listY && mouseY <= this.listY + this.listH) {
            this.scroll -= (int) Math.round(scrollY * 18.0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
