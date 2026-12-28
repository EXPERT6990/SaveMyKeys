# SaveMyKeys

Visual, color-coded keyboard heatmap and safe Smart Auto-Resolve tool for Minecraft's Controls screen (`KeyBindsScreen`).

* **100% Client-Side:** Zero server installation required; zero packets sent; safe on vanilla SMPs.
* **Minecraft Version:** `26.3` (Java `25`, unobfuscated)
* **Loaders:** Fabric, Quilt (via native `fabric.mod.json` compatibility with zero extra API dependencies), and NeoForge.
* **License:** MIT

## Project Structure

This repository follows the MultiLoader-Template pattern:

- `common/` — Shared mod logic, UI screens, backup/auto-resolver, Mixins, and resources (compiled in ModDevGradle vanilla mode).
- `fabric/` — Fabric & Quilt entrypoint and `fabric.mod.json` (uses `net.fabricmc.fabric-loom`, no-remap).
- `neoforge/` — NeoForge client entrypoint and `META-INF/neoforge.mods.toml` (uses `net.neoforged.moddev`).
- `buildSrc/` — Shared Gradle convention plugins (`multiloader-common`, `multiloader-loader`).

## Development

Requires **Java 25** and **Gradle 9.8+**.

```bash
# Build all loaders (common, fabric/quilt, neoforge)
gradle build

# Launch clients
gradle :fabric:runClient
gradle :neoforge:runClient
```

## Notes on Mod ID

The display name is **SaveMyKeys** and the technical `mod_id` is lowercase **`savemykeys`** to satisfy Fabric, Quilt, and NeoForge loader validation rules.

## Spec & Roadmap

See [keybind_conflict_resolver_spec.md](keybind_conflict_resolver_spec.md) for the full feature specification.
