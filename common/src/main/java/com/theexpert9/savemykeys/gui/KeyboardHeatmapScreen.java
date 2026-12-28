package com.theexpert9.savemykeys.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.theexpert9.savemykeys.core.KeyConflictAnalyzer;
import com.theexpert9.savemykeys.core.KeyUsageStats;
import com.theexpert9.savemykeys.core.KeybindBackupManager;
import com.theexpert9.savemykeys.core.KeyboardLayout;
import com.theexpert9.savemykeys.core.SmartAutoResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Interactive color-coded QWERTY heatmap screen with a pinned Key Inspector Panel,
 * inline rebinding, layout toggle (TKL / 60%), Smart Auto-Resolve trigger, and Undo/Restore.
 */
public class KeyboardHeatmapScreen extends Screen {

    private static final int COLOR_PANEL_BG = 0xD8141820;
    private static final int COLOR_PANEL_BORDER = 0xFF313A4B;
    private static final int COLOR_TEXT = 0xFFF2F5F9;
    private static final int COLOR_MUTED = 0xFF9AA7B8;

    private static final int FREE_BG = 0xFF215D3B;
    private static final int FREE_BORDER = 0xFF4FD18B;
    private static final int SINGLE_BG = 0xFF2E435C;
    private static final int SINGLE_BORDER = 0xFF6B92C4;
    private static final int CONTEXT_BG = 0xFF7B6016;
    private static final int CONTEXT_BORDER = 0xFFF0C648;
    private static final int CONFLICT_BG = 0xFF7A2022;
    private static final int CONFLICT_BORDER = 0xFFF26666;
    private static final int SELECTED_BORDER = 0xFFFFFFFF;
    private static final int PROTECTED_BADGE = 0xFF7FB3FF;
    private static final int NEVER_BG = 0xFF262C36;
    private static final int NEVER_BORDER = 0xFF434E61;

    private static final int ROW_HEIGHT = 22;

    public enum ViewMode {
        CONFLICTS,
        STATISTICS
    }

    private final Screen lastScreen;
    private final Options options;

    private ViewMode viewMode = ViewMode.CONFLICTS;
    private KeyboardLayout.Mode layoutMode = KeyboardLayout.Mode.TKL;
    private KeyConflictAnalyzer.Snapshot snapshot;
    private KeyUsageStats.StatsSnapshot statsSnapshot;
    private List<SmartAutoResolver.RebindSuggestion> pendingSuggestions = List.of();
    private boolean confirmResetStats = false;

    private InputConstants.Key selectedKey = null;
    private InputConstants.Key hoveredKey = null;
    private KeyMapping rebindingTarget = null;
    private String statusBanner = null;
    private int statusColor = COLOR_MUTED;
    private int inspectorScroll = 0;

    // Computed layout bounds
    private int boardX;
    private int boardY;
    private int boardWidth;
    private int boardHeight;
    private float unitSize;
    private int inspectorX;
    private int inspectorY;
    private int inspectorWidth;
    private int inspectorHeight;

    private Button viewToggleButton;
    private Button autoResolveButton;
    private Button undoButton;
    private Button resetStatsButton;

    // Clickable hitboxes inside the inspector panel (rebuilt each render)
    private final List<ActionHitbox> inspectorHitboxes = new ArrayList<>();

    private record ActionHitbox(int x, int y, int w, int h, KeyMapping mapping, boolean unbind) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public KeyboardHeatmapScreen(Screen lastScreen, Options options) {
        super(Component.translatable("savemykeys.screen.heatmap.title"));
        this.lastScreen = lastScreen;
        this.options = options;
    }

