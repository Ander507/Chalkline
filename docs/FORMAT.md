# The .chalkline format

A `.chalkline` file is UTF-8 JSON. An empty one looks like this:

```json
{
  "format": "chalkline",
  "version": 1,
  "kind": "profile",
  "relative": true,
  "styles": [],
  "profiles": [],
  "groups": [],
  "markers": [],
  "routes": [],
  "sequences": [],
  "waypoints": [],
  "presets": [],
  "palettes": []
}
```

| Field | Meaning |
| --- | --- |
| `format` | Always `chalkline`. Other files are refused. |
| `version` | `1`. A file with a higher number is refused, with a message to update the mod. |
| `kind` | `profile`, `collection`, `waypoints`, `presets` or `palettes`. |
| `relative` | `true` when positions are counted from the corner of the selection. |
| `styles` | Looks used by the markers. A marker refers to one by its place in this list. |

Marks refer to their profile and group by id.

## Limits

| What | Most in one file |
| --- | --- |
| File size | 16 MB |
| Markers | 50,000 |
| Waypoints | 10,000 |
| Routes | 2,000 |
| Groups | 1,000 |
| Sequences | 1,000 |
| Styles | 500 |
| Profiles | 200 |
| Palettes | 100 |
| Nested levels | 32 |

Comments are not allowed. The reader checks size and nesting before it parses anything.
