# Building

Gradle downloads what it needs, including JDK 21 and 25 when they are missing.

```sh
./gradlew build                     # the target named in gradle.properties, both loaders
./gradlew build -Ptarget=1.21.11    # a target from versions.json
./gradlew build -Ploader=fabric     # one loader only (fabric, neoforge or both)
./gradlew :core:test                # unit tests, without Minecraft
```

The files are in `fabric/build/libs` and `neoforge/build/libs`.

A target can cover several Minecraft versions, for example 26.1 to 26.1.2. `-Pmc=26.1.1` compiles and runs it against one of them.

## In-game tests

These start a real client, play a scenario and save screenshots. The window stays hidden and the mouse is left alone, so you can go on working; the mixins for that are in `harness/` and never part of a release. Look at the pictures: a run without errors does not prove that the marks are in the right place.

```sh
./gradlew :fabric:runClientGameTest -Pscenario=scene
./gradlew :neoforge:runSelftest -Pscenario=waypoints
```

Scenarios: `scene`, `marks`, `places`, `motion`, `waypoints`, `docs`, `bench`, `waypoint-bench`. On Fabric, `-Psize=1920x1080` sets the window size.

## Icons

`python tools/mark_atlas.py` packs the symbols after a change to `glyphs.txt`. `python branding/icon.py` draws the mod icon. Both need Pillow, the second also numpy.

## Publishing

See [Releasing](RELEASING.md).
