# Waypoints

A waypoint is a named place you save yourself. It is separate from block marks, but it uses the same colours, icons,
profiles, undo history and files.

## Make one

| How | Result |
| --- | --- |
| *Quick waypoint here* key | Saves the block you stand on. The name is "Waypoint 1", "Waypoint 2" and so on. |
| *New waypoint...* key | Opens a form with the block you look at, or your own position. |
| Menu, **Waypoints**, **New waypoint** | The same form. Type any coordinates and pick a dimension. |

The six waypoint keys have no default binding, so they cannot clash with other mods. Set them under Options, Controls.

## What a label shows

| Mode | Contents |
| --- | --- |
| Icon, distance | `[icon] 128m` |
| With name | `[icon] Spawn Trap · 128m` |
| With coordinates | The same, with `x y z` on a second line |
| My choice | Icon, name, distance and coordinates each have a switch |

One waypoint can use another mode than the rest, and can have its own range.

Labels have the same size on screen at any distance. The nearest are placed first. When two would overlap, the one further
away shrinks to its icon, and disappears if the icon does not fit either. The setting *Most labels at once* limits the total.

## Terrain hides labels

Labels are depth tested against the world, like marks. A wall, a hill or a closed door hides them. There is no setting to draw them
through blocks. A place beyond the loaded terrain is drawn at the edge of it, in the right direction, so terrain in between
hides it as well.

Use the manager to read coordinates and distances for places you cannot see.

## Nether positions

*Add Nether twin* makes a second waypoint at the matching place in the other dimension, and *Copy Nether position* puts the
coordinates on the clipboard. X and Z are divided by 8 and rounded down, or multiplied by 8. Y stays the same. The game may build
the portal a little to the side. This happens only when you press the button.

## Organise

- **Kind** is a fixed list: place, base, trap, farm, portal, resources, danger, other.
- **Folder** is any name you type.
- **Profile** is optional. A waypoint in a profile is hidden, locked, copied, exported and deleted with it.
- **Lifetime** works as for marks: a number of minutes, until you leave, or forever.

## Turning waypoints off

Some servers do not allow waypoint mods. Turn off **Waypoints** in the settings: nothing is drawn, the keys only say that
waypoints are off, and what you saved is kept. Chalkline cannot know the rules of a server, so read them or ask.

## What it does not do

No waypoints at deaths, players, mobs or structures. No arrows or path finding. Nothing is sent to the server or to anyone else.
