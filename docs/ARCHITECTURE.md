# Architecture

| Folder | Contents |
| --- | --- |
| `core` | Marks, editing, storage, interface and geometry. Plain Java, no Minecraft classes |
| `minecraft` | Connects `core` to Minecraft. Shared by both loaders |
| `fabric`, `neoforge` | Starts the mod and hooks it into the loader's events |
| `harness` | Scenarios for the in-game tests. Not in the released files |

`core` is compiled into each file, so there is no library to install. There is no Architectury.

## In core

- `model`: marks, styles, profiles, routes, sequences, waypoints
- `edit`: the only way to change them, with undo
- `store`: files, backups, import and export
- `geom`: turns marks into vertices, and decides which waypoint labels are shown
- `ui`: menu, wheel and HUD, drawn on the small `Canvas` interface
- `app`: ties it together and asks for the outside world through `Platform`

## Many Minecraft versions

The code is written for the newest version, in the `main` folders. Older versions are generations in `versions.json`, newest first. A target takes each file from the nearest place that has it: its own generation folder, then newer generations, then `main`.

Each generation can also list text replacements for things that only changed name. They are applied to files that come from a newer generation. A file in a generation folder uses that generation's own names.

What changes most is kept in few files: `Gpu` (graphics), `FontGlyphs` (text in the world), `ScreenBase` (input) and `FabricHooks`/`NeoForgeHooks` (events).

`fabric_mixins` names a folder in `fabric/mixins` for versions where Fabric API has no event at the right moment.

## Drawing

Marks are drawn after solid terrain and entities and before water and glass, tested against the depth of the world, so blocks hide them. Marks are grouped in cells, and each visible cell is one draw call with positions relative to the cell, which keeps them exact far from the origin.
