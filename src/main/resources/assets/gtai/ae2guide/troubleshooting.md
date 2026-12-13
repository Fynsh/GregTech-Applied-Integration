---
navigation:
  title: Troubleshooting
  position: 110
  icon: matrix_pattern_provider_core
---

# Troubleshooting

Work from symptom to checklist.

## The structure will not form

Start with the most common causes:

1. **Is the hatch high enough?** It must be HV or higher, and there must be **exactly one** energy input hatch;
2. **Is there exactly one monitor?** A second monitor inside also prevents formation;
3. **Are all 8 corners family frames?** Glass, a hatch, or a mix of glass and frame on a corner all fail;
4. **Is glass or a filter sitting on an edge?** Edges only accept frames and hatches;
5. **Is there air inside?** Leaving a "machine spot" does not work — the interior must be filled with matrix
   blocks (empty cores count as valid filler);
6. **Do all frames share one family?** Assembly frames mixed with material frames never form;
7. **Is the processing core's family right?** An assembly core inside a material matrix prevents formation;
8. **Is there more than one cleanroom?**

<div class="notification is-info">
  A structure never "half forms": any invalid block fails the whole check. The monitor re-checks
  automatically after changes — no extra action needed.
</div>

## It formed, but a pattern is red

A red overlay means "this pattern cannot run right now". Hover the slot for the reason:

| Tooltip | Fix |
| --- | --- |
| Matrix not formed | Finish the structure, or wait for a chunk reload check |
| Not a matrix pattern | Use one of the four encoded pattern types |
| Pattern does not match matrix type | Use the matching family matrix or pattern |
| Recipe missing or invalid | The recipe id changed (pack swap / GT update); re-encode |
| Matrix does not support this process | That recipe type maps to no processing-core type |
| Missing matching processing core | Add a core of that process, mind the voltage |
| Needs a usable cleanroom | Add a cleanroom and use only one filter kind |
| Cleanroom type mismatch | Switch the filter type (clean / sterile) |
| Matrix voltage too low | Upgrade the monitor or raise the matrix level |
| Not enough channels: this provider core is overloaded | Add channels, or use fewer pattern providers |
| Pattern outdated: re-encode | Old-version pattern; re-encode it with JEI |

## AE2 does not see any patterns

- The monitor must be **formed** and `runtime.enabled = true`;
- The matrix must **actually have channels** in the AE2 network (see "Channel usage" on the info tab);
- Patterns must be **executable** (red ones are not exposed to AE2);
- Slots beyond the available capacity (overloaded) are not exposed either.

## Cabled up, but channels are 0

- The cable must touch a **frame**; glass and cores do not work;
- Make cables re-query: break and replace the cable, or a neighbouring frame;
- Check whether the network itself has channels (AE2 cable colors / network tool);
- After a world reload the matrix rescans with a delay — give it a few seconds.

## Tasks exist but nothing moves / no output

- Check EU/t and the hatch buffer on the info tab: the **hatch may be empty**;
- If the hatch voltage/current cannot supply the recipe's EU/t, no task is created at all (AE2 refunds the inputs);
- When the parallel budget at that voltage is taken by another process type, new tasks queue up;
- Duration = overclocked duration × guaranteed batch N; guaranteed patterns really do run N times.

## Materials vanished after the structure broke

This is deliberate: running tasks are cancelled on structure loss and **inputs are not refunded**, but
**products in the offline buffer are kept**. If you just broke the monitor, stored patterns drop at its
position — remember to pick them up.

## The switch button does nothing

- It only applies when the **output slot holds a matrix pattern** and the terminal is in processing mode;
- Only chance byproducts under `OR` logic can be guaranteed; anything else falls back to the first pattern
  (which looks like nothing happened);
- If the target output appears multiple times in the recipe, or its amount differs from the recipe's nominal
  value, it also falls back;
- Re-encode old-version patterns before switching.

## Version mismatch

Client and server must run the same version (protocol v13). Mixing them simply refuses the connection — that
is not a bug.
