<p align="center"><img src="branding/icon/icon-256.png" width="128" height="128" alt="Chalkline icon: a block outlined in chalk"></p>

# Chalkline

**Mark. Plan. Execute.**

Chalkline is a client-side Minecraft mod for drawing your own marks in the world: outlines, symbols, numbers, routes, step-by-step sequences and waypoints. It was made for planning traps and works just as well for builds and farms.

You place every mark yourself. Chalkline never looks for anything in the world for you, and terrain hides the marks like it hides blocks. See [Fair play](FAIR_PLAY.md).

> [!NOTE]
> Not released yet. There is no download outside this repository.

![Waypoints in a forest](docs/images/waypoints-standard.png)

## What it does

- Marks a block, a face, a point, a symbol or a number, in eight styles
- Joins marks of the same kind that touch into one shape
- Routes, and sequences you step through with a key
- [Waypoints](docs/WAYPOINTS.md) with icons, folders and distance
- Profiles and groups, notes, attempt counter and stopwatch
- Recording mode that hides the marks or only the coordinates
- Export and import, with coordinates hidden unless you ask for them
- English and Danish

## Versions

One file per loader and Minecraft version, for Fabric and NeoForge. What has been run in a real client and what has only been compiled is in [Compatibility](docs/COMPATIBILITY.md).

Fabric needs [Fabric API](https://modrinth.com/mod/fabric-api). NeoForge needs nothing else.

## Start

Press <kbd>J</kbd> to mark the block you look at, hold <kbd>Left Alt</kbd> for the style wheel and press <kbd>I</kbd> for the menu. All keys are in Minecraft's own Controls screen.

## Build

```sh
./gradlew build                          # newest version, both loaders
./gradlew build -Ptarget=1.21.11         # another target from versions.json
```

More in [Building](docs/BUILDING.md) and [Architecture](docs/ARCHITECTURE.md).

## More

[Privacy](PRIVACY.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md) · [File format](docs/FORMAT.md)

The code is under the [Mozilla Public License 2.0](LICENSE). The name, icon and artwork are not; see [Licensing](docs/LICENSING.md).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
