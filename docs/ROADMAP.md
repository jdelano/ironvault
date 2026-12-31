# Roadmap: what's left for feature parity with AE2 and its add-ons

Compared against Applied Energistics 2 and its popular add-ons (ExtendedAE, Advanced AE, MEGA Cells, AE2 Things,
AE2WTLib, Applied Flux, Applied Mekanistics, Merequester and others). Effort: S small, M medium, L large.

Last checked against the code in December 2026 (0.9.0 in progress). The add-on survey behind it came from GitHub and CurseForge
pages, so add-ons may have gained features since.

## Storage

- **Bulk Disk:** one item type, a practically unlimited count, and nugget↔ingot↔block compression. (M–L)
- **A disk with no type limit, and a disk that holds items and fluids together.** (S–M)
- **One-disk cable part.** (S)

## Autocrafting

Nothing left from the survey: everything listed here is done (see the end of this page).

## Automation and IO

- **Vacuum:** pulls dropped items in an area into the network. (S)

## Wireless and terminals

- **Auto-stock:** keeps set amounts in your whole inventory. Restock only refills the hotbar. (S)
- **View cells:** preset terminal filters. (S)

## Power

- **Dense Power Cell** (eight Power Cells around a storage chip), if a big base ever needs more intake buffer. FE Disks
  already store FE in bulk (1M to 262G each) and pay the network's upkeep when the cells run dry, so it waits until
  someone runs short. (S)

## Quality of life

- **Network analyser tool.** Jade covers part of this. (M)
- **Storage and Conversion Monitor parts.** (M)

## Other mods

- **Native EMI:** waiting on an official 26.1 build. EMI loads Iron Vault's JEI plugin in the meantime.
- **Botania mana, Ars Nouveau source, ProjectE EMC, XP storage:** M–L each, depending on which of those mods have
  26.1 builds.

## Documentation

- **A public documentation page**, since the repository is private.

## Probably not, unless players really ask for it

- **Memory Card** to copy one device's settings to another. Few devices have settings worth copying: Interfaces and Job
  Requesters come closest, and their entries are rarely the same twice.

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
near-instant Advanced Autocrafters (bulk crafting); terminal search by tooltip text; the IO Port mode on the Disk
Workbench; the crafting preview's tree view; Mekanism chemicals (Applied Mekanistics' ground: chemical disks,
terminals, buses, Interfaces with tubes, processing patterns); the in-game guide (GuideME); the Autocrafting Card in
regular Interfaces; cheaper advanced recipes; encode and upload (pattern trees included); Pattern Access search and highlight; the Network Visualizer; big networks kept fast (an index of what storage holds, kept lists, terminals sending only changes, plain cables not ticking; benchmarked on a network at the size cap).

## Done in 0.9.0 so far

Requesting fluids and chemicals from a terminal; pattern tools (×2/÷2 in the encoder; the Pattern Editor multiplies,
divides and replaces ingredients in up to 27 patterns at once); Level Emitter modes: latched (low to full), while crafting,
and to craft (a job's request runs a farm by redstone); Infinite Cobblestone and Water Disks; the Storage Bus limit; the Portable
Vault; Quantum and Singularity disks (64M and 256M items); Disk Drives and Pattern Providers keep their contents when
broken, with their settings (packing tape itself is left to other mods). The combined import/export bus from the
survey is the Advanced Interface, which pushes into and pulls from the machine beside it per entry. The Accelerator Card
(machines at 2x, 4x or 8x for FE, with a server config and an exclude tag).

## Done since the 0.5 add-on survey

Job Requester (with fluid targets), Level Emitter, Redstone Card, Exporter "craft if missing" and "keep N" modes, tag
and mod filters, Pattern Provider blocking mode, wireless Magnet, Restock, Pick Block and Universal cards, the wireless
terminal hotkey, Interface and Advanced Interface (block and slim part), pattern substitutes, byproducts in plans,
spare Autocrafters lending speed, Network Lock with User and Admin roles, the Advanced Disk Drive (20 disks, filter,
priority, Void excess), Exact and fuzzy filters, Block Breaker and Block Placer with the Autocrafting Card, REI and Jade
support, translation-ready text, AE2 storage cells in Disk Drives, one job's steps run on several Autocrafters at
once, the Disk Workbench (a disk's own filter, AE2 cell partitions, moving contents between disks and cells), Galactic
and Cosmic disk tiers (4M and 16M), and the Advanced and Stellar Vault Circuits.
