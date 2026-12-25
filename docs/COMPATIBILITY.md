# Compatibility

*Verified working* means: started in a real client, scenarios ran without errors and the screenshots were looked at. Only versions that reached it are in `verified` in `versions.json`, and only those are announced in a release.

| Minecraft | Fabric | NeoForge | File |
| --- | --- | --- | --- |
| 26.4.1 | Verified working | Verified working (NeoForge beta) | `mc26.4.1` |
| 26.4 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc26.4.1` |
| 26.3 | Verified working | Verified working | `mc26.3` |
| 26.2 | Verified working | Verified working | `mc26.2` |
| 26.1.2 | Verified working | Verified working | `mc26.1` |
| 26.1.1 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc26.1` |
| 26.1 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc26.1` |
| 1.21.11 | Verified working | Verified working | `mc1.21.11` |
| 1.21.10 | Verified working | Verified working | `mc1.21.10` |
| 1.21.9 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc1.21.10` |
| 1.21.8 | Verified working | Verified working | `mc1.21.8` |
| 1.21.7 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc1.21.8` |
| 1.21.6 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc1.21.8` |
| 1.21.5 | Verified working | Verified working | `mc1.21.5` |
| 1.21.4 | Verified working | Verified working | `mc1.21.4` |
| 1.21.3 | Verified working, short check | Verified working, short check | `mc1.21.4` |
| 1.21.2 | Verified working, short check | Verified working, short check (NeoForge beta) | `mc1.21.4` |
| 1.21.1 | Verified working | Verified working | `mc1.21.1` |
| 1.21 | Verified working, short check | Verified working, short check | `mc1.21.1` |

- **Full check** (`scene` and `waypoints`): block, face, point, symbol and number marks, behind water, glass and a wall, at far coordinates; placing a mark with the real key; the menu; waypoint labels in three styles, occlusion, night, crowding, recording mode, off switch; waypoint manager, form and delete question, in English and Danish; actions of the waypoint keys.
- **Short check** (`scene`): the same without the waypoints. The compiled code of these versions is the same, byte for byte, as in the file they share. The one exception is Fabric on 26.4, where the Mod Menu button is left out of the check.
- Fabric on 26.1 ran into the time limit once and passed when repeated. The reason was not found.
- The runs use the development environment. The finished jars were built from the same code but not installed in a normal launcher.

Only on 26.4.1:

| Check | Fabric | NeoForge |
| --- | --- | --- |
| Every mark style side by side, joined shapes | Yes | Yes |
| Eleven surroundings (snow, night, water, Nether, End and others) | Yes, before the last line adjustments | No |
| Marks while the camera moves, and at eight distances | Yes | No |

## Not tested

- On a server
- With any other mod: Sodium, Iris, shader packs, Litematica, MiniHUD, Xaero's maps, ReplayMod, Mod Menu and others
- On macOS or Linux; everything ran on Windows 11 with an NVIDIA card
