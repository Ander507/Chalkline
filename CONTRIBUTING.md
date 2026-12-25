# Contributing

Read [Fair play](FAIR_PLAY.md) first. Features on that list are not accepted.

## Before you start

Open an issue for anything bigger than a small fix, so that the work is not wasted.

## Working on the code

- [Building](docs/BUILDING.md) explains the targets and the in-game tests.
- [Architecture](docs/ARCHITECTURE.md) explains where things belong. `core` must not use Minecraft classes.
- Both loaders get the same features.
- Every text needs an English and a Danish version. A test fails when one is missing.
- Run `./gradlew :core:test` and build at least the newest target.
- Say in the pull request which versions and loaders you started the game with. Compiled is not tested.

Do not add screenshots, logs or files with server addresses, coordinates or names in them.

## Rights

Contributions are under the licence of the repository. Only submit your own work. Do not add Minecraft textures or art made by others.
