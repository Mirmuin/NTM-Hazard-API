# NTM Hazard API

Assign NTM HBM hazard effects to registered items from vanilla Minecraft
and other mods through a lightweight JSON configuration.

## Overview

**NTM Hazard API** is a lightweight addon for Minecraft Forge 1.7.10
that connects registered items to the hazard mechanics provided by NTM
HBM.

Instead of implementing a separate radiation, heat, or explosive-effect
system, the addon registers hazard data with HBM. The existing HBM
hazard handlers remain responsible for processing those effects in-game.

Rules are configured in `config/NTMHazard.json`. Each rule can target an
item by its full registry ID (`modid:item_name`), a specific metadata
variant, or an OreDictionary name. This makes it possible to configure
vanilla items, NTM items, CustomThings variants, and items from other
mods in one file.

For mods that represent multiple item variants with a shared registry
ID, the `metadata` field selects the intended variant. For example,
CustomThings variants can be targeted through `customthings:item` with
the appropriate metadata value.

## Features

-   Assign multiple NTM HBM hazard types to one item.
-   Target items using Forge registry IDs.
-   Target metadata-specific item variants.
-   Apply hazard data through OreDictionary entries.
-   Configure HBM's `override` and `mutex` behavior.
-   Load all rules from one JSON configuration file.
-   Use HBM's existing hazard implementation instead of duplicating its
    gameplay logic.

## Requirements

-   Minecraft 1.7.10
-   Minecraft Forge for 1.7.10
-   NTM HBM (`hbm`)

CustomThings is optional. Its items can be targeted like items from any
other mod, using their registry ID and metadata.

UniMixins, ASJCore, AppleCore, CodeChickenCore, and GTNHLib are not
required by this addon.

## Installation

1.  Install Minecraft Forge 1.7.10 and a compatible NTM HBM build.
2.  Place `NTM_Hazard_API_1.7.10_v1.0.jar` in the instance's `mods`
    folder.
3.  Launch the game once. The addon creates `config/NTMHazard.json` if
    it does not exist.
4.  Edit the JSON file and restart Minecraft to apply the changes.

## Configuration example

``` json
{
  "data": [
    {
      "item": "minecraft:iron_ingot",
      "hazards": {
        "RADIATION": 10.0
      }
    },
    {
      "item": "customthings:item",
      "metadata": 2,
      "hazards": {
        "RADIATION": 60.0,
        "HOT": 9.0,
        "HYDROACTIVE": 9.0
      }
    },
    {
      "oreDict": "dustUranium",
      "hazards": {
        "RADIATION": 25.0
      }
    }
  ]
}
```

The example values are illustrative. Hazard names and their gameplay
behavior come from the installed HBM build.

## Important notes

-   The configuration is loaded during Forge post-initialization. Items
    must already be registered at that point.
-   Changes to `NTMHazard.json` require a full game restart; live reload
    is not provided.
-   The `item` selector supports metadata, but not arbitrary NBT-based
    matching.
-   Compatibility with HBM forks depends on the presence of the HBM
    classes and method signatures used by the addon.
-   NTM Hazard API registers hazard data only. It does not add new
    hazard types or replace HBM's own hazard processing.

## Credits

**Name:** NTM Hazard API\
**Version:** 1.0\
**Author:** Mirmain\
**Minecraft:** 1.7.10
