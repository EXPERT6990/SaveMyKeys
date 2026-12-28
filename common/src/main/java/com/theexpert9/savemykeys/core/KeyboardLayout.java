package com.theexpert9.savemykeys.core;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Defines responsive ANSI QWERTY keyboard layouts (Compact 60% and TKL 87-key)
 * in relative unit coordinates so the renderer can scale smoothly to any viewport.
 */
public final class KeyboardLayout {

    public enum Mode {
        TKL("TKL"),
        COMPACT("60%");

        private final String shortLabel;

        Mode(String shortLabel) {
            this.shortLabel = shortLabel;
        }

        public String getShortLabel() {
            return shortLabel;
        }

        public Mode next() {
            return this == TKL ? COMPACT : TKL;
        }
    }

    public record KeyCap(InputConstants.Key key, String label, float x, float y, float width, float height) {
        public float centerX() {
            return x + width * 0.5f;
        }

        public float centerY() {
            return y + height * 0.5f;
        }
    }

    public record LayoutData(Mode mode, List<KeyCap> keys, float totalUnitsWidth, float totalUnitsHeight,
                             Map<InputConstants.Key, KeyCap> byKey) {
    }

    private static final LayoutData COMPACT_LAYOUT = buildLayout(Mode.COMPACT);
    private static final LayoutData TKL_LAYOUT = buildLayout(Mode.TKL);

    private KeyboardLayout() {
    }

    public static LayoutData get(Mode mode) {
        return mode == Mode.COMPACT ? COMPACT_LAYOUT : TKL_LAYOUT;
    }

