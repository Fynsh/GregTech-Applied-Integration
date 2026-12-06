# Third-Party Notices

This project is primarily licensed under the **MIT License** (see [LICENSE](LICENSE)).
The exceptions are the assets listed below.

| Assets | Origin | License |
|---|---|---|
| `assets/gtai/textures/item/**` | Applied Energistics 2 (adapted) | CC BY-NC-SA 3.0 |
| `empty_matrix_core`, `matrix_frame` and the `f2pl/frame.png` base texture | ExtendedAE (adapted) | LGPL-3.0 |

## Applied Energistics 2 — item textures

- **Upstream project:** <https://github.com/AppliedEnergistics/Applied-Energistics-2>
- **Original textures/models copyright:**
  - © 2020, Ridanisaurus Rid (<https://github.com/Ridanisaurus/>)
  - © 2013–2020, AlgorithmX2 et al.
- **License:** CC BY-NC-SA 3.0
  (<https://creativecommons.org/licenses/by-nc-sa/3.0/>)
- **License text:** [LICENSES/CC-BY-NC-SA-3.0.txt](LICENSES/CC-BY-NC-SA-3.0.txt)
- **Covered files:** every file under
  `src/main/resources/assets/gtai/textures/item/`
  - `assembly_processing_pattern.png`
  - `circuit_assembly_processing_pattern.png`
  - `fluid_material_processing_pattern.png`
  - `material_processing_pattern.png`
  - `integration_component.png`
  - `extension_upgrade.png`
- **Changes made:** redrawn, recolored and/or adapted for this mod's items.
- **ShareAlike:** the covered textures remain under CC BY-NC-SA 3.0; they are not
  relicensed to MIT.

### Non-commercial notice

Because these textures are licensed **NonCommercial**, any distribution that
includes them (including the compiled mod jar and modpacks bundling it) must not be
primarily intended for or directed toward commercial advantage or monetary
compensation. The MIT license on the Java code does not override this restriction
for the combined distribution.

## ExtendedAE — empty core and family-less frame assets

- **Upstream project:** <https://github.com/GlodBlock/ExtendedAE>
- **Copyright:** © GlodBlock and the ExtendedAE contributors.
  Textures and models are credited upstream to **Sea_Kerman**.
- **License:** GNU Lesser General Public License v3.0 (LGPL-3.0)
- **License texts:**
  [LICENSES/LGPL-3.0.txt](LICENSES/LGPL-3.0.txt) and
  [LICENSES/GPL-3.0.txt](LICENSES/GPL-3.0.txt)
- **Covered files:**
  - `assets/gtai/textures/block/other/empty_core.png` (empty matrix core)
  - `assets/gtai/models/block/empty_matrix_core.json`
  - `assets/gtai/textures/block/f2pl/frame.png` (family-less matrix frame base)
  - `assets/gtai/models/block/matrix_frame.json`
- **Shared base texture:** `f2pl/frame.png` is also the base layer of the four
  normal family frames (`<family>_matrix_frame`), so those blocks use the same
  ExtendedAE-derived texture.
- **Changes made:** the assets were adapted/reused for the matrix frame and empty
  core blocks; the family frames add their own type overlay on top of the shared
  base.
- **Source availability:** the covered PNG/JSON files are part of this repository
  and are distributed with the compiled mod jar.
- **Copyleft:** the covered assets remain LGPL-3.0; they are not relicensed to MIT.

## Applied Energistics 2 — code

This mod links against Applied Energistics 2 at runtime but does **not** redistribute
AE2 code. AE2's code is licensed under **LGPL-3.0**; see the upstream
[LICENSE](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/main/LICENSE).
No AE2 source or binary is bundled in this project's jar.

## Compliance notes

- CC BY-NC-SA 3.0 text: `LICENSES/CC-BY-NC-SA-3.0.txt`.
- LGPL-3.0 and GPL-3.0 texts: `LICENSES/LGPL-3.0.txt`, `LICENSES/GPL-3.0.txt`.
- All three texts and this notice are shipped inside the mod jar under
  `META-INF/licenses/` and `META-INF/THIRD_PARTY_NOTICES.md`.
- The MIT license text is shipped inside the mod jar as `META-INF/LICENSE`.
- The rest of the project — Java source code, other block models/textures, data
  files, language files and documentation — is MIT unless a file says otherwise.
- This project is not affiliated with, sponsored by, or endorsed by Applied
  Energistics 2, ExtendedAE or their contributors.
