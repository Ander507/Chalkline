<p align="center"><img src="branding/icon/icon-256.png" width="128" height="128" alt="Chalkline icon: a block outlined in chalk"></p>

<h1 align="center">Chalkline</h1>

<p align="center"><b>Mark. Plan. Execute.</b><br>Draw your own marks in the Minecraft world.</p>

<p align="center">
  <a href="https://modrinth.com/mod/chalkline"><b>Modrinth</b></a> &nbsp;|&nbsp;
  <a href="https://www.curseforge.com/projects/1904263"><b>CurseForge</b></a> &nbsp;|&nbsp;
  <a href="https://github.com/Ander507/Chalkline/releases"><b>GitHub downloads</b></a> &nbsp;|&nbsp;
  <a href="https://ander507.dev/docs/chalkline"><b>Documentation</b></a> &nbsp;|&nbsp;
  <a href="https://ander507.dev/docs/chalkline/getting-started/first-marks"><b>First marks</b></a> &nbsp;|&nbsp;
  <a href="https://github.com/Ander507/Chalkline/issues"><b>Report a problem</b></a>
</p>

![A trap marked with outlines, numbers, labels and a route](docs/images/trap.webp)

Chalkline is a client-side mod for Fabric and NeoForge. Mark blocks, number the steps of a plan, connect them to a route and save places as waypoints. It was made for planning traps and works just as well for builds and farms.

**You place every mark yourself.** Chalkline does not search the world, show players or creatures, or draw through walls. Servers decide for themselves which mods they allow, so read their rules first. More in [Fair play](https://ander507.dev/docs/chalkline/multiplayer/fair-play).

## Features

| | |
|---|---|
| [Marks](https://ander507.dev/docs/chalkline/features/markers) | Blocks, faces, points, symbols and numbers. Marks of the same kind that touch join into one shape |
| [Styles](https://ander507.dev/docs/chalkline/features/styles) | Eight outlines, your own colours and labels, and a wheel to switch quickly |
| [Routes](https://ander507.dev/docs/chalkline/features/routes) | Lines from point to point, with arrows or numbers |
| [Sequences](https://ander507.dev/docs/chalkline/features/sequences) | A plan you step through with a key |
| [Waypoints](https://ander507.dev/docs/chalkline/features/waypoints) | Your own places, with icon, folder and distance |
| [Profiles](https://ander507.dev/docs/chalkline/features/profiles) | Keep different plans apart |
| [Notes and practice](https://ander507.dev/docs/chalkline/features/practice) | Notes, attempt counter and stopwatch |
| [Recording mode](https://ander507.dev/docs/chalkline/features/recording) | Hides your marks, or only the coordinates |
| [Sharing](https://ander507.dev/docs/chalkline/features/sharing) | Export and import, with coordinates left out unless you want them |

The mod is in English and Danish.

| Style wheel | Menu |
|---|---|
| ![The style wheel open over a marked trap](docs/images/wheel.webp) | ![The styles page of the menu](docs/images/menu.webp) |

![The eight outline styles next to each other](docs/images/outlines.webp)

## Install

1. Install [Fabric](https://fabricmc.net/use/installer/) or [NeoForge](https://neoforged.net/) for your Minecraft version.
2. Download the file for your loader and version from [Modrinth](https://modrinth.com/mod/chalkline), [CurseForge](https://www.curseforge.com/projects/1904263) or [GitHub](https://github.com/Ander507/Chalkline/releases).
3. Put it in the `mods` folder. On Fabric, add [Fabric API](https://modrinth.com/mod/fabric-api) too.

Chalkline runs on Minecraft 1.21 to 26.4.1. Which file fits which version is in [Supported versions](https://ander507.dev/docs/chalkline/getting-started/supported-versions), and the [installation guide](https://ander507.dev/docs/chalkline/getting-started/installation) has every step.

> [!NOTE]
> Modrinth and CurseForge are still reviewing Chalkline, so those pages open when it is approved. Until then, use GitHub.
>
> 1.0.0-rc.1 is a test version. Please [report](https://github.com/Ander507/Chalkline/issues) what does not work.

## Keys

| Key | What it does |
|---|---|
| <kbd>J</kbd> | Marks the block you look at, or removes the mark |
| <kbd>Left Alt</kbd> | Hold it for the style wheel |
| <kbd>I</kbd> | Opens the menu |

You can change them in Minecraft's Controls screen. [All keys](https://ander507.dev/docs/chalkline/configuration/keys)

## Help

- [Troubleshooting](https://ander507.dev/docs/chalkline/technical/troubleshooting)
- [Settings](https://ander507.dev/docs/chalkline/configuration/settings)
- [Where your files are](https://ander507.dev/docs/chalkline/technical/files)
- [Privacy](https://ander507.dev/docs/chalkline/multiplayer/privacy): no accounts, ads or telemetry

## For developers

```sh
./gradlew build                          # newest version, both loaders
./gradlew build -Ptarget=1.21.11         # another target from versions.json
```

[Building](docs/BUILDING.md), [Architecture](docs/ARCHITECTURE.md), [File format](docs/FORMAT.md), [What was tested](docs/COMPATIBILITY.md), [Contributing](CONTRIBUTING.md), [Security](SECURITY.md), [Changelog](CHANGELOG.md)

## License

The code is under the [MIT License](LICENSE). The name, icon and artwork are not; see [Licensing](docs/LICENSING.md).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
