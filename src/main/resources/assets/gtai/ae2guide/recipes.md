---
navigation:
  title: Recipe Chain
  position: 90
  icon: extension_upgrade
item_ids:
  - gtai:extension_upgrade
---

# Recipe Chain

Except for dyeing, the extension upgrade and the guide book, **every recipe is made in a GT assembler**
(30 EU/t, 200 ticks; monitors take 400 ticks). Listed from the seed upwards.

<div class="notification is-info">
  GT recipes do not show up in this guide's `RecipeFor` tag (custom recipe types need extra support);
  look up this mod's items in JEI for the full recipes.
</div>

## Seed: Applied Integration Component

<ItemImage id="integration_component" scale="2" float="left" />

| Input | Amount |
| --- | --- |
| AE2 calculation processor | 1 |
| AE2 logic processor | 1 |
| AE2 engineering processor | 1 |
| AE2 annihilation core | 1 |
| AE2 formation core | 1 |
| Fluix crystal | 5 |

Yields **5 components**.

<br clear="all" />

## Basic parts

| Output | Inputs | Yield |
| --- | --- | ---: |
| Empty core | 1 component + 1 aluminium frame + 144 mB polyethylene | 2 |
| Matrix frame | 1 component + 4 aluminium frames + 1152 mB polyethylene (or 912 mB PVC) | 4 |
| Matrix glass | 1 component + 8 tempered glass + 1152 mB polyethylene (or 912 mB PVC) | 8 |
| Cleanroom frame | 1 component + 4 stainless steel frames + 24 polyethylene foil + 1152 mB concrete | 4 |
| Cleanroom glass | 1 component + 8 GT cleanroom glass | 8 |

The polyethylene and PVC lines yield exactly the same output — use whichever you have.

## Dyeing (crafting table)

Generic frame + the matching lumen paint ball gives a family frame (shapeless; cleanroom frames work the same):

| Colour | Family |
| --- | --- |
| Green | Assembly |
| Lime | Circuit Assembly |
| Cyan | Material |
| Blue | Fluid Material |

## Interior cores

| Output | Inputs | Yield |
| --- | --- | ---: |
| Pattern provider core | 1 empty core + 1 AE2 pattern provider | 2 |
| Speed core (per voltage) | 1 empty core + 1 AE2 speed card + 1 hatch of the same tier | 2 |
| Transformer (per voltage) | 1 empty core + 1 GT transformer of the same tier | 1 |
| Assembly / circuit assembly / extracting / solidifying / macerating core | 1 empty core + 1 matching GT machine | 1 |
| Cutting core | 1 empty core + cutter + lathe + wiremill | 3 |
| Forming core | 1 empty core + extruder + bender + compressor + forge hammer + forming press + packer | 6 |

The machine's tier decides the core's tier (an `lv_` machine yields an `lv_` core, and so on).

## Monitors

| Output | Inputs |
| --- | --- |
| Basic monitor | 1 empty core + 1 stainless steel frame + 1 component + 1 HV sensor |
| Advanced monitor | 1 empty core + 1 titanium frame + 1 component + 1 EV sensor |
| Elite monitor | 1 empty core + 1 tungsten steel frame + 1 component + 1 IV sensor |
| Ultimate monitor | 1 empty core + 1 HSS-S frame + 1 component + 1 LuV sensor |

**Extended monitors** = the matching monitor + 1 AE2 view cell (`ae2:view_cell`).

## Extension upgrade and extended cores

<ItemImage id="extension_upgrade" scale="2" float="left" />

The extension upgrade is a **shapeless crafting recipe**: 1 fluix upgrade smithing template + 1 component.

With the upgrade in hand:

| Output | Inputs |
| --- | --- |
| Extended pattern provider core | 1 upgrade + 2 normal pattern provider cores |
| Extended speed core | 1 upgrade + 2 normal speed cores of the same tier |
| Extended processing core | 1 upgrade + 2 normal processing cores of the same tier and process |

<br clear="all" />

## Other functional parts

| Output | Inputs |
| --- | --- |
| Integrated cleanroom | 1 component + 1 GT cleanroom |
| Filter casing | 1 component + 1 GT filter casing |
| Sterile filter casing | 1 component + 1 GT sterile filter casing |
| Active transformer | 1 component + 1 GT active transformer |
| Applied Integration Guide | 1 book + 1 component (shapeless) |
