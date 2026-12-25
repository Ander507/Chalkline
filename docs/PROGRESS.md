# Progress

Updated 25 December 2026. Works on Minecraft 26.4.1 with Fabric and NeoForge. Nothing is published, and there is no remote repository.

## Done
- Core: marks, routes, sequences, profiles, groups, notes, practice, undo, storage with backups, import and export
- Interface: 13 pages, style wheel, HUD
- Mark renderer redesign: eight styles, joined shapes, own pixel icons ([numbers](BENCHMARKS.md))
- Waypoints ([guide](WAYPOINTS.md)): model, storage, undo, import and export, labels, manager, settings, six keys
- English and Danish, with a test that fails when a text is missing
- 51 unit tests in `core`, and in-game scenarios on both loaders ([what was run](COMPATIBILITY.md))

## Next
1. Older versions, one generation at a time: 26.3, 26.2, 26.1, then 1.21.11 down to 1.21
2. Tests with Sodium, Iris and a shader pack, on a local server, and with the other mods on the list
3. Mod icon and banner
4. README, FAIR_PLAY, PRIVACY, SECURITY, CONTRIBUTING, CHANGELOG, format of `.chalkline` files, architecture
5. `LICENSE` is a placeholder. MPL-2.0 is the plan; the owner decides before anything goes public
6. Website pages, GitHub Actions, release pipeline, store texts
7. Independent reviews, then a release candidate

## Good to know
- Code that depends on the Minecraft version is in `minecraft/src/<generation>`, `fabric/src/<generation>` and `neoforge/src/<generation>`; `v26_4` is the only one
- Run a scenario: `./gradlew :fabric:runClientGameTest -Ploader=fabric -Pscenario=waypoints -Psize=1920x1080`, or
  `./gradlew :neoforge:runSelftest -Ploader=neoforge -Pscenario=waypoints`. Others: `scene`, `marks`, `places`, `motion`, `bench`, `waypoint-bench`
- In Fabric's harness client and server take turns, so a scenario must never wait for the server on the client thread
- Icons are in `glyphs.txt`; run `python tools/mark_atlas.py` after a change
- Labels are drawn by `LabelRenderer` in their own depth-tested pipeline, laid out by `WaypointLayer`
