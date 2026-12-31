---
navigation:
  title: Monitor and GUI
  position: 50
  icon: advanced_matrix_monitor_core
item_ids:
  - gtai:advanced_matrix_monitor_core
  - gtai:advanced_matrix_monitor_core_extend
---

# Monitor and GUI

**Right-click any matrix frame or matrix glass** to open the UI. It does not open while the structure is
unformed (and does not swallow normal block placement), so finish the build first.

There are two tabs; click the labels on the left or press `Tab` to switch.

## Info tab (extended monitors only)

<ItemImage id="advanced_matrix_monitor_core_extend" scale="2" />

Only the extended monitor (`_extend`) has an info tab; a plain monitor just shows a one-line hint. From
top to bottom the tab shows:

| Section | Content |
| --- | --- |
| AE network | Connected or not, channel usage (linked/required), channel nodes, frame ports |
| Pattern providers | Equivalents, available equivalents, slot usage, overloaded count |
| Processing cores | Listed per "process + voltage", running / total budget, over-limit entries separated |
| Speed cores | Listed per voltage, occupied / total |
| Transformers | Count per voltage, whether an active transformer is present |
| Cleanroom | Present, usable, filter type and counts |
| Runtime | Tasks (running/paused), EU/t, hatch buffer, offline buffer entries, parallel and speed-core usage |

Runtime data refreshes every 10 ticks; structure and inventory changes refresh immediately. This keeps
opening the UI from rebuilding the whole info tree every tick.

## Pattern tab

The pattern tab is the matrix's **only** storage: 9 columns × 4 visible rows, with a scrollbar on the right.
Capacity = pattern provider equivalents × slots per core (default 9):

| Providers in the structure | Pattern capacity |
| --- | --- |
| 1 normal | 9 |
| 1 extended (equivalent 2) | 18 |
| 3 normal | 27 |

Rules:

- Only **this family's** encoded patterns go in (an assembly matrix only takes assembly patterns; other
  families are rejected by the slot);
- A slot **always holds exactly 1 pattern** — no stacking;
- AE2 native processing/crafting patterns cannot go in;
- Patterns encoded through JEI first land in the terminal's output slot; move them into the monitor yourself.

## Red overlay: patterns that cannot run

A slot whose pattern cannot run gets a light red overlay and a tooltip explaining why. Common reasons:

| Tooltip | Meaning |
| --- | --- |
| Matrix not formed | Structure incomplete, or currently being re-checked |
| Not a matrix pattern | An AE2 native pattern was inserted |
| Pattern does not match matrix type | Family mismatch |
| Recipe missing or invalid | The recipe recorded by the pattern no longer exists on the server |
| Matrix does not support this process | The recipe type has no matching processing-core type |
| Missing a processing core that can run this pattern | No core of that process, its voltage was filtered out, or every matching core is below the recipe tier |
| Needs a usable cleanroom | The recipe requires a cleanroom and the matrix has none/one that is unusable |
| Cleanroom type mismatch | Filter type differs from what the recipe wants |
| Matrix voltage too low | Recipe EU tier is above the matrix level |
| Not enough channels: this provider core is overloaded | Slot beyond the available capacity |
| Pattern outdated: re-encode | Pattern from an older version; the output contract changed |

These decisions depend only on **structure and recipe**, never on energy or channels, so they do not
flicker red when power drops.

## Data persistence

- The monitor writes structure details, pattern inventory and runtime state into its block-entity NBT;
- **Breaking the monitor drops the stored patterns into the world** — they never vanish with the block;
- After the structure breaks, data is kept for 600 ticks; rebuild in time and it keeps working, otherwise it
  is cleared (patterns are dropped first);
- Structure details **never enter the block-update packet**, so clients do not receive a huge sync payload
  for big structures.
