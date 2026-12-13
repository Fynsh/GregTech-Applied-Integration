---
navigation:
  title: Levels and Voltage
  position: 30
  icon: basic_matrix_monitor_core
item_ids:
  - gtai:basic_matrix_monitor_core
  - gtai:matrix_active_transformer
---

# Levels and Voltage

A matrix's ceiling is decided by two things: the **monitor tier** and the **hatch voltage**. Together
they decide which recipe tiers it may run and which core tiers it may use.

## Tier table

| Monitor | Matrix level | Max voltage |
| --- | --- | --- |
| Basic Monitor | Basic | HV |
| Advanced Monitor | Advanced | EV |
| Elite Monitor | Elite | IV |
| Ultimate Monitor | Ultimate | LuV |

The effective level is the lower of the two:

- A hatch above LuV (ZPM, UV, UHV, …) counts as **Ultimate**;
- A hatch below HV means the structure **never forms**;
- The shell (frames / glass) carries no level; the level comes only from the single monitor inside.

## Hatch above the matrix level: the hatch explodes

Formation checks the hatch. If the **hatch voltage is above the matrix level**, the hatch is destroyed:

<ItemImage id="gtceu:hv_energy_input_hatch" scale="1.5" />
<ItemImage id="gtceu:iv_energy_input_hatch" scale="1.5" />

<div class="notification is-danger">
  Example: a Basic monitor (HV) with an EV hatch = the hatch explodes on formation.
  Want an EV hatch? Upgrade to an Advanced monitor first.
</div>

One exception: **an empty hatch does not explode immediately**. The matrix remembers the hatch and
detonates it the moment it first receives energy.

## Cores below the matrix level: the core explodes

Speed cores and processing cores carry a voltage too. A core **below the matrix level** needs a valid
boost path, otherwise it explodes:

| Situation | Result |
| --- | --- |
| Core voltage = matrix level | Fine |
| Core voltage **above** matrix level | No explosion, but **ignored** (left out of the monitor data) |
| Core below matrix level, no boost path | That core **explodes** on formation |
| Core below matrix level, complete boost chain | Counted normally |

A "complete boost chain" means: starting at the core's tier, **every tier** up to the matrix level has a
transformer of that voltage — or the structure contains an **active transformer**, which satisfies all
tiers at once.

| Example | Boost needed |
| --- | --- |
| LV core, IV matrix | MV, HV and EV transformers, or 1 active transformer |
| HV core, IV matrix | Only an EV transformer, or 1 active transformer |

<Row>
  <ItemImage id="lv_matrix_transformer" scale="1.5" />
  <ItemImage id="mv_matrix_transformer" scale="1.5" />
  <ItemImage id="hv_matrix_transformer" scale="1.5" />
  <ItemImage id="matrix_active_transformer" scale="1.5" />
</Row>

## Extended cores and equivalents

The extended variants (`_extend`) are not "stronger" — they are **folded into normal cores by a
multiplier** for every calculation. The default multiplier is 2:

| Extended block | Counts as |
| --- | --- |
| Extended processing core | 2 normal processing cores |
| Extended pattern provider core | 2 normal pattern provider cores |
| Extended speed core | 2 normal speed cores |

The multiplier is configurable (`processingCore.extendedEquivalent` and friends). The folding happens
**when the structure is written to the monitor**, so swapping cores recomputes it immediately.

## Voltage and recipes

When the matrix runs a recipe, the recipe's own EU tier decides which core it needs:

- It runs on the **highest-voltage core that can cover the recipe tier** (high-tier cores are claimed first);
- Every tier of headroom triggers one GT standard overclock (EU ×4, time ×0.5);
- If the recipe's EU/t exceeds "hatch input voltage × input current", no task is created at all — it never
  wastes parallelism or inputs.

Overclocking and parallelism in detail: [Recipe Executor](runtime.md).
