# GregTech - Applied Integration

> Feeds the recipe system of **GregTech CEu Modern (GTCEu)** into the ME network of
> **Applied Energistics 2 (AE2)**.
> You build an "Applied Integration Matrix", push AE2 patterns into its monitor, and the matrix runs the
> matching GT recipe — spending EU and returning the products to your ME network.

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62b47a?style=flat-square)
![Forge](https://img.shields.io/badge/Forge-47.4.10-6b7c93?style=flat-square)
![GTCEu](https://img.shields.io/badge/GTCEu-7.5.3-6b7c93?style=flat-square)
![AE2](https://img.shields.io/badge/AE2-15.4.11-6b7c93?style=flat-square)
![Version](https://img.shields.io/badge/version-1.2.1--beta-orange?style=flat-square)
![License](https://img.shields.io/badge/license-MIT%20%2B%20exceptions-blue?style=flat-square)

**Current version `1.2.1-beta`** · [Release notes](RELEASE_NOTES.md) · [In-game guide](src/main/resources/assets/gtai/ae2guide/index.md)

[中文](README.md) | **English**

> **Beta notice**: the core loop is verified in game, but long-term survival regressions are not done yet;
> do not use it on important saves.

## Contents

- [What it is](#what-it-is)
- [Features](#features)
- [1.2.1 highlights](#121-highlights)
- [Requirements](#requirements)
- [Installation](#installation)
- [Quick start](#quick-start)
- [In-game guide](#in-game-guide)
- [Blocks and structure](#blocks-and-structure)
- [Levels and voltage](#levels-and-voltage)
- [AE2 connection and channels](#ae2-connection-and-channels)
- [Monitor and GUI](#monitor-and-gui)
- [Patterns and chance byproducts](#patterns-and-chance-byproducts)
- [Configuration](#configuration)
- [Build and development](#build-and-development)
- [Compatibility and known limitations](#compatibility-and-known-limitations)
- [License](#license)
- [Credits](#credits)

## What it is

AE2 is great at "autocraft everything from patterns", but it has no idea how a GregTech machine runs a
recipe; GTCEu has the recipes, but no way to expose them to an ME network. This mod fills in that layer:

```text
AE2 orders  ->  matrix takes the pattern  ->  picks cores/parallel  ->  runs the GT recipe with EU  ->  products back to the ME network
```

The family is decided by the **shell frames** (Assembly / Circuit Assembly / Material / Fluid Material), the
level by the **monitor inside**, parallelism and overclocking by the **processing cores** and **speed cores**,
and there is exactly one power inlet — the **GT energy input hatch** on the shell.

## Features

- **4 matrix families**: Assembly, Circuit Assembly, Material, Fluid Material — **129 blocks + 7 items + 135 recipes**, all obtainable in survival.
- **The monitor sets the level**: Basic / Advanced / Elite / Ultimate map to HV / EV / IV / LuV; the shell only expresses the family.
- **Native AE2 integration**: frames act as ports, the monitor creates channel nodes within its budget; a channel shortage degrades per slot instead of stalling the machine.
- **Complete executor**: processing-core parallelism, voltage-first core selection, GT standard overclocking, speed cores, power-loss policy, offline output buffer.
- **Outputs come from the recipe**: the primary output is stable, chance byproducts roll with GT's own chance logic — patterns no longer decide outputs.
- **Chance byproducts are orderable**: reuse AE's "cycle primary/secondary output" button to compute a guaranteed batch and rewrite the pattern.
- **Monitor GUI**: 9×4 scrollable pattern page; extended monitors add an info page (cores / transformers / cleanroom / channels / runtime); blocked patterns explain what is missing in a "requires …, currently …" tooltip.
- **In-game guide**: a 12-page GuideME guide covering everything from building to troubleshooting.

## 1.2.1 highlights

**Stricter pattern eligibility checks, with a concrete hint for the missing core / voltage tier.**

- **Core capability check**: when a pattern is placed in the GUI, the matrix verifies not only the processing type but also that a processing core can actually run the recipe — the core's voltage tier must be at least the recipe's EU tier, matching the executor's core selection;
- **Concrete tooltip**: blocked patterns still get the red overlay, and the tooltip explains what is missing in the form "requires …, currently …", for example:
  - `Requires a EV Assembly processing core; highest available is HV Assembly`
  - `Requires a EV Assembly processing core; currently no matching core`
  - `Requires matrix tier EV; currently HV`
- **Network protocol v14**: the info snapshot now carries the detailed reason and required tier; client and server must both update to 1.2.1-beta. Existing encoded patterns do not need re-encoding.

Details: [RELEASE_NOTES.md](RELEASE_NOTES.md).

### 1.2.0 (already released)

**A bilingual in-game guide, plus build tooltips on the shell blocks.**

- **GuideME guide**: 12 pages (`gtai:guide`, 1 book + 1 component) covering overview, quick start, structure, voltage, channels, GUI, patterns, executor, blocks, recipes, configuration and troubleshooting;
- **Bilingual**: English pages live in `assets/gtai/ae2guide/` (default language `en_us`), Chinese in `_zh_cn/`; GuideME picks by client language and falls back to English;
- **Pages are the docs**: plain Markdown + frontmatter, no code changes needed to edit text;
- **Build tooltips**: matrix frames and glass state that a matrix needs one energy hatch of a suitable tier (HV or higher, not above the matrix level) and that the hatch can never occupy one of the 8 corners.

### 1.1.0 (already released)

Chance byproducts are switched with **AE's own button**: the first pattern declares every output, then
pressing "cycle primary/secondary output" computes the guaranteed batch
`N = ceil(maxChance / chance)` and rewrites the pattern; ordering follows AE's queue and never multiplies
twice. Network protocol **v13**; old patterns are marked `PATTERN_OUTDATED`. See
[Patterns and chance byproducts](#patterns-and-chance-byproducts).

## Requirements

| Component | Version | Notes |
|---|---|---|
| Minecraft | 1.20.1 | |
| Forge | 47.4.10 (47.x) | |
| GregTech CEu Modern | 7.5.3 ~ 7.5.x | required |
| Applied Energistics 2 | 15.4.11 ~ 15.x | required |
| GuideME | 20.1.x | AE2 prerequisite; the guide also uses it |
| JEI | 15.20.0.x | needed for pattern encoding; otherwise only the integration is disabled |
| Java | 17 | |

## Installation

1. Install Minecraft 1.20.1 + Forge 47.4.10;
2. Drop GTCEu, AE2, GuideME, JEI and this mod into `mods/`;
3. Launch the game.

Client and server must run the **same version** of the jar (protocol v14).

## Quick start

1. **Make components**: one AE2 calculation, logic and engineering processor each + annihilation core + formation core + 5 fluix crystals → 5 Applied Integration Components.
2. **Make frames/glass**: component + aluminium frame + polyethylene → matrix frame; component + tempered glass + polyethylene → matrix glass.
3. **Pick a family**: frame + the matching lumen paint ball → Assembly (green) / Circuit Assembly (lime) / Material (cyan) / Fluid Material (blue).
4. **Make cores**: empty core + machine / pattern provider / speed card / transformer → processing core, pattern provider core, speed core, transformer.
5. **Make a monitor**: empty core + frame of that tier's material + component + sensor of that tier.
6. **Build the structure**: minimum **4×4×4** (8 interior blocks) = 1 monitor + 1 pattern provider + 1 processing core + 5 empty cores, with one ≥ HV hatch on the shell.
7. **Hook up AE2**: run a cable into any matrix frame; right-click a frame/glass to open the GUI.
8. **Encode**: in an AE2 pattern encoding terminal use JEI's "encode pattern"; for chance byproducts press AE's "cycle primary/secondary output".

> Most recipes are made in a GT assembler (30 EU/t); dyeing, the extension upgrade and the guide book use a
> crafting table. Monitor frames use stainless steel / titanium / tungsten steel / HSS-S by tier.

## In-game guide

The mod ships a **GuideME** guide (`gtai:guide`, recipe: 1 book + 1 Applied Integration Component).
Right-click it to open, or use GuideME's "open guide" hotkey.

12 pages: overview, getting started, structure rules, levels and voltage, AE2 connection and channels,
monitor and GUI, patterns and chance byproducts, recipe executor, blocks overview, recipe chain,
configuration and commands, troubleshooting.

- **Bilingual**: English at the guide root (default language `en_us`), Chinese under `_zh_cn/`; languages without pages fall back to English;
- Pages are pure resources: `src/main/resources/assets/gtai/ae2guide/*.md` — edit and rebuild, no code involved;
- New language: create `ae2guide/_<language>/`, copy the pages with the same names and translate (the language prefix is stripped from page ids, so links keep working);
- For live editing, uncomment GuideME's live-preview property in `build.gradle` to compile pages straight from the source folder with hot reload.

## Blocks and structure

| Category | Count |
|---|---:|
| Generic frames + family frames | 2 + 8 |
| Glass | 2 |
| Pattern provider cores | 2 |
| Processing cores (6 voltages × 7 processes × 2 variants) | 84 |
| Speed cores | 12 |
| Monitors (4 levels × 2 variants) | 8 |
| Transformers | 6 |
| Misc (cleanroom / filters / active transformer / empty core) | 5 |
| **Total** | **129** |

Structure rules:

- Axis-aligned solid cuboid, side length (shell included) **3..16**;
- **The 8 corners must be matrix frames**; edges accept frames or a hatch; faces accept frames, glass, hatches and filters;
- The interior must be filled with matrix blocks, with **exactly one GT energy input hatch (≥ HV)** and **exactly one monitor**;
- Frames must share one family; glass is optional; at most one cleanroom;
- Pattern provider cores and speed cores carry no family; processing cores match by process type; the monitor carries no family and only provides the level.

Frame and glass tooltips spell out the power requirement: one hatch of a suitable tier, never on the 8 corners.

## Levels and voltage

| Monitor level | Max voltage |
|---|---|
| Basic | HV |
| Advanced | EV |
| Elite | IV |
| Ultimate | LuV |

```text
matrix_level = min(hatch tier, monitor level)
```

- A hatch above the matrix level → it explodes on formation (with no energy it is flagged first and detonates once powered);
- Cores below the matrix level need an active transformer or a continuous boost chain, otherwise they explode;
- Cores above the matrix level are simply left out of the monitor data.

## AE2 connection and channels

```text
channels = base + perPatternProviderCore × pattern provider equivalents
```

- The monitor creates channel nodes; every face of a frame that a cable touches becomes a port, and ports cost no structure channels;
- Only frames accept AE2 cables — glass and cores do not;
- Real links are counted via `node.isActive()`; when channels are short only the slots beyond the available capacity are marked overloaded, everything else keeps working;
- After a world reload or rewire it rescans with a delay and recovers automatically.

## Monitor and GUI

- Right-click a frame or glass to open the GUI; two tabs on the left: "Info" and "Patterns";
- The info tab is **extended monitors only**: AE status, channels, cores and transformers, cleanroom, runtime;
- The pattern tab is 9×4 slots with a scrollbar, restricted to the matrix family; patterns that cannot run get a red overlay and a tooltip stating the required processing core/voltage and the current tier ("requires …, currently …");
- The monitor stores structure details, pattern inventory and runtime state in NBT; breaking it drops the stored patterns.

## Patterns and chance byproducts

### First pattern

Press JEI's "encode pattern" on a GT recipe in an AE2 pattern encoding terminal (consumes one blank pattern):

- AE primary output = the recipe's primary output;
- AE byproducts = all of the recipe's byproducts;
- No mod tooltip is added;
- Outputs are derived server-side from the real recipe; the client only uploads the recipe source and inputs.

### Switched pattern

When the output slot holds a GTAI pattern, press **AE's own "cycle primary/secondary output" button**:

1. AE cycles its own output queue (shift left, first entry to the back);
2. The mod reads the new primary output after cycling;
3. If it is a chance byproduct, it computes `N = ceil(maxChance / chance)`;
4. It rewrites the pattern:

| Content | Amount |
|---|---|
| The chance output that was cycled to (AE primary) | 1 (guaranteed) |
| Original primary output | nominal recipe amount × N |
| Remaining byproducts | nominal recipe amount × N |
| Inputs | base inputs × N |

Output order follows AE's current queue; every switch recomputes from the nominal amounts and base inputs,
so nothing is multiplied twice.

### Tooltip and limitations

- Only switched patterns show the two lines: `Guaranteed: X (N runs, extra chance p%)` and `First-pattern primary output: Y`;
- Only chance outputs under `OR` logic can be guaranteed; non-OR logic or deterministic byproducts fall back to the first pattern;
- 1.1.0 changed the output contract, so **old patterns are marked `PATTERN_OUTDATED`** — re-encode them.

## Configuration

Config file: `config/gtai-common.toml`.

| Section | Main keys |
|---|---|
| `multiBlock` | `minSize` / `maxSize` / `monitorDataRetentionTicks` |
| `channels` | `base` / `perPatternProviderCore` |
| `patternStorage` | `slotsPerProvider` |
| Extended equivalents | `extendedEquivalent` for processing cores / pattern providers / speed cores |
| `runtime` | concurrency, parallelism, speed cores, power-loss policy, output buffer, strict validation |

1.1.0 removed `batchPatternsEnabled` / `maxBatchRuns`: guaranteeing is now triggered by AE's button on demand,
and leftover keys in old configs are ignored.

## Build and development

JDK 17 required; use the bundled wrapper:

```bash
gradlew.bat build      # Windows
./gradlew build        # Linux / macOS
gradlew.bat runClient
```

Artifact: `build/libs/gtai-1.2.1-beta.jar`

Debug commands (require OP):

```text
/gtai matrix status <pos>
/gtai matrix start <pos> <slot>
```

## Compatibility and known limitations

- This is a beta: the core loop is verified, but long-term survival, extreme AE2 networks and full power-loss/offline regressions are not;
- Switching depends on the terminal's current processing-output slot, so encode the first pattern first;
- AE2 only orders the pattern's primary output; the multiplied byproducts in a switched pattern are a contract/display value, and execution still rolls GT's real chances;
- Client and server must match (protocol v14);
- Without JEI you cannot encode patterns; everything else still works;
- It relies on internal behaviour of GTCEu 7.5.x and AE2 15.x (overclock constants, cleanroom conditions, the JEI encoding entry point), so major upstream updates may break it.

## License

Mostly **MIT** (see [LICENSE](LICENSE)). Exceptions:

- Item textures under `assets/gtai/textures/item/` are derived from **Applied Energistics 2** and licensed **CC BY-NC-SA 3.0** ([text](LICENSES/CC-BY-NC-SA-3.0.txt)); jars/modpacks containing them must not be primarily commercially oriented;
- `empty_matrix_core`, `matrix_frame` and the related `frame.png` assets are derived from **ExtendedAE** and licensed **LGPL-3.0** ([LGPL](LICENSES/LGPL-3.0.txt) / [GPL](LICENSES/GPL-3.0.txt)).

Full scope and attribution: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md); license texts ship inside the jar under `META-INF/`.

## Credits

- [GregTech CEu Modern](https://github.com/GregTechCEu/GregTech-Modern)
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2)
- [Just Enough Items](https://github.com/mezz/JustEnoughItems)
- [Minecraft Forge](https://github.com/MinecraftForge)
- [ExtendedAE](https://github.com/GlodBlock/ExtendedAE)

Developed by Fynsh (design / review / testing) + the DeepSeek coding agent (implementation / documentation).
Built end-to-end with DeepSeek Harness and the DeepSeek-V4.1-Flash model.
