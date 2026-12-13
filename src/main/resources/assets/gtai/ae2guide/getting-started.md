---
navigation:
  title: Getting Started
  position: 10
  icon: matrix_frame
item_ids:
  - gtai:matrix_frame
  - gtai:matrix_glass
---

# Getting Started

Eight steps from nothing to "order in AE2, matrix produces". The whole chain only needs an assembler,
AE2 and one energy hatch of HV or higher.

## 1. Make components

<ItemImage id="integration_component" scale="2" float="left" />

The **Applied Integration Component** is the seed of the entire chain: one AE2 calculation, logic and
engineering processor each, plus an annihilation core, a formation core and 5 fluix crystals — 5
components per craft.

<RecipeFor id="gtai:integration_component" fallbackText="Recipe: assembler, 30 EU/t — see JEI" />

<br clear="all" />

## 2. Make frames and glass

<Row>
  <ItemImage id="matrix_frame" scale="1.5" />
  <ItemImage id="matrix_cleanroom_frame" scale="1.5" />
  <ItemImage id="matrix_glass" scale="1.5" />
</Row>

Component + aluminium frame + polyethylene (or PVC) gives matrix frames; component + tempered glass +
polyethylene gives matrix glass. Cleanroom frames and glass are made from stainless steel frames and
GT cleanroom glass, for recipes that demand a cleanroom.

## 3. Pick a family (dye the frames)

Frames carry no family on their own. Dye a generic frame with an AE2 **lumen paint ball** to get one of
the four family frames:

| Paint ball | Result |
| --- | --- |
| Green | Assembly Matrix Frame |
| Lime | Circuit Assembly Matrix Frame |
| Cyan | Material Matrix Frame |
| Blue | Fluid Material Matrix Frame |

Cleanroom frames work the same way. Dyeing is a **shapeless crafting recipe**, it does not use the assembler.

## 4. Make the cores

<ItemGrid>
  <ItemIcon id="empty_matrix_core" />
  <ItemIcon id="matrix_pattern_provider_core" />
  <ItemIcon id="hv_assembly_matrix_processing_core" />
  <ItemIcon id="hv_matrix_speed_core" />
  <ItemIcon id="hv_matrix_transformer" />
</ItemGrid>

Every core is "empty core + one matching machine/card":

- **Processing core**: empty core + the matching GT machine (assembler, macerator, cutter, …) — decides what the matrix can do;
- **Pattern provider core**: empty core + an AE2 pattern provider — decides how many patterns fit;
- **Speed core**: empty core + an AE2 speed card + a hatch of the same tier — shortens a single task;
- **Transformer**: empty core + a GT transformer — part of the boost chain for low-tier cores.

## 5. Make a monitor

<ItemGrid>
  <ItemIcon id="basic_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core" />
  <ItemIcon id="elite_matrix_monitor_core" />
  <ItemIcon id="ultimate_matrix_monitor_core" />
</ItemGrid>

Empty core + a frame of that tier's material + a component + the matching GT sensor. **The monitor tier is
the matrix level cap**:

| Monitor | Material frame | Max voltage |
| --- | --- | --- |
| Basic | Stainless Steel | HV |
| Advanced | Titanium | EV |
| Elite | Tungsten Steel | IV |
| Ultimate | HSS-S | LuV |

Monitors come in **plain** and **extended** variants; the extended one adds an "Info" tab (see
[Monitor and GUI](monitor-gui.md)) and is crafted with an AE2 view cell.

## 6. Build the structure (4×4×4 minimum)

The smallest working structure is **4×4×4**, which has exactly 8 interior blocks:

- Shell: 24 frames/glass, including **one energy input hatch of HV or higher**;
- Interior (8): 1 monitor + 1 pattern provider core + 1 processing core + 5 empty cores;
- All 8 corners must be family frames (no hatch, no glass).

<div class="notification is-info">
  You may fill the interior with any matrix blocks, but you need at least 1 monitor and 1 processing
  core to do work. Full rules: [Structure Rules](structure.md).
</div>

## 7. Hook up AE2

<ItemImage id="ae2:fluix_glass_cable" scale="1.5" />

Run an AE2 cable (or bus) into **any matrix frame**; glass and cores cannot accept a connection. The frame
then acts as a grid port and the monitor joins the network within its channel budget. If channels are
short the matrix still runs, but the slots beyond the available capacity are marked "overloaded" — see
[AE2 Connection and Channels](ae2-channels.md).

## 8. Encode patterns

<ItemGrid>
  <ItemIcon id="assembly_processing_pattern" />
  <ItemIcon id="circuit_assembly_processing_pattern" />
  <ItemIcon id="material_processing_pattern" />
  <ItemIcon id="fluid_material_processing_pattern" />
</ItemGrid>

In an AE2 pattern encoding terminal, press JEI's "encode pattern" on any GT recipe: you get an **encoded
pattern** of the matching family. Drop it into a monitor slot. Outputs and chance byproducts are covered
in [Patterns and Chance Byproducts](patterns.md).

<div class="notification is-success">
  That is already enough to run: order in AE2 and the matrix picks a core, spends EU and resolves the
  outputs. Everything else is tuning parallelism, speed and overclocking.
</div>
