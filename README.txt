NTM Hazard API is a lightweight addon for Minecraft Forge 1.7.10 that connects items from other mods to the hazard mechanics already implemented by NTM HBM.

Instead of adding a separate radiation or damage system, the addon registers HBM HazardData for selected Forge registry entries. This allows existing HBM systems to process and display the assigned hazards.

All rules are loaded from config/NTMHazard.json. Items can be targeted using their full registry ID (modid:item_name), metadata-specific variants, or OreDictionary names.

The same configuration format works with vanilla Minecraft, NTM HBM, CustomThings and other mods, provided their items have been registered before Forge post-initialization.

NTM Hazard API requires Forge 1.7.10 and NTM HBM. CustomThings is optional. No Mixin framework or additional helper libraries are required.
