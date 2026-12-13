---
navigation:
  title: Configuration and Commands
  position: 100
  icon: matrix_active_transformer
---

# Configuration and Commands

Config file: `config/gtai-common.toml` (common/server config). Restart or reload the save after editing.

Each section below is named after the TOML section; entries read "key (default): meaning".

## multiBlock

- `minSize` (3): minimum side length, shell included;
- `maxSize` (16): maximum side length, shell included;
- `monitorDataRetentionTicks` (600): how long monitor data survives after the structure breaks — 30 seconds.

## channels

- `base` (1): channels always consumed by the matrix;
- `perPatternProviderCore` (1): channels per equivalent pattern provider.

## patternStorage

- `slotsPerProvider` (9): pattern slots per equivalent pattern provider.

## Extended equivalents

- `processingCore.extendedEquivalent` (2): how many normal cores one extended processing core counts as;
- `patternProvider.extendedEquivalent` (2): the same for extended pattern providers;
- `speedCore.extendedEquivalent` (2): the same for extended speed cores.

## runtime

- `enabled` (true): when off the matrix only stores patterns and exposes none to AE2;
- `maxConcurrentTasks` (64): concurrent task cap;
- `parallelPerProcessingCore` (2): parallel per equivalent processing core;
- `maxParallelPerVoltage` (16): parallel cap per voltage tier, shared by all process types;
- `maxSpeedCoresPerTask` (2): speed cores assigned to a single task at most;
- `speedCoreReduction` (0.25): duration reduction per speed core;
- `minDurationTicks` (1): lower bound for a task's duration;
- `onPowerLoss` (`RESET_PROGRESS`): power-loss policy; the other value is `CONSUME_INPUTS`;
- `outputBufferEntries` (64): entry cap of the offline output buffer;
- `strictRecipeValidation` (true): verify that a pattern's declared outputs match the recipe.

Turning `strictRecipeValidation` off relaxes the "pattern outputs do not match the recipe" check, but it is
**not recommended**: old or hand-edited patterns make AE2 wait for outputs that never arrive.

## Debug commands

Need OP (permission level 2):

```text
/gtai matrix status <pos>
/gtai matrix start <pos> <slot>
```

- `status` prints the monitor's runtime state at that position (tasks, EU/t, parallel, buffer);
- `start` builds a plan from the given pattern slot, **extracts the required inputs from the ME network** and
  starts one task — mainly to exercise the executor without AE autocrafting.

<div class="notification is-warning">
  `start` really consumes materials from the network. Test with cheap recipes.
</div>

## Network and compatibility

- Network protocol **v13**: client and server must run the same version;
- Version ranges: GTCEu `[7.5.3, 7.6)`, AE2 `[15.4.11, 16)`;
- JEI is optional: without it you only lose one-click pattern encoding, everything else works.
