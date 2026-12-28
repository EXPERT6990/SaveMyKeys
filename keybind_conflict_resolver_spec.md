# Mod Spec: Visual Keybind Conflict Resolver & Heatmap

## 1. Overview
* **Concept:** A lightweight, 100% client-side Quality-of-Life (QoL) mod that adds a visual, color-coded keyboard heatmap directly inside Minecraft's Controls screen, along with a safe "Smart Auto-Resolve" tool for conflicting mod keybinds.
* **Target Audience:** Both vanilla+ and heavy modded players (especially those with 20+ mods colliding on `R`, `C`, `M`, `G`, `B`).
* **Platform & Loaders:** Client-side only. Multiloader (`common` + `fabric` + `neoforge`, with zero-extra-dependency Quilt compatibility via `fabric.mod.json`) targeting Minecraft `26.3` (Java `25`, Official Mojang names / unobfuscated).

## 2. The Problem It Solves
Players often install dozens of mods that bind to the same keys. Existing tools (like *Controlling*) help search and filter conflicts, **but still force the player to manually guess which keys are free** and resolve them one by one.

## 3. Core MVP Features
1. **Controls Screen Entry Button:** A clean button in the vanilla `KeyBindsScreen` labeled `Heatmap` / `Resolve Conflicts`.
2. **Color-Coded Visual Keyboard UI:**
   * Renders a clean QWERTY (optional compact/TKL layout) keyboard grid on screen.
   * **Green:** Free / unbound key.
   * **Gray / Blue:** Single binding (normal).
   * **Yellow:** Multiple bindings that are *safe/context-separated* (e.g., inventory-only vs. world-only, if detectable).
   * **Red:** Direct conflict (2+ active bindings on the same key).
3. **Key Inspector Panel:** Clicking or hovering a key shows every action bound to it (mod name, category, key name) with a quick "Rebind" button.
4. **Smart Auto-Resolve (Safe Mode):**
   * Reassigns **only** conflicting *mod* keybinds (never touches core vanilla movement/action keys like `W`, `A`, `S`, `D`, `Space`, `Shift`, `Ctrl`, `E`, `Q`, `Esc`, `1–9`).
   * Picks nearby unused keys or free function/punctuation keys.
   * Displays a **preview diff** before applying ("Move *Mod X: Open Map* from `M` → `J`").
5. **Automatic `options.txt` Backup:** Creates a timestamped backup (`options.txt.bak`) before any auto-resolve write, plus a 1-click **Undo / Restore** button.

## 4. Technical Architecture
* **Pure Client-Side:** Zero server installation required; zero packets sent; safe on strict vanilla SMPs.
* **Minecraft Hooks:**
  * Read bindings directly from `Minecraft.getInstance().options.keyMappings`.
  * Hook `KeyBindsScreen.addFooter()` via a shared Mixin in `common` to inject the Heatmap button.
  * Persist changes via `options.save()` and `KeyMapping.resetMapping()`.
* **UI Rendering:** Custom `Screen` subclass using `GuiGraphicsExtractor` (`extractRenderState`) for crisp rounded rectangles, hover tooltips, and responsive scaling across desktop resolutions and smaller screens (like Android launchers).
* **Data Structure:**
  ```text
  Map<InputConstants.Key, List<KeyMapping>> keyUsageMap
  ```
  Rebuild the map whenever the screen opens or a keybind changes.

## 5. Non-Goals (Keep MVP Clean)
* Do not replace or rewrite the entire vanilla `KeyBindsScreen`.
* Do not attempt to handle mouse-macro remapping or controller bindings in v1.

## 6. Suggested Build Order for Antigravity
1. Scaffold a client-only multiloader project (`common`, `fabric`/Quilt, `neoforge`) for Minecraft `26.3`.
2. Implement `KeyConflictAnalyzer` to group `options.keyMappings` by key code and detect conflicts.
3. Build `KeyboardHeatmapScreen` with a simple QWERTY layout map and color rendering.
4. Add the hover/click inspector list showing conflicting mods.
5. Add `KeybindBackupManager` (copies `options.txt`) + `SmartAutoResolver` with a preview confirmation screen.
6. Inject the entry button into `KeyBindsScreen` and test with 2–3 intentionally conflicting keybinds.