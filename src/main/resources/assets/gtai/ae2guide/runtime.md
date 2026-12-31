---
navigation:
  title: Recipe Executor
  position: 70
  icon: hv_assembly_matrix_processing_core
item_ids:
  - gtai:hv_assembly_matrix_processing_core
  - gtai:hv_matrix_speed_core
---

# Recipe Executor

The executor turns "one pattern pushed by AE" into a real GT recipe run: pick a core, hand out speed cores,
roll the outputs, drain EU every tick and return the products to the ME network.

## Life of a task

1. AE orders; `pushPattern` is called (inputs were already extracted from the network);
2. The slot is resolved and the execution plan is loaded (recipe, duration, EU/t, process type);
3. A core voltage is chosen (highest first that still has parallel budget);
4. Speed cores are assigned (strictly matched by voltage);
5. Outputs are rolled with GT's real chance logic and stored in the task;
6. Every tick the task pays EU and advances;
7. On completion the products go to the ME network first, leftovers into the offline buffer.

Worth knowing:

- **Outputs are rolled when the task is created** and saved to NBT, so a reload does not re-roll — what the
  player saw is what they get;
- Inputs were extracted by AE before the call; the executor never holds them;
- If a recipe's EU/t exceeds "hatch input voltage × input current", the task is **refused outright**, avoiding
  the "AE already took the materials but it can never finish" dead end.

## Parallelism

Parallelism comes from processing cores, with two caps:

| Config | Default | Meaning |
| --- | --- | --- |
| `parallelPerProcessingCore` | 2 | 2 parallel per equivalent processing core |
| `maxParallelPerVoltage` | 16 | **Per voltage tier**, shared by all process types |
| `maxConcurrentTasks` | 64 | Total concurrently running tasks per matrix |

If one voltage tier has several process types, the 16 parallel are **split proportionally** to core counts,
with the remainder filled in order; cores that get no budget show up as over-limit on the info tab and are
not counted.

## Overclocking

Running a low-tier recipe on a high-tier core follows GT standard overclocking:

| Item | Calculation |
| --- | --- |
| Overclock levels | core voltage tier − recipe tier |
| EU/t | recipe EU/t × 4 to the power of the overclock levels |
| Duration | recipe duration × 0.5 to the power of the overclock levels |

A core below the recipe tier **cannot** run it (the pattern is marked unavailable: no processing core can run it). Core selection goes
**from the highest voltage down to the first core with parallel budget**, so high-tier cores are claimed first.

## Speed cores

<Row>
  <ItemImage id="hv_matrix_speed_core" scale="1.5" />
  <ItemImage id="hv_matrix_speed_core_extend" scale="1.5" />
</Row>

- Speed cores are **strictly matched by voltage**: an LV speed core only speeds up tasks on LV cores;
- Each task gets at most `maxSpeedCoresPerTask` (default 2);
- Each equivalent speed core removes `speedCoreReduction` (default 25%) of the duration, down to a 5% floor;
- Speed cores are claimed when a task starts and released when it ends; the info tab shows "occupied / total";
- Final duration has a lower bound of `minDurationTicks` (default 1 tick).

## Power loss

Each tick the hatch is resolved once, then tasks pay EU in order. When a task cannot pay:

| `runtime.onPowerLoss` | Behaviour |
| --- | --- |
| `RESET_PROGRESS` (default) | Pause the task, **reset progress**, keep inputs and speed cores; restart from scratch when power returns |
| `CONSUME_INPUTS` | Cancel the task outright and **void the inputs** |

Paused tasks are counted separately on the info tab and hold no resources beyond the parallel budget they
already claimed.

## Outputs and the offline buffer

<ItemImage id="ae2:drive" scale="1.5" />

On completion the products are inserted into the ME network first:

- What fits goes straight in;
- What does not fit (AE2 disconnected, storage full) goes into an **offline buffer**;
- The buffer counts **distinct item/fluid entries**, capped by `outputBufferEntries` (default 64);
- Every 20 ticks it tries to drain into AE2 while the network is available;
- When the buffer is full: **items drop at the monitor's position**, fluids are voided (no drop exists).

## When the structure breaks

As soon as the structure becomes invalid, running tasks are **cancelled immediately and inputs are not
refunded** (structure damage eats materials), but **products in the offline buffer are kept** until the
structure recovers or the data is cleared.

<div class="notification is-warning">
  This is deliberate: AE2 already took the materials, so the matrix does not refund on structure damage —
  otherwise breaking and rebuilding would be a free material duplication trick.
</div>

## Disabling the executor

With `runtime.enabled = false` the matrix only stores patterns and exposes none to AE2 — handy when you
just want a pattern warehouse.