    @Override
    protected void init() {
        super.init();
        KeyUsageStats.saveIfDirty();
        refreshAnalysis();
        computeGeometry();

        int footerY = this.height - 26;
        int spacing = 5;
        int totalFooterWidth = Math.min(this.width - 14, 500);
        int doneW = Math.max(50, totalFooterWidth * 13 / 100);
        int layoutW = Math.max(62, totalFooterWidth * 15 / 100);
        int viewW = Math.max(58, totalFooterWidth * 15 / 100);
        int undoW = Math.max(76, totalFooterWidth * 24 / 100);
        int autoW = totalFooterWidth - doneW - layoutW - viewW - undoW - spacing * 4;
        int startX = (this.width - totalFooterWidth) / 2;

        this.addRenderableWidget(Button.builder(
                layoutButtonLabel(),
                btn -> {
                    this.layoutMode = this.layoutMode.next();
                    btn.setMessage(layoutButtonLabel());
                    computeGeometry();
                }
        ).bounds(startX, footerY, layoutW, 20).build());

        this.viewToggleButton = this.addRenderableWidget(Button.builder(
                viewToggleLabel(),
                btn -> {
                    this.viewMode = (this.viewMode == ViewMode.CONFLICTS)
                            ? ViewMode.STATISTICS
                            : ViewMode.CONFLICTS;
                    this.confirmResetStats = false;
                    this.statusBanner = null;
                    if (this.viewMode == ViewMode.STATISTICS) {
                        KeyUsageStats.saveIfDirty();
                        this.statsSnapshot = KeyUsageStats.snapshot();
                    }
                    updateButtonStates();
                }
        ).bounds(startX + layoutW + spacing, footerY, viewW, 20).build());

        int middleX = startX + layoutW + spacing + viewW + spacing;
        this.autoResolveButton = this.addRenderableWidget(Button.builder(
                autoResolveButtonLabel(),
                btn -> {
                    if (!this.pendingSuggestions.isEmpty() && this.minecraft != null) {
                        this.minecraft.gui.setScreen(new AutoResolvePreviewScreen(
                                this, this.options, this.pendingSuggestions,
                                appliedCount -> {
                                    this.statusBanner = "Resolved " + appliedCount + " keybind(s) (backup saved)";
                                    this.statusColor = FREE_BORDER;
                                    refreshAnalysis();
                                }
                        ));
                    }
                }
        ).bounds(middleX, footerY, autoW, 20).build());

        this.undoButton = this.addRenderableWidget(Button.builder(
                undoButtonLabel(),
                btn -> {
                    Optional<String> result = KeybindBackupManager.undoOrRestore(this.options);
                    if (result.isPresent()) {
                        this.statusBanner = result.get();
                        this.statusColor = CONTEXT_BORDER;
                        refreshAnalysis();
                    } else {
                        this.statusBanner = "No backup found to restore";
                        this.statusColor = CONFLICT_BORDER;
                    }
                }
        ).bounds(middleX + autoW + spacing, footerY, undoW, 20).build());

        this.resetStatsButton = this.addRenderableWidget(Button.builder(
                resetStatsLabel(),
                btn -> {
                    if (!this.confirmResetStats) {
                        this.confirmResetStats = true;
                        this.statusBanner = "Click 'Confirm Reset' again to wipe key statistics";
                        this.statusColor = CONTEXT_BORDER;
                        updateButtonStates();
                        return;
                    }
                    this.confirmResetStats = false;
                    KeyUsageStats.reset();
                    this.statsSnapshot = KeyUsageStats.snapshot();
                    this.statusBanner = "Key usage statistics cleared";
                    this.statusColor = FREE_BORDER;
                    updateButtonStates();
                }
        ).bounds(middleX, footerY, autoW + spacing + undoW, 20).build());

        this.addRenderableWidget(Button.builder(
                CommonComponents.GUI_DONE,
                btn -> onClose()
        ).bounds(middleX + autoW + spacing + undoW + spacing, footerY, doneW, 20).build());

        updateButtonStates();
    }

    private Component layoutButtonLabel() {
        return Component.literal("Layout: " + this.layoutMode.getShortLabel());
    }

    private Component viewToggleLabel() {
        return this.viewMode == ViewMode.CONFLICTS
                ? Component.translatable("savemykeys.button.statistics")
                : Component.translatable("savemykeys.button.conflicts");
    }

