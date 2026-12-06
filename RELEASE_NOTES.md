# beta1.0.0 — Survival Recipes, 129 Blocks, License Split

This is the first **beta 1.0.0** of GregTech - Applied Integration. The core loop is
complete: encode a GT recipe with JEI, insert the pattern into a matrix, request it
from AE2, and the matrix runs the GT recipe with processing cores, overclocking,
speed cores, energy and output buffering.

> **Beta warning**
>
> - Survival recipes are implemented, but the full regression (AE ordering,
>   overclocking, power loss, AE disconnect, structure break, reload) is not finished.
> - Do not use this build in a long-term survival world.

## Highlights

- **129 matrix blocks** (down from 199):
  - 2 family-less frames + 8 family frames + 2 glass
  - 2 family-less pattern provider cores
  - 12 family-less speed cores
  - 84 processing cores, 8 monitors, 6 transformers, 5 utility blocks
- **Two new items:** `integration_component` and `extension_upgrade`.
- **134 survival recipes** registered through GTCEu's `IGTAddon` runtime hook:
  - one central component from AE2 processors/cores/fluix;
  - frames, cleanroom frames, glass, cleanroom glass;
  - 1:1 paint-ball dyeing into the four families;
  - pattern providers, speed cores, transformers;
  - seven processing-core types × six voltage tiers (forming yields 6, cutting 3);
  - four monitor tiers (HV stainless steel, EV titanium, IV tungsten steel, LuV HSS-S);
  - four extended monitors via `ae2:view_cell`;
  - 49 extended cores via the extension upgrade;
  - active transformer, cleanroom, both filter casings.
- **License split:**
  - code and the rest of the assets: MIT;
  - item textures derived from Applied Energistics 2: CC BY-NC-SA 3.0;
  - empty core / family-less frame assets derived from ExtendedAE: LGPL-3.0.
  - License texts and notices are shipped in `LICENSES/` and inside the jar
    (`META-INF/licenses/`, `META-INF/THIRD_PARTY_NOTICES.md`).

## Requirements

- Minecraft 1.20.1
- Forge 47.4.10
- GregTech CEu Modern 7.5.3+
- Applied Energistics 2 15.4.11+
- GuideME
- JEI 15.20.0.x (for pattern encoding)

## Verification

- `gradlew build` passes; artifact: `build/libs/gtai-beta1.0.0.jar`.
- Dev server starts and logs `registered 134 recipes` with no empty-ingredient or
  missing-tag errors.

## Known limitations

- No full in-game regression yet.
- All assembler recipes currently use a flat `EUt(30)` / `duration(200)` baseline.
- GT chance byproducts are not generated.
- The compiled jar is **non-commercial** because of the AE2-derived item textures
  (CC BY-NC-SA 3.0).
