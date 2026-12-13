---
navigation:
  title: Overview
  position: 0
  icon: integration_component
item_ids:
  - gtai:integration_component
---

# Applied Integration Guide

**GregTech - Applied Integration** feeds the recipe system of **GregTech CEu Modern (GTCEu)** into the
ME network of **Applied Energistics 2 (AE2)**. You build an "Applied Integration Matrix" multiblock,
push AE2 patterns into its monitor, and the matrix executes the matching GT recipe — spending EU and
returning the products to your ME network.

The whole loop in one line:

> Order in AE2, the matrix picks a core, pays the energy, rolls the GT outputs, and sends the results back to the ME network.

## What you need first

<Row>
  <ItemImage id="gtceu:hv_energy_input_hatch" scale="1.5" />
  <ItemImage id="ae2:pattern_encoding_terminal" scale="1.5" />
  <ItemImage id="gtceu:hv_assembler" scale="1.5" />
</Row>

| Part | Why |
| --- | --- |
| A GTCEu energy input hatch of **HV or higher** | The only power inlet of a matrix, and part of the formation check |
| An AE2 **pattern encoding terminal** plus blank patterns | To encode the processing patterns the matrix consumes |
| A GTCEu **assembler** | Almost every recipe of this mod is assembled (30 EU/t) |
| JEI | The "encode pattern" shortcut needs JEI; without it you simply lose one-click encoding |

## The four matrix families

The family is decided by the **frame** you build the shell from, and each family only accepts its own recipes:

<ItemGrid>
  <ItemIcon id="assembly_matrix_frame" />
  <ItemIcon id="circuit_assembly_matrix_frame" />
  <ItemIcon id="material_matrix_frame" />
  <ItemIcon id="fluid_material_matrix_frame" />
</ItemGrid>

| Family | Frame | Processes it can run |
| --- | --- | --- |
| Assembly | Assembly Matrix Frame | Assembler |
| Circuit Assembly | Circuit Assembly Matrix Frame | Circuit Assembler |
| Material | Material Matrix Frame | Cutter / Lathe / Wiremill, Macerator, Extruder / Forge Hammer / Forming Press / Packer / Compressor / Bender |
| Fluid Material | Fluid Material Matrix Frame | Extractor, Fluid Solidifier |

## How to read this guide

<SubPages />

If you just want your first matrix running, read [Getting Started](getting-started.md). If a structure
refuses to form, read [Structure Rules](structure.md) first and [Troubleshooting](troubleshooting.md) second.

<div class="notification is-warning">
  This is version 1.2.0-beta: the core loop is verified in game, but long-term survival, extreme AE2
  networks and full power-loss regressions are not. Client and server must run the same version
  (network protocol v13).
</div>