    private Component resetStatsLabel() {
        return this.confirmResetStats
                ? Component.translatable("savemykeys.button.confirm_reset")
                : Component.translatable("savemykeys.button.reset_stats");
    }

    private Component autoResolveButtonLabel() {
        int count = this.pendingSuggestions.size();
        return count > 0
                ? Component.literal("Auto-Resolve (" + count + ")")
                : Component.translatable("savemykeys.button.auto_resolve");
    }

    private Component undoButtonLabel() {
        return KeybindBackupManager.hasUndoSnapshot()
                ? Component.translatable("savemykeys.button.undo")
                : Component.translatable("savemykeys.button.restore");
    }

    public void refreshAnalysis() {
        this.snapshot = KeyConflictAnalyzer.analyze(this.options);
        this.statsSnapshot = KeyUsageStats.snapshot();
        this.pendingSuggestions = SmartAutoResolver.computeSuggestions(this.options, this.snapshot);
        if (this.selectedKey == null && this.snapshot.conflictKeyCount() > 0) {
            this.snapshot.keyUsageMap().values().stream()
                    .filter(info -> info.status() == KeyConflictAnalyzer.KeyStatus.CONFLICT)
                    .findFirst()
                    .ifPresent(info -> this.selectedKey = info.key());
        }
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean isStats = this.viewMode == ViewMode.STATISTICS;
        if (this.viewToggleButton != null) {
            this.viewToggleButton.setMessage(viewToggleLabel());
        }
        if (this.autoResolveButton != null) {
            this.autoResolveButton.visible = !isStats;
            this.autoResolveButton.active = !isStats && !this.pendingSuggestions.isEmpty();
            this.autoResolveButton.setMessage(autoResolveButtonLabel());
        }
        if (this.undoButton != null) {
            this.undoButton.visible = !isStats;
            this.undoButton.active = !isStats && KeybindBackupManager.canUndoOrRestore();
            this.undoButton.setMessage(undoButtonLabel());
        }
        if (this.resetStatsButton != null) {
            this.resetStatsButton.visible = isStats;
            this.resetStatsButton.active = isStats && this.statsSnapshot != null && this.statsSnapshot.totalPresses() > 0L;
            this.resetStatsButton.setMessage(resetStatsLabel());
        }
    }

