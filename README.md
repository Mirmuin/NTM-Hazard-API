# NTM Hazard API

Adds NTM HBM hazard data to registered items and blocks through a JSON configuration file.

- **Minecraft:** Forge 1.7.10
- **Required mod:** NTM HBM (`hbm`)
- **Configuration:** `config/NTMHazard.json`

## What it does

- Registers HBM hazard data for vanilla items and content from other mods.
- Supports item and block registry IDs (`modid:item_name`).
- Supports specific metadata variants.
- Supports OreDictionary entries.
- Assigns multiple HBM hazard types to one target.
- Passes hazard values to HBM's existing hazard system. It does not add a separate hazard system or new hazard types.
- Supports HBM's `override` and `mutex` settings.

## Requirements

- Minecraft 1.7.10
- Minecraft Forge for 1.7.10
- NTM HBM (`hbm`)

CustomThings is optional. Its item variants can be targeted using the registry ID and `metadata` value.

UniMixins, ASJCore, AppleCore, CodeChickenCore, and GTNHLib are not required by this addon.

## Installation

1. Install Minecraft Forge 1.7.10 and a compatible NTM HBM build.
2. Put `NTM_Hazard_API_1.7.10_v1.0.jar` in the instance's `mods` folder.
3. Launch the game once. The addon creates `config/NTMHazard.json` if it does not exist.
4. Edit `NTMHazard.json` and restart Minecraft to apply the changes.

## Configuration

File: `config/NTMHazard.json`

The file contains a top-level `data` array. Each entry defines one target and its hazard values.

| Property | Type | Description |
|---|---|---|
| `data` | array | List of hazard rules. |
| `item` | string | Full registry ID of an item or block, for example `minecraft:iron_ingot`. Use either `item` or `oreDict`. |
| `oreDict` | string | OreDictionary name used as the target. Use either `oreDict` or `item`. |
| `metadata` | integer | Item metadata variant. Used with `item`; defaults to `0`. |
| `hazards` | object | HBM hazard names and their numeric levels. Must contain at least one entry. |
| `override` | boolean | Passes the override flag to HBM when adding each hazard entry. Defaults to `false`. |
| `mutex` | integer | Sets the mutex value on the HBM hazard data. |

Each rule must specify **exactly one** target selector: `item` or `oreDict`.

Hazard names are resolved from the installed HBM build. Hazard levels must be finite, non-negative numbers. The available hazard names and their in-game behavior depend on that HBM build.

### Example

```json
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

The values above are examples. Use hazard names available in your installed HBM build.

## Important notes

- Configuration is loaded during Forge post-initialization. Target items and blocks must be registered by that point.
- Changes to `NTMHazard.json` require a full game restart. Live reload is not supported.
- `metadata` selects an item variant; arbitrary NBT-based matching is not supported.
- Compatibility with an HBM fork depends on the HBM hazard classes and method signatures used by the addon being present.
