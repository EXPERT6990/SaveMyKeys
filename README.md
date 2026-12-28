# SaveMyKeys

Visual, color-coded keyboard heatmap, key usage statistics, and safe Smart Auto-Resolve tool for Minecraft's Controls screen (`KeyBindsScreen`).

* **100% Client-Side:** Zero server installation required; zero packets sent; safe on vanilla SMPs.
* **Minecraft Version:** `26.3` (Java `25`, Official Mojang names / unobfuscated)
* **Loaders:** Fabric, Quilt (native `fabric.mod.json` compatibility with zero extra API dependencies), and NeoForge.
* **License:** MIT

## Features

- **Keybind Heatmap (`Heatmap` button in Controls):**
  - Color-coded **TKL (87-key)** and **Compact (60%)** QWERTY layouts.
  - **Green:** Free / unbound · **Blue:** Single binding · **Yellow:** Context-safe (`F3+Debug`, `UI`/`Inv`, `Creative`, `Spectator`, NeoForge `Ctrl+`/`Shift+`/`Alt+`) · **Red:** Direct conflict.
  - Hover tooltips and a scrollable **Key Inspector Panel** with inline **Rebind** (`ESC` cancels), **Unbind**, mod display names, and context badges.
- **Smart Auto-Resolve + Backup / Undo:**
  - Reassigns only conflicting *mod* keybinds (never touches core vanilla keys).
  - Preview diff screen with per-row toggles before applying.
  - Automatic `options.txt.bak` + timestamped backups under `config/savemykeys/backups/` + 1-click **Undo Last** / **Restore Backup**.
- **Key Usage Statistics (`Heatmap → Stats`):**
  - Tracks fresh in-world key presses (ignores key repeats and chat/UI typing).
  - Same keyboard layout recolored by usage frequency: **Green** (Most Used), **Yellow** (Medium), **Red** (Extremely Rare), **Slate** (Never Pressed / `0`), showing compact counts on keys plus exact counts, `%` share, and relative bars in the Inspector.
  - Saved automatically to `config/savemykeys/key_stats.json` with a 2-click **Reset Stats** button.

## Project Structure

This repository follows the MultiLoader-Template pattern:

- `common/` — Shared logic, UI screens, backup/auto-resolver, key usage stats, Mixins, language files, and icon.
- `fabric/` — Fabric & Quilt entrypoint and `fabric.mod.json` (`net.fabricmc.fabric-loom`, no-remap).
- `neoforge/` — NeoForge client entrypoint and `META-INF/neoforge.mods.toml` (`net.neoforged.moddev`).
- `buildSrc/` — Shared Gradle convention plugins (`multiloader-common`, `multiloader-loader`).
- `scripts/generate_icon.py` — Deterministic, non-AI Pillow vector generator for `icon.png`.

## Building from Source

Requires **Java 25**.

```bash
./gradlew build
```

Output jars:
- **Fabric & Quilt:** `fabric/build/libs/savemykeys-fabric-26.3-0.1.0.jar`
- **NeoForge:** `neoforge/build/libs/savemykeys-neoforge-26.3-0.1.0.jar`

## Icon Provenance (Modrinth Compliance)

`common/src/main/resources/assets/savemykeys/icon.png` is a **100% code-generated geometric vector icon** (no AI generation), reproducible via:

```bash
python3 scripts/generate_icon.py
```

## Notes on Mod ID

The display name is **SaveMyKeys** and the technical `mod_id` is lowercase **`savemykeys`** to satisfy Fabric, Quilt, and NeoForge loader validation rules.

## Publishing Checklist

1. Create a public GitHub repository and push `main` (`gh repo create SaveMyKeys --public --source=. --push`).
2. Tag a release (e.g. `v0.1.0`) and attach both `savemykeys-fabric-26.3-0.1.0.jar` and `savemykeys-neoforge-26.3-0.1.0.jar`.
3. On Modrinth / CurseForge:
   - Upload `savemykeys-fabric-26.3-0.1.0.jar` tagged for **Fabric + Quilt** (`26.3`, Client-only).
   - Upload `savemykeys-neoforge-26.3-0.1.0.jar` tagged for **NeoForge** (`26.3`, Client-only).
   - Upload `common/src/main/resources/assets/savemykeys/icon.png`.
