---
navigation:
  title: Patterns and Chance Byproducts
  position: 60
  icon: assembly_processing_pattern
item_ids:
  - gtai:assembly_processing_pattern
  - gtai:material_processing_pattern
  - gtai:fluid_material_processing_pattern
  - gtai:circuit_assembly_processing_pattern
---

# Patterns and Chance Byproducts

The matrix uses **four custom encoded patterns**. They share AE2's processing-pattern NBT format, so
display, packet handling and material extraction all reuse AE2's logic — only the item type and the
accepted recipe types differ.

## The four patterns

<ItemGrid>
  <ItemIcon id="assembly_processing_pattern" />
  <ItemIcon id="circuit_assembly_processing_pattern" />
  <ItemIcon id="material_processing_pattern" />
  <ItemIcon id="fluid_material_processing_pattern" />
</ItemGrid>

| Pattern | Accepted GT recipe types |
| --- | --- |
| Assembly Processing Pattern | Assembler |
| Circuit Assembly Processing Pattern | Circuit Assembler |
| Material Processing Pattern | Extruder, Forge Hammer, Forming Press, Macerator, Cutter, Lathe, Packer, Compressor, Wiremill, Bender |
| Fluid Material Processing Pattern | Extractor, Fluid Solidifier |

Recipe types not listed here still use AE2's native encoding (producing AE2 processing patterns); the
matrix does not accept those.

## Encoding: the first pattern

Press JEI's "encode pattern" on a GT recipe inside an AE2 pattern encoding terminal:

1. The terminal must be in **processing mode**, the output slot empty and a blank pattern in the blank slot;
2. The mod sends "pattern kind + recipe type + recipe id + inputs" to the server;
3. The server derives the outputs from the **real recipe** and commits atomically: one blank pattern is
   consumed and the result is written to the output slot.

The first pattern's output contract:

- AE primary output = the recipe's **primary output**;
- AE byproducts = **all** byproducts of the recipe, at nominal amounts;
- No batch data is written, so there is **no tooltip**;
- Inputs are not validated (JEI already drops items that are not consumed).

<div class="notification is-info">
  Outputs are derived server-side from the recipe; the client only uploads the recipe source and the
  inputs. Editing pattern NBT therefore cannot invent outputs the recipe does not have.
</div>

## Switching: AE's own button

When the output slot holds a matrix pattern, press AE's **"cycle primary/secondary output" button** to
switch to a chance byproduct. The mod adds no button and does not move output slots — it only reuses AE's
cycling result:

| Before cycling (primary first) | After cycling |
| --- | --- |
| primary, byproduct 1, byproduct 2 | byproduct 1, byproduct 2, primary |

The mod reads the **first entry** after cycling as the new primary output. If it is one of the recipe's
**chance byproducts**, it computes the guaranteed batch count:

```text
N = ceil(maxChance / chance)
```

Then it rewrites the pattern:

| Content | Amount |
| --- | --- |
| The selected chance output (AE primary) | 1 (guaranteed) |
| Original primary output | nominal recipe amount × N |
| Remaining byproducts | nominal recipe amount × N |
| Inputs | base inputs × N |

Output order **strictly follows AE's current queue**, so pressing the button again stays correct.

## Why it never multiplies twice

The amounts in the slot may already be the multiplied values from the previous switch. The implementation
only takes the **item kinds and order** from the queue, re-reads each amount from the recipe's nominal
value and multiplies by the current N — so repeated cycling never produces 8×8 or 128.

Cycling back to the original primary output **restores the first pattern** (no tooltip, no batch data).

## Tooltip

Only switched patterns have the two tooltip lines:

- Target output: `Guaranteed: X (N runs, extra chance p%)`
- Original primary output: `First-pattern primary output: Y`

First patterns and remaining byproducts have no tooltip.

## How execution settles it

The amounts a pattern declares are a **contract**; real output follows the GT recipe:

- Normal pattern: runs the recipe once; chance byproducts roll with GT's own chance logic and bonuses;
- Guaranteed pattern: runs the recipe N times, then tops the target output up to the declared amount
  (a safety net when all N rolls miss; extra rolls stay as bonus output).

So "guaranteed" means **you always get at least 1 of the target output**, not that you get rich.

## Limitations

- Only chance outputs under `OR` chance logic can be guaranteed; `AND`/`XOR` logic or deterministic
  outputs cannot, and the button falls back to the first pattern;
- If the same output appears multiple times in the recipe the batch count is undefined, and the button
  falls back to the first pattern;
- If the recipe has more output entries than AE's pattern output slots, encoding/switching is refused
  safely without consuming items;
- **Patterns from older versions are marked "pattern outdated"** and must be re-encoded; 1.1.0 changed the
  output contract and old patterns may still carry multiplied amounts.