    private static LayoutData buildLayout(Mode mode) {
        List<KeyCap> caps = new ArrayList<>();
        boolean includeTkl = mode == Mode.TKL;
        float rowY = 0f;

        if (includeTkl) {
            // Function row
            add(caps, InputConstants.KEY_ESCAPE, "ESC", 0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F1, "F1", 2.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F2, "F2", 3.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F3, "F3", 4.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F4, "F4", 5.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F5, "F5", 6.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F6, "F6", 7.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F7, "F7", 8.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F8, "F8", 9.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F9, "F9", 11.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F10, "F10", 12.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F11, "F11", 13.0f, rowY, 1.0f);
            add(caps, InputConstants.KEY_F12, "F12", 14.0f, rowY, 1.0f);

            add(caps, InputConstants.KEY_PRINTSCREEN, "PRT", 15.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_SCROLLLOCK, "SCR", 16.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_PAUSE, "PAU", 17.5f, rowY, 1.0f);
            rowY += 1.25f;
        }

        // Number row
        float x = 0f;
        x = addSeq(caps, x, rowY,
                InputConstants.KEY_GRAVE, "`", 1.0f,
                InputConstants.KEY_1, "1", 1.0f,
                InputConstants.KEY_2, "2", 1.0f,
                InputConstants.KEY_3, "3", 1.0f,
                InputConstants.KEY_4, "4", 1.0f,
                InputConstants.KEY_5, "5", 1.0f,
                InputConstants.KEY_6, "6", 1.0f,
                InputConstants.KEY_7, "7", 1.0f,
                InputConstants.KEY_8, "8", 1.0f,
                InputConstants.KEY_9, "9", 1.0f,
                InputConstants.KEY_0, "0", 1.0f,
                InputConstants.KEY_MINUS, "-", 1.0f,
                InputConstants.KEY_EQUALS, "=", 1.0f,
                InputConstants.KEY_BACKSPACE, "BKSP", 2.0f);
        if (includeTkl) {
            add(caps, InputConstants.KEY_INSERT, "INS", 15.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_HOME, "HOM", 16.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_PAGEUP, "PGU", 17.5f, rowY, 1.0f);
        }
        rowY += 1.0f;

        // Top alpha row (QWERTY)
        x = 0f;
        addSeq(caps, x, rowY,
                InputConstants.KEY_TAB, "TAB", 1.5f,
                InputConstants.KEY_Q, "Q", 1.0f,
                InputConstants.KEY_W, "W", 1.0f,
                InputConstants.KEY_E, "E", 1.0f,
                InputConstants.KEY_R, "R", 1.0f,
                InputConstants.KEY_T, "T", 1.0f,
                InputConstants.KEY_Y, "Y", 1.0f,
                InputConstants.KEY_U, "U", 1.0f,
                InputConstants.KEY_I, "I", 1.0f,
                InputConstants.KEY_O, "O", 1.0f,
                InputConstants.KEY_P, "P", 1.0f,
                InputConstants.KEY_LBRACKET, "[", 1.0f,
                InputConstants.KEY_RBRACKET, "]", 1.0f,
                InputConstants.KEY_BACKSLASH, "\\", 1.5f);
        if (includeTkl) {
            add(caps, InputConstants.KEY_DELETE, "DEL", 15.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_END, "END", 16.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_PAGEDOWN, "PGD", 17.5f, rowY, 1.0f);
        }
        rowY += 1.0f;

        // Home row (ASDF)
        addSeq(caps, 0f, rowY,
                InputConstants.KEY_CAPSLOCK, "CAPS", 1.75f,
                InputConstants.KEY_A, "A", 1.0f,
                InputConstants.KEY_S, "S", 1.0f,
                InputConstants.KEY_D, "D", 1.0f,
                InputConstants.KEY_F, "F", 1.0f,
                InputConstants.KEY_G, "G", 1.0f,
                InputConstants.KEY_H, "H", 1.0f,
                InputConstants.KEY_J, "J", 1.0f,
                InputConstants.KEY_K, "K", 1.0f,
                InputConstants.KEY_L, "L", 1.0f,
                InputConstants.KEY_SEMICOLON, ";", 1.0f,
                InputConstants.KEY_APOSTROPHE, "'", 1.0f,
                InputConstants.KEY_RETURN, "ENTER", 2.25f);
        rowY += 1.0f;

        // Bottom alpha row (ZXCV)
        addSeq(caps, 0f, rowY,
                InputConstants.KEY_LSHIFT, "SHIFT", 2.25f,
                InputConstants.KEY_Z, "Z", 1.0f,
                InputConstants.KEY_X, "X", 1.0f,
                InputConstants.KEY_C, "C", 1.0f,
                InputConstants.KEY_V, "V", 1.0f,
                InputConstants.KEY_B, "B", 1.0f,
                InputConstants.KEY_N, "N", 1.0f,
                InputConstants.KEY_M, "M", 1.0f,
                InputConstants.KEY_COMMA, ",", 1.0f,
                InputConstants.KEY_PERIOD, ".", 1.0f,
                InputConstants.KEY_SLASH, "/", 1.0f,
                InputConstants.KEY_RSHIFT, "RSHFT", 2.75f);
        if (includeTkl) {
            add(caps, InputConstants.KEY_UP, "^", 16.5f, rowY, 1.0f);
        }
        rowY += 1.0f;

        // Spacebar / modifier row (15.0u total)
        addSeq(caps, 0f, rowY,
                InputConstants.KEY_LCONTROL, "CTRL", 1.25f,
                InputConstants.KEY_LGUI, "SYS", 1.25f,
                InputConstants.KEY_LALT, "ALT", 1.25f,
                InputConstants.KEY_SPACE, "SPACE", 6.25f,
                InputConstants.KEY_RALT, "ALT", 1.25f,
                InputConstants.KEY_RGUI, "SYS", 1.25f,
                InputConstants.KEY_RCONTROL, "CTRL", 2.5f);
        if (includeTkl) {
            add(caps, InputConstants.KEY_LEFT, "<", 15.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_DOWN, "v", 16.5f, rowY, 1.0f);
            add(caps, InputConstants.KEY_RIGHT, ">", 17.5f, rowY, 1.0f);
        }
        rowY += 1.0f;

        float totalWidth = includeTkl ? 18.5f : 15.0f;
        Map<InputConstants.Key, KeyCap> byKey = new HashMap<>(caps.size());
        for (KeyCap cap : caps) {
            byKey.putIfAbsent(cap.key(), cap);
        }
        return new LayoutData(mode, Collections.unmodifiableList(caps), totalWidth, rowY,
                Collections.unmodifiableMap(byKey));
    }

    private static void add(List<KeyCap> caps, int keyCode, String label, float x, float y, float width) {
        caps.add(new KeyCap(InputConstants.Type.KEYBOARD.getOrCreate(keyCode), label, x, y, width, 1.0f));
    }

    private static float addSeq(List<KeyCap> caps, float startX, float y, Object... triples) {
        float x = startX;
        for (int i = 0; i < triples.length; i += 3) {
            int keyCode = (int) triples[i];
            String label = (String) triples[i + 1];
            float width = (float) triples[i + 2];
            add(caps, keyCode, label, x, y, width);
            x += width;
        }
        return x;
    }
}
