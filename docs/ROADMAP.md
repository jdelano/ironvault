# Roadmap: what's left for feature parity with AE2 and its add-ons

Compared against Applied Energistics 2 and its popular add-ons (ExtendedAE, Advanced AE, MEGA Cells, AE2 Things,
AE2WTLib, Applied Flux, Applied Mekanistics, Merequester and others). Effort: S small, M medium, L large.

Last checked against the code in December 2026 (0.8.0). The add-on survey behind it came from GitHub and CurseForge
pages, so add-ons may have gained features since.

## Storage

- **Bulk Disk:** one item type, a practically unlimited count, and nugget↔ingot↔block compression. (M–L)
- **Infinity disk** for water, cobblestone and the like. Today this only works through an AE2 add-on cell with AE2
  installed. (S)
- **IO Port:** empties a disk or AE2 cell into the network, or fills one from it, automatically. The Disk Workbench
  already moves contents from one disk or cell to another by hand. (S–M)
- **A disk with no type limit, and a disk that holds items and fluids together.** (S–M)
- **Tiers past Cosmic** (16.7M items), to match MEGA Cells' largest (256M). (S)
- **Portable disk** with its own terminal. (S)
- **One-disk cable part.** (S)
- **A per-item limit on the Storage Bus.** (S)

## Autocrafting

- **Pattern tools:** multiply or divide amounts, and replace an ingredient. (S)
- **Pattern Access Terminal:** search by output or ingredient, and highlight a provider in the world. (S)
- **"Encode and upload":** a new pattern goes straight into a provider. (S)
- **A tree view in the crafting preview.** (M)
- **Level Emitter extras:** a crafting mode (a signal while a craft is running, or a craft started by redstone) and a
  latched threshold. (S)

## Automation and IO

- **Combined import/export bus.** (S)
- **Vacuum:** pulls dropped items in an area into the network. (S)
- **Memory Card** to copy settings, and **packing tape** to move a device with its contents. (S each)
- **Machine accelerator**, behind a config option. (S)

## Wireless and terminals

- **Auto-stock:** keeps set amounts in your whole inventory. Restock only refills the hotbar. (S)
- **View cells:** preset terminal filters. (S)

## Power

- **Bigger Power Cell.** The current one holds 100,000 FE. (S)

## Quality of life

- **Network analyser tool.** Jade covers part of this. (M)
- **Storage and Conversion Monitor parts.** (M)

## Other mods

- **Mekanism chemicals and native EMI:** waiting on official 26.1 builds of those mods. EMI loads Iron Vault's JEI
  plugin in the meantime.
- **Botania mana, Ars Nouveau source, ProjectE EMC, XP storage:** M–L each, depending on which of those mods have
  26.1 builds.

## Documentation

- **An in-game guidebook** with GuideME, which AE2 uses and which has a 26.1 build.
- **A public documentation page**, since the repository is private.

## Left out on purpose

Channels, P2P tunnels, Spatial IO, the Matter Cannon, quartz growth and inscribers. They add complexity that Iron
Vault's channel-free design avoids, or have little use without AE2's own materials.

## Done in 0.6.1 to 0.8.0

Curios slot for wireless terminals; wireless Pattern Encoding, Pattern Access, Crafting Status and Universal Terminals;
the itemized crafting preview; FE Disks, the FE Card and power through providers and interfaces; the Charging Card;
the Advanced Pattern Provider (up to 45 slots) with faces chosen per ingredient in the pattern; stonecutting and
smithing patterns; encoding a whole pattern tree; standalone Autocrafters (Network/Standalone switch, Keep and reserved
slots, per-pattern result destination, Interfaces as junctions between networks, power through an FE Card); the
Ferrite Bead (keeps neighbouring networks apart, power still crosses); Speed Upgrades on the regular Autocrafter and
near-instant Advanced Autocrafters (bulk crafting); terminal search by tooltip text.

## Done since the 0.5 add-on survey

Job Requester (with fluid targets), Level Emitter, Redstone Card, Exporter "craft if missing" and "keep N" modes, tag
and mod filters, Pattern Provider blocking mode, wireless Magnet, Restock, Pick Block and Universal cards, the wireless
terminal hotkey, Interface and Advanced Interface (block and slim part), pattern substitutes, byproducts in plans,
spare Autocrafters lending speed, Network Lock with User and Admin roles, the Advanced Disk Drive (20 disks, filter,
priority, Void excess), Exact and fuzzy filters, Block Breaker and Block Placer with the Autocrafting Card, REI and Jade
support, translation-ready text, AE2 storage cells in Disk Drives, one job's steps run on several Autocrafters at
once, the Disk Workbench (a disk's own filter, AE2 cell partitions, moving contents between disks and cells), Galactic
and Cosmic disk tiers (4M and 16M), and the Advanced and Stellar Vault Circuits.