    private void computeGeometry() {
        KeyboardLayout.LayoutData layout = KeyboardLayout.get(this.layoutMode);
        int topReserve = 36;
        int footerReserve = 34;
        int minInspectorH = 66;
        int padding = 10;

        int maxBoardW = Math.max(200, this.width - padding * 2 - 12);
        int maxBoardH = Math.max(70, this.height - topReserve - footerReserve - minInspectorH - 18);

        float unitW = maxBoardW / layout.totalUnitsWidth();
        float unitH = maxBoardH / layout.totalUnitsHeight();
        this.unitSize = Math.max(11f, Math.min(30f, Math.min(unitW, unitH)));

        this.boardWidth = Math.round(layout.totalUnitsWidth() * this.unitSize);
        this.boardHeight = Math.round(layout.totalUnitsHeight() * this.unitSize);
        this.boardX = (this.width - this.boardWidth) / 2;
        this.boardY = topReserve + 4;

        this.inspectorX = Math.max(padding, this.boardX - 4);
        this.inspectorWidth = Math.min(this.width - padding * 2, this.boardWidth + 8);
        this.inspectorY = this.boardY + this.boardHeight + 10;
        this.inspectorHeight = Math.max(minInspectorH, this.height - footerReserve - this.inspectorY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Header
        Component screenHeading = (this.viewMode == ViewMode.STATISTICS)
                ? Component.translatable("savemykeys.screen.stats.title")
                : this.title;
        graphics.centeredText(this.font, screenHeading, this.width / 2, 7, COLOR_TEXT);
        drawSummaryRow(graphics, 19);

        // Keyboard container panel
        drawCard(graphics, this.boardX - 6, this.boardY - 5, this.boardWidth + 12, this.boardHeight + 10,
                COLOR_PANEL_BG, COLOR_PANEL_BORDER);

        KeyboardLayout.LayoutData layout = KeyboardLayout.get(this.layoutMode);
        this.hoveredKey = null;
        boolean statsMode = this.viewMode == ViewMode.STATISTICS;

        for (KeyboardLayout.KeyCap cap : layout.keys()) {
            int kx = this.boardX + Math.round(cap.x() * this.unitSize) + 1;
            int ky = this.boardY + Math.round(cap.y() * this.unitSize) + 1;
            int kw = Math.max(8, Math.round(cap.width() * this.unitSize) - 2);
            int kh = Math.max(8, Math.round(cap.height() * this.unitSize) - 2);

            boolean isHovered = mouseX >= kx && mouseX < kx + kw && mouseY >= ky && mouseY < ky + kh;
            boolean isSelected = cap.key().equals(this.selectedKey);
            if (isHovered) {
                this.hoveredKey = cap.key();
            }

            int bg;
            int border;
            if (statsMode) {
                KeyUsageStats.FrequencyTier tier = this.statsSnapshot.getTier(cap.key());
                bg = tierBg(tier);
                border = isSelected ? SELECTED_BORDER : tierBorder(tier);
            } else {
                KeyConflictAnalyzer.KeyInfo info = this.snapshot.getInfo(cap.key());
                bg = statusBg(info.status());
                border = isSelected ? SELECTED_BORDER : statusBorder(info.status());
            }

            if (isHovered && !isSelected) {
                bg = brighten(bg, 22);
                border = brighten(border, 25);
            }

            drawCard(graphics, kx, ky, kw, kh, bg, border);

            // Key label (truncate only if super narrow)
            String label = cap.label();
            if (this.font.width(label) > kw - 2) {
                label = this.font.plainSubstrByWidth(label, Math.max(4, kw - 2));
            }

            if (statsMode) {
                long presses = this.statsSnapshot.getCount(cap.key());
                String countText = KeyUsageStats.formatCompact(presses);
                if (kh >= 21 && this.font.width(countText) <= kw - 2) {
                    graphics.centeredText(this.font, label, kx + kw / 2, ky + 2, COLOR_TEXT);
                    graphics.centeredText(this.font, countText, kx + kw / 2, ky + kh - this.font.lineHeight - 1,
                            presses > 0 ? 0xFFFFFFFF : COLOR_MUTED);
                } else {
                    int textY = ky + (kh - this.font.lineHeight) / 2 + 1;
                    graphics.centeredText(this.font, label, kx + kw / 2, textY, COLOR_TEXT);
                    if (presses > 0 && kw >= 16 && kh >= 12) {
                        graphics.text(this.font, countText, kx + kw - this.font.width(countText) - 1, ky + 1,
                                0xFFFFFFFF, false);
                    }
                }
            } else {
                KeyConflictAnalyzer.KeyInfo info = this.snapshot.getInfo(cap.key());
                int textY = ky + (kh - this.font.lineHeight) / 2 + 1;
                graphics.centeredText(this.font, label, kx + kw / 2, textY, COLOR_TEXT);

                // Count badge for multi-bound keys
                if (info.bindings().size() > 1 && kw >= 16 && kh >= 14) {
                    String badge = String.valueOf(info.bindings().size());
                    graphics.text(this.font, badge, kx + kw - this.font.width(badge) - 2, ky + 1, 0xFFFFFFFF, false);
                }

                // Tiny corner dot for protected vanilla keys
                if (KeyConflictAnalyzer.isProtectedKey(cap.key()) && kw >= 14 && kh >= 14) {
                    graphics.fill(kx + 2, ky + 2, kx + 4, ky + 4, PROTECTED_BADGE);
                }
            }
        }

        // Inspector Panel
        drawInspectorPanel(graphics, mouseX, mouseY);

        // Status banner (above footer)
        if (this.statusBanner != null) {
            int bannerY = this.height - 36;
            if (bannerY > this.inspectorY + 14) {
                graphics.centeredText(this.font, this.statusBanner, this.width / 2, bannerY, this.statusColor);
            }
        }

        // Hover tooltip on keyboard
        if (this.hoveredKey != null && this.rebindingTarget == null) {
            drawKeyTooltip(graphics, this.hoveredKey, mouseX, mouseY);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawSummaryRow(GuiGraphicsExtractor graphics, int y) {
        if (this.viewMode == ViewMode.STATISTICS) {
            long total = this.statsSnapshot.totalPresses();
            Component summary = Component.empty()
                    .append(Component.literal("■ ").withColor(FREE_BORDER))
                    .append(Component.literal("Most Used").withColor(COLOR_TEXT))
                    .append(Component.literal("  ■ ").withColor(CONTEXT_BORDER))
                    .append(Component.literal("Medium").withColor(COLOR_TEXT))
                    .append(Component.literal("  ■ ").withColor(CONFLICT_BORDER))
                    .append(Component.literal("Rare").withColor(COLOR_TEXT))
                    .append(Component.literal("  ■ ").withColor(NEVER_BORDER))
                    .append(Component.literal("0").withColor(COLOR_TEXT))
                    .append(Component.literal("  · " + KeyUsageStats.formatCompact(total) + " total").withColor(COLOR_MUTED));
            graphics.centeredText(this.font, summary, this.width / 2, y, COLOR_TEXT);
            return;
        }

        int conflicts = this.snapshot.conflictKeyCount();
        int contextSep = this.snapshot.contextSeparatedKeyCount();
        int single = this.snapshot.singleBoundKeyCount();
        int unbound = this.snapshot.unboundMappings().size();

        Component summary = Component.empty()
                .append(Component.literal("■ ").withColor(CONFLICT_BORDER))
                .append(Component.literal(conflicts + " Conflict").withColor(COLOR_TEXT))
                .append(Component.literal("  ■ ").withColor(CONTEXT_BORDER))
                .append(Component.literal(contextSep + " Context").withColor(COLOR_TEXT))
                .append(Component.literal("  ■ ").withColor(SINGLE_BORDER))
                .append(Component.literal(single + " Bound").withColor(COLOR_TEXT))
                .append(Component.literal("  ■ ").withColor(FREE_BORDER))
                .append(Component.literal("Free").withColor(COLOR_TEXT))
                .append(Component.literal("  · " + unbound + " Unbound").withColor(COLOR_MUTED));
        graphics.centeredText(this.font, summary, this.width / 2, y, COLOR_TEXT);
    }

    private void drawInspectorPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.inspectorHitboxes.clear();
        drawCard(graphics, this.inspectorX, this.inspectorY, this.inspectorWidth, this.inspectorHeight,
                COLOR_PANEL_BG, COLOR_PANEL_BORDER);

        int pad = 8;
        int innerX = this.inspectorX + pad;
        int innerW = this.inspectorWidth - pad * 2;
        int headerY = this.inspectorY + 6;

        if (this.rebindingTarget != null) {
            Component capture = Component.literal("Press any key or mouse button for ")
                    .withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(KeyConflictAnalyzer.getActionDisplayName(this.rebindingTarget))
                            .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal("  (ESC cancels)").withStyle(ChatFormatting.GRAY));
            graphics.centeredText(this.font, capture, this.inspectorX + this.inspectorWidth / 2,
                    this.inspectorY + this.inspectorHeight / 2 - 4, COLOR_TEXT);
            return;
        }

        if (this.selectedKey == null) {
            graphics.centeredText(this.font,
                    Component.translatable("savemykeys.inspector.empty"),
                    this.inspectorX + this.inspectorWidth / 2,
                    this.inspectorY + this.inspectorHeight / 2 - 4,
                    COLOR_MUTED);
            return;
        }

        KeyConflictAnalyzer.KeyInfo info = this.snapshot.getInfo(this.selectedKey);
        int listTop;
        if (this.viewMode == ViewMode.STATISTICS) {
            long presses = this.statsSnapshot.getCount(this.selectedKey);
            double share = this.statsSnapshot.getSharePercent(this.selectedKey);
            KeyUsageStats.FrequencyTier tier = this.statsSnapshot.getTier(this.selectedKey);
            Component statsHeader = Component.literal("Key: ")
                    .withColor(COLOR_MUTED)
                    .append(this.selectedKey.getDisplayName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal("  —  " + presses + " presses ("
                            + String.format(Locale.ROOT, "%.1f%%", share) + ") · " + tier.getDisplayName())
                            .withColor(tierBorder(tier)));
            graphics.text(this.font, statsHeader, innerX, headerY, COLOR_TEXT, false);

            // Relative usage bar compared against the most pressed key
            int barY = headerY + 11;
            int barH = 4;
            graphics.fill(innerX, barY, innerX + innerW, barY + barH, 0xFF1E242E);
            if (presses > 0 && this.statsSnapshot.maxCount() > 0) {
                int filled = Math.max(2, (int) Math.round((presses * (double) innerW) / this.statsSnapshot.maxCount()));
                graphics.fill(innerX, barY, innerX + filled, barY + barH, tierBorder(tier));
            }
            listTop = barY + 8;
        } else {
            String statusLabel = switch (info.status()) {
                case FREE -> "FREE";
                case SINGLE -> "BOUND (1)";
                case CONTEXT_SEPARATED -> "CONTEXT-SAFE (" + info.bindings().size() + ")";
                case CONFLICT -> "CONFLICT (" + info.bindings().size() + ")";
            };

            Component header = Component.literal("Key: ")
                    .withColor(COLOR_MUTED)
                    .append(this.selectedKey.getDisplayName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal("  —  " + statusLabel).withColor(statusBorder(info.status())));
            if (KeyConflictAnalyzer.isProtectedKey(this.selectedKey)) {
                header = header.copy().append(Component.literal("  [Protected]").withColor(PROTECTED_BADGE));
            }
            graphics.text(this.font, header, innerX, headerY, COLOR_TEXT, false);
            listTop = headerY + 14;
        }

        int listBottom = this.inspectorY + this.inspectorHeight - 4;
        int visibleHeight = Math.max(0, listBottom - listTop);

        if (info.bindings().isEmpty()) {
            graphics.text(this.font,
                    Component.translatable("savemykeys.inspector.unbound_key"),
                    innerX, listTop + 4, FREE_BORDER, false);
            return;
        }

        int totalContentH = info.bindings().size() * ROW_HEIGHT;
        int maxScroll = Math.max(0, totalContentH - visibleHeight);
        this.inspectorScroll = Math.max(0, Math.min(this.inspectorScroll, maxScroll));

        graphics.enableScissor(innerX, listTop, innerX + innerW, listBottom);
        int rowY = listTop - this.inspectorScroll;

        for (KeyMapping mapping : info.bindings()) {
            if (rowY + ROW_HEIGHT >= listTop && rowY <= listBottom) {
                boolean isVanilla = KeyConflictAnalyzer.isVanillaMapping(mapping, this.options);
                String modName = KeyConflictAnalyzer.getModDisplayName(mapping);
                String action = KeyConflictAnalyzer.getActionDisplayName(mapping);
                String category = KeyConflictAnalyzer.getCategoryDisplayName(mapping);

                int rowBg = isVanilla ? 0x55293A52 : 0x55302838;
                graphics.fill(innerX, rowY, innerX + innerW, rowY + ROW_HEIGHT - 2, rowBg);

                int unbindW = 20;
                int rebindW = 50;
                int buttonsW = unbindW + rebindW + 6;
                int rebindX = innerX + innerW - buttonsW;
                int unbindX = innerX + innerW - unbindW - 2;
                int btnY = rowY + 2;
                int btnH = ROW_HEIGHT - 6;

                int maxLabelW = Math.max(40, rebindX - innerX - 8);
                String textLine = "[" + modName + "] " + action + "  [" + KeyConflictAnalyzer.formatContextBadge(mapping, this.options) + "] · " + category;
                if (this.font.width(textLine) > maxLabelW) {
                    textLine = this.font.plainSubstrByWidth(textLine, maxLabelW - 6) + "...";
                }
                graphics.text(this.font, textLine, innerX + 4, rowY + 6,
                        isVanilla ? 0xFFCFE4FF : COLOR_TEXT, false);

                // Rebind mini-button
                boolean overRebind = mouseX >= rebindX && mouseX < rebindX + rebindW
                        && mouseY >= btnY && mouseY < btnY + btnH && mouseY >= listTop && mouseY < listBottom;
                drawCard(graphics, rebindX, btnY, rebindW, btnH,
                        overRebind ? 0xFF3E5A80 : 0xFF283A52, overRebind ? 0xFF8AB8F0 : 0xFF4D6A90);
                graphics.centeredText(this.font, "Rebind", rebindX + rebindW / 2, btnY + 4, COLOR_TEXT);
                if (rowY >= listTop - ROW_HEIGHT && rowY < listBottom) {
                    this.inspectorHitboxes.add(new ActionHitbox(rebindX, btnY, rebindW, btnH, mapping, false));
                }

                // Unbind mini-button
                boolean overUnbind = mouseX >= unbindX && mouseX < unbindX + unbindW
                        && mouseY >= btnY && mouseY < btnY + btnH && mouseY >= listTop && mouseY < listBottom;
                drawCard(graphics, unbindX, btnY, unbindW, btnH,
                        overUnbind ? 0xFF8F2D30 : 0xFF5A2022, overUnbind ? 0xFFF2797C : 0xFF9C4043);
                graphics.centeredText(this.font, "×", unbindX + unbindW / 2, btnY + 4, COLOR_TEXT);
                if (rowY >= listTop - ROW_HEIGHT && rowY < listBottom) {
                    this.inspectorHitboxes.add(new ActionHitbox(unbindX, btnY, unbindW, btnH, mapping, true));
                }
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();

        if (maxScroll > 0) {
            int barX = innerX + innerW - 2;
            int barH = Math.max(12, visibleHeight * visibleHeight / totalContentH);
            int barY = listTop + (visibleHeight - barH) * this.inspectorScroll / maxScroll;
            graphics.fill(barX, barY, barX + 2, barY + barH, 0xAA9AA7B8);
        }
    }

    private void drawKeyTooltip(GuiGraphicsExtractor graphics, InputConstants.Key key, int mouseX, int mouseY) {
        KeyConflictAnalyzer.KeyInfo info = this.snapshot.getInfo(key);
        List<Component> lines = new ArrayList<>();
        lines.add(key.getDisplayName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (this.viewMode == ViewMode.STATISTICS) {
            long presses = this.statsSnapshot.getCount(key);
            double share = this.statsSnapshot.getSharePercent(key);
            KeyUsageStats.FrequencyTier tier = this.statsSnapshot.getTier(key);
            lines.add(Component.literal(presses + " presses (" + String.format(Locale.ROOT, "%.1f%%", share) + ")")
                    .withColor(tierBorder(tier)));
            lines.add(Component.literal("Frequency: " + tier.getDisplayName()).withColor(COLOR_MUTED));
        }
        if (info.bindings().isEmpty()) {
            lines.add(Component.literal("Free / Unbound").withColor(FREE_BORDER));
        } else {
            int limit = Math.min(info.bindings().size(), 6);
            for (int i = 0; i < limit; i++) {
                KeyMapping m = info.bindings().get(i);
                String badge = KeyConflictAnalyzer.formatContextBadge(m, this.options);
                lines.add(Component.literal("• [" + KeyConflictAnalyzer.getModDisplayName(m) + "] "
                        + KeyConflictAnalyzer.getActionDisplayName(m) + " (" + badge + ")")
                        .withColor(this.viewMode == ViewMode.STATISTICS ? COLOR_TEXT : statusBorder(info.status())));
            }
            if (info.bindings().size() > limit) {
                lines.add(Component.literal("...and " + (info.bindings().size() - limit) + " more (click to inspect)")
                        .withColor(COLOR_MUTED));
            }
        }
        graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.rebindingTarget != null) {
            InputConstants.Key mouseKey = InputConstants.Type.MOUSE.getOrCreate(event.button());
            applyManualRebind(this.rebindingTarget, mouseKey);
            return true;
        }

        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }

        for (ActionHitbox hitbox : this.inspectorHitboxes) {
            if (hitbox.contains(event.x(), event.y())) {
                if (hitbox.unbind()) {
                    applyManualRebind(hitbox.mapping(), InputConstants.UNKNOWN);
                } else {
                    this.rebindingTarget = hitbox.mapping();
                    this.statusBanner = null;
                }
                return true;
            }
        }

        if (this.hoveredKey != null) {
            this.selectedKey = this.hoveredKey;
            this.inspectorScroll = 0;
            this.statusBanner = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.inspectorX && mouseX <= this.inspectorX + this.inspectorWidth
                && mouseY >= this.inspectorY && mouseY <= this.inspectorY + this.inspectorHeight) {
            this.inspectorScroll -= (int) Math.round(scrollY * 18.0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.rebindingTarget != null) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                this.rebindingTarget = null;
                this.statusBanner = "Rebind cancelled";
                this.statusColor = COLOR_MUTED;
            } else {
                applyManualRebind(this.rebindingTarget, InputConstants.getKey(event));
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void applyManualRebind(KeyMapping mapping, InputConstants.Key newKey) {
        KeybindBackupManager.captureUndoSnapshot(this.options);
        mapping.setKey(newKey);
        KeyMapping.resetMapping();
        this.options.save();
        this.rebindingTarget = null;
        if (InputConstants.UNKNOWN.equals(newKey)) {
            this.statusBanner = "Unbound " + KeyConflictAnalyzer.getActionDisplayName(mapping);
        } else {
            this.statusBanner = "Bound " + KeyConflictAnalyzer.getActionDisplayName(mapping)
                    + " → " + newKey.getDisplayName().getString();
            this.selectedKey = newKey;
        }
        this.statusColor = FREE_BORDER;
        refreshAnalysis();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.lastScreen);
        }
    }

    private static int tierBg(KeyUsageStats.FrequencyTier tier) {
        return switch (tier) {
            case NEVER -> NEVER_BG;
            case RARE -> CONFLICT_BG;
            case MEDIUM -> CONTEXT_BG;
            case FREQUENT -> FREE_BG;
        };
    }

    private static int tierBorder(KeyUsageStats.FrequencyTier tier) {
        return switch (tier) {
            case NEVER -> NEVER_BORDER;
            case RARE -> CONFLICT_BORDER;
            case MEDIUM -> CONTEXT_BORDER;
            case FREQUENT -> FREE_BORDER;
        };
    }

    private static int statusBg(KeyConflictAnalyzer.KeyStatus status) {
        return switch (status) {
            case FREE -> FREE_BG;
            case SINGLE -> SINGLE_BG;
            case CONTEXT_SEPARATED -> CONTEXT_BG;
            case CONFLICT -> CONFLICT_BG;
        };
    }

    private static int statusBorder(KeyConflictAnalyzer.KeyStatus status) {
        return switch (status) {
            case FREE -> FREE_BORDER;
            case SINGLE -> SINGLE_BORDER;
            case CONTEXT_SEPARATED -> CONTEXT_BORDER;
            case CONFLICT -> CONFLICT_BORDER;
        };
    }

    private static int brighten(int argb, int delta) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + delta);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + delta);
        int b = Math.min(255, (argb & 0xFF) + delta);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Draws a crisp 1px chamfered rounded rectangle using only {@link GuiGraphicsExtractor#fill}.
     */
    static void drawCard(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int bg, int border) {
        if (w < 4 || h < 4) {
            graphics.fill(x, y, x + w, y + h, bg);
            return;
        }
        // Border edges (chamfered corners)
        graphics.fill(x + 1, y, x + w - 1, y + 1, border);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        graphics.fill(x, y + 1, x + 1, y + h - 1, border);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
        // Inner fill
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
    }
}
