---
navigation:
  title: Structure Rules
  position: 20
  icon: assembly_matrix_frame
item_ids:
  - gtai:assembly_matrix_frame
  - gtai:matrix_cleanroom
  - gtai:matrix_filter_casing
  - gtai:matrix_sterile_filter_casing
---

# Structure Rules

A matrix is an **axis-aligned solid cuboid**. Formation is pure geometry plus a block-content check —
there is no multiblock preview and no wrench. Placing or breaking any block makes nearby monitors
re-check the structure on their own.

## Size

| Item | Value |
| --- | --- |
| Minimum side length (shell included) | 3 |
| Maximum side length (shell included) | 16 |
| Shape | Cuboid; the three axis lengths may differ |

Sizes live in `config/gtai-common.toml` under `multiBlock.minSize / maxSize`, default 3..16.

## What each position accepts

| Position | Allowed blocks |
| --- | --- |
| **Corners (8)** | **Matrix frames only**; no hatch, glass or filter |
| **Edges (non-corner)** | Matrix frame or GT energy input hatch |
| **Flat faces** | Matrix frame, matrix glass, GT energy input hatch, filter casing |
| **Interior** | Any matrix interior block (cores / transformers / cleanroom / empty cores); **must be solid**, no air |

## Hard requirements

The structure only forms if all of these hold:

1. **Exactly one GT energy input hatch**, **HV or higher** (`lv`/`mv` hatches never form);
2. **Exactly one matrix monitor**, inside the structure, providing the matrix level;
3. **All shell frames share one family** — mixing assembly and material frames never forms;
4. **No air inside**, and no shell blocks (frames / glass / filters) or hatches in the interior;
5. **At most one cleanroom**;
6. A processing core's **process type must belong to the family** (see below).

## Family matching

The family is decided by the **shell frames** alone; the other blocks only express function:

| Block | Carries a family? | Notes |
| --- | --- | --- |
| Matrix frame | Yes | Decides the family; all frames must match |
| Matrix glass | No | Only expresses plain/cleanroom look |
| Pattern provider core | No | Works in any family |
| Speed core | No | Works in any family |
| Processing core | By process type | An assembly core only fits an assembly matrix |
| Monitor | No | Provides the level, not the family |
| Transformer / active transformer | No | Works in any family |

Process types per family:

| Family | Process types |
| --- | --- |
| Assembly | `assembly` |
| Circuit Assembly | `circuit_assembly` |
| Material | `cutting`, `pulverizing`, `forming` |
| Fluid Material | `solidifying`, `extracting` |

## Glass and cleanroom

<Row>
  <ItemImage id="matrix_glass" scale="1.5" />
  <ItemImage id="matrix_cleanroom_glass" scale="1.5" />
  <ItemImage id="matrix_cleanroom" scale="1.5" />
</Row>

- Glass may **only** sit on flat faces, never on corners or edges;
- Glass is not part of family or level checks — it is cheaper filler with a transparent look;
- The cleanroom (`matrix_cleanroom`) goes **inside**, and a matrix may contain at most one;
- Whether the cleanroom is **usable** depends on the shell filters: **only one filter kind** makes it
  usable; mixing both kinds or having none does not.

## Filters

<Row>
  <ItemImage id="matrix_filter_casing" scale="1.5" />
  <ItemImage id="matrix_sterile_filter_casing" scale="1.5" />
</Row>

Filter casings go on **flat faces** and take part in the cleanroom usability check:

| Combination | Result |
| --- | --- |
| Only normal filters | Usable (clean type) |
| Only sterile filters | Usable (sterile type) |
| Both kinds mixed | Not usable |
| No filters at all | Not usable |

If a recipe wants a different cleanroom type than the matrix provides, the pattern shows
`cleanroom type mismatch`.

## After formation

- The change from "not formed" to "formed" plays a sound; over-voltage hatches/cores explode at this
  point (see [Levels and Voltage](levels-and-power.md));
- After the structure breaks (block removed, monitor swapped) the monitor keeps its data for **600 ticks
  (30 seconds)**; rebuild it within that window and you can keep using it;
- Only after the retention period is the data actually cleared — and before clearing, stored patterns are
  **dropped at the monitor's position**.
