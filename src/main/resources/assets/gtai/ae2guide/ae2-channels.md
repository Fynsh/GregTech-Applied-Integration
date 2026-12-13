---
navigation:
  title: AE2 Connection and Channels
  position: 40
  icon: matrix_frame
item_ids:
  - gtai:matrix_pattern_provider_core
---

# AE2 Connection and Channels

To AE2 a matrix looks like "a pile of pattern providers plus one pattern consumer". There is exactly one
way to connect it: **run a cable into any matrix frame**.

## Only frames accept a connection

| Block | Accepts a cable? |
| --- | --- |
| Matrix frame (including cleanroom frame) | **Yes** — every face a cable touches becomes a port |
| Matrix glass | No |
| Cores, transformers, cleanroom, filters | No |

Glass has no block entity, so AE2 cannot even query a node for it. If you want a face to connect, use a frame.

<div class="notification is-info">
  Different faces of the same frame are independent: a cable on the north face and another on the east
  face give you two ports. Frames never link to each other — only cables/buses that actually touch a face
  count as a port.
</div>

## How channels are counted

Required channels = base channels + channels per pattern provider core × pattern provider equivalents.

| Config | Meaning | Default |
| --- | --- | --- |
| `channels.base` | Channels always consumed by the matrix | 1 |
| `channels.perPatternProviderCore` | Channels per equivalent pattern provider | 1 |

So a matrix with a single pattern provider needs 2 channels.

For each unit of demand the monitor creates a **channel node** (not in the world); frame ports only feed
network channels into the matrix. Ports themselves **cost no channels** — they are entrances.

Key points:

1. **A matrix never refuses to connect because of a channel shortage.** Whatever AE2 grants is what the
   matrix counts as capacity;
2. Real links are counted via `node.isActive()` — unpowered or disconnected cables do not count as connected;
3. Each frame port takes part with **32 channels** (dense cable capacity), and channel nodes are attached
   in blocks per port instead of all hanging off one port.

## What a channel shortage does

A shortage **does not** make patterns disappear; it only marks the slots beyond capacity as "overloaded":

- **Total capacity** = pattern provider equivalents in the structure × slots per core (`patternStorage.slotsPerProvider`);
- **Available capacity** = equivalents that actually got channels × slots per core;
- Total capacity decides **where patterns live** (9×N slots);
- Available capacity decides **how many are exposed to AE**;
- Slots beyond it are marked `overloaded`; the patterns stay stored and recover automatically once channels
  return — no re-encoding needed.

The intent: a channel shortage shows up as **reduced throughput**, not as a dead machine or lost patterns.

<div class="notification is-warning">
  Just after a world reload or a rewire, AE2 may not have finished pathing, so the link count can be 0 for
  a moment. The matrix does not judge overload during that window (which would paint the whole UI red); the
  next recalculation restores it automatically.
</div>

## Recovering the link

The matrix actively nudges AE2 to rediscover it:

- On formation / shape changes it sends a block update in all six directions from every shell block, so
  existing cables re-query the frame ports;
- After a world reload or chunk load it retries at 20/60/200 ticks;
- Once formed it refreshes the real link count every 20 ticks as a fallback.

That is why both "cable first, matrix later" and "matrix first, cable later" work.

## Watching it in the UI

The extended monitor's "Info" tab shows:

| Item | Meaning |
| --- | --- |
| AE network | Whether the matrix is truly connected and operational |
| Channel usage | Linked / required |
| Channel nodes | Nodes created |
| Frame ports | Ports actually connected |

Plain monitors have no info page; use AE2's own cable colors or network tool instead.
