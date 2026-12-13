---
navigation:
  title: Blocks Overview
  position: 80
  icon: matrix_frame
item_ids:
  - gtai:matrix_cleanroom_frame
  - gtai:material_matrix_frame
  - gtai:fluid_material_matrix_frame
  - gtai:matrix_pattern_provider_core_extend
  - gtai:empty_matrix_core
---

# Blocks Overview

The mod ships **129 blocks + 7 items**. The blocks are not a hand-written list — they are enumerated from
"family × level × voltage × process × extended", so the registry name itself carries the full meaning.

## Composition

| Category | Count |
| --- | ---: |
| Generic frames + family frames | 2 + 8 |
| Glass (plain / cleanroom) | 2 |
| Pattern provider cores (plain / extended) | 2 |
| Processing cores (6 voltages × 7 processes × 2 variants) | 84 |
| Speed cores (6 voltages × 2 variants) | 12 |
| Monitors (4 levels × 2 variants) | 8 |
| Transformers | 6 |
| Misc (cleanroom / 2 filters / active transformer / empty core) | 5 |
| **Total** | **129** |

## Naming rules

Reading the registry name tells you everything:

- Matrix frames: `matrix_frame`, `matrix_cleanroom_frame`;
- Family frames: family prefix + `_matrix_frame`, `_matrix_cleanroom_frame`;
- Glass: `matrix_glass`, `matrix_cleanroom_glass`;
- Pattern provider core: `matrix_pattern_provider_core`, plus `_extend` for the extended one;
- Monitor: level prefix + `_matrix_monitor_core`, plus `_extend` for the extended one;
- Processing core: voltage prefix + process type + `_matrix_processing_core`, plus `_extend`;
- Speed core: voltage prefix + `_matrix_speed_core`, plus `_extend`;
- Transformer: voltage prefix + `_matrix_transformer`.

Values available for each prefix:

- Family prefix: `assembly`, `circuit_assembly`, `material`, `fluid_material`;
- Level prefix: `basic`, `advanced`, `elite`, `ultimate`;
- Voltage prefix: `lv`, `mv`, `hv`, `ev`, `iv`, `luv`;
- Process type: `assembly`, `circuit_assembly`, `cutting`, `pulverizing`, `forming`, `solidifying`, `extracting`.

## Frames

<ItemGrid>
  <ItemIcon id="matrix_frame" />
  <ItemIcon id="matrix_cleanroom_frame" />
  <ItemIcon id="assembly_matrix_frame" />
  <ItemIcon id="material_matrix_frame" />
  <ItemIcon id="fluid_material_matrix_frame" />
  <ItemIcon id="circuit_assembly_matrix_frame" />
</ItemGrid>

- **Generic frames** carry no family; they are the dyeing intermediate;
- **Family frames** come from dyeing a generic frame with a lumen paint ball at a crafting table;
- **Cleanroom frames** are for recipes that demand a clean environment, paired with plain frames of the same family.

The 8 corners must be frames, and frames are the **only** blocks that accept an AE2 cable.

## Glass

<Row>
  <ItemImage id="matrix_glass" scale="1.5" />
  <ItemImage id="matrix_cleanroom_glass" scale="1.5" />
</Row>

Only allowed on flat faces (never corners or edges). Glass takes no part in family or level checks — pure
looks plus cheap filler.

## Pattern provider cores

<Row>
  <ItemImage id="matrix_pattern_provider_core" scale="1.5" />
  <ItemImage id="matrix_pattern_provider_core_extend" scale="1.5" />
</Row>

Decide **pattern capacity** and **channel budget**. One normal core = 9 slots + 1 channel; an extended one
counts as 2. They carry no family and work in any matrix.

## Processing cores

<ItemGrid>
  <ItemIcon id="lv_assembly_matrix_processing_core" />
  <ItemIcon id="hv_assembly_matrix_processing_core" />
  <ItemIcon id="ev_cutting_matrix_processing_core" />
  <ItemIcon id="iv_pulverizing_matrix_processing_core" />
  <ItemIcon id="luv_forming_matrix_processing_core" />
  <ItemIcon id="hv_solidifying_matrix_processing_core" />
</ItemGrid>

Decide **which processes the matrix can run**, plus the parallelism and overclock ceiling. The voltage is in
the name; the process type decides which family it belongs to. Extended variants count as 2 normal cores.

## Speed cores

<ItemGrid>
  <ItemIcon id="lv_matrix_speed_core" />
  <ItemIcon id="hv_matrix_speed_core" />
  <ItemIcon id="ev_matrix_speed_core" />
  <ItemIcon id="luv_matrix_speed_core" />
</ItemGrid>

Shorten task duration, strictly matched to the core's voltage. No family.

## Monitors

<ItemGrid>
  <ItemIcon id="basic_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core" />
  <ItemIcon id="elite_matrix_monitor_core" />
  <ItemIcon id="ultimate_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core_extend" />
</ItemGrid>

The **controller** of the structure: provides the matrix level, stores the pattern inventory, hosts AE
channel nodes and drives the executor. The extended variant also unlocks the GUI info tab.

## Transformers and the active transformer

<Row>
  <ItemImage id="lv_matrix_transformer" scale="1.5" />
  <ItemImage id="ev_matrix_transformer" scale="1.5" />
  <ItemImage id="matrix_active_transformer" scale="1.5" />
</Row>

A low-voltage core needs a boost chain to work in a high-level matrix; a transformer provides one tier and
the active transformer satisfies all tiers at once. They only matter for the formation safety check and
provide no EU.

## Cleanroom and filters

<Row>
  <ItemImage id="matrix_cleanroom" scale="1.5" />
  <ItemImage id="matrix_filter_casing" scale="1.5" />
  <ItemImage id="matrix_sterile_filter_casing" scale="1.5" />
</Row>

At most one cleanroom inside; filters on the shell decide whether it is usable and which type it is.

## Empty core

<ItemImage id="empty_matrix_core" scale="1.5" />

The ingredient for every interior core, and the cheapest valid filler for the interior — empty cores are
perfectly legal inside, so "fill with empty cores, then swap them for real ones" is the standard way to build.
