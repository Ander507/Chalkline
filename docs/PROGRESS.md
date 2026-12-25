# Progress

Updated 25 December 2026. Runs on Minecraft 1.21 to 26.4.1 with Fabric and NeoForge. **1.0.0-rc.1: all 20 files were uploaded to CurseForge and Modrinth on 25 December 2026. Still to do: review by both stores, publishing the GitHub draft, and a test in a normal launcher.** The code is public at https://github.com/Ander507/Chalkline.

## Done

- Core: marks, routes, sequences, profiles, groups, notes, practice, undo, storage with backups, import and export
- Interface: 13 pages, style wheel, HUD, English and Danish
- Mark renderer: eight styles, joined shapes, own pixel icons ([numbers](BENCHMARKS.md)); [waypoints](WAYPOINTS.md)
- All versions, ten files for each loader ([what was run](COMPATIBILITY.md))
- Icon, README, policy files, issue and pull request templates, format and architecture documents
- GitHub Actions for builds and releases, and the publishing build in `publish/` ([Releasing](RELEASING.md)). The first upload reached CurseForge, but Modrinth refused the address `chalkline` because it wants the project ID. The ID is now the variable `MODRINTH_ID`, and a run can be limited to one store
- [Store text](STORE.md)
- Docs for the website: 20 pages, online since 25 December 2026 at https://ander507.dev/docs/chalkline, marked as not released yet

## Next

1. Owner: look at icon and store text, create the store projects ([steps](RELEASING.md#before-the-first-release))
2. Tests on a local server, and with Sodium, Iris and a shader pack, then the other mods on the list
3. Install the finished jars in a normal launcher, one per loader at least
4. Independent reviews, then the release candidate
5. A wide banner for the README and the stores

## Good to know
- Code that depends on the Minecraft version: see [Architecture](ARCHITECTURE.md). `versions.json` is the one list of targets, generations and verified versions
- Run a scenario: `./gradlew :fabric:runClientGameTest -Ploader=fabric -Pscenario=waypoints -Psize=1920x1080`, or
  `./gradlew :neoforge:runSelftest -Ploader=neoforge -Pscenario=waypoints`. Others: `scene`, `marks`, `places`, `motion`, `bench`, `waypoint-bench`
- In Fabric's harness client and server take turns, so a scenario must never wait for the server on the client thread
- Icons are in `glyphs.txt`; run `python tools/mark_atlas.py` after a change
- Labels are drawn by `LabelRenderer` in their own depth-tested pipeline, laid out by `WaypointLayer`
- Tests must not disturb whoever is at the computer. Mixins in `harness/` (and one in `neoforge/selftest`) keep the window hidden and the mouse free. After an update of Minecraft or NeoForge, check that this still holds before running tests in the background
- NeoForge up to 21.4 needs `modLoader` and `loaderVersion` in `neoforge.mods.toml`. Without them it leaves the mod out and says nothing
