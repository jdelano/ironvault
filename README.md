# Ironvault

**Channel-free item storage for Minecraft 26.1.2 (NeoForge).**

Ironvault is a full storage, management and retrieval system in the spirit of Applied Energistics 2, minus the parts that make AE2 hard to get into:

- **No channels.** Every connected cable and device is one network. Connect as many devices as you like.
- **Simple power.** Networks run on FE (Forge Energy). A copper Solar Panel or Coal Generator feeding a Power Cell is all a starter network needs. Other mods' FE generators work too. Power can be turned off in the config.
- **Useful from the first hour.** Power is built from copper, cobblestone and glass. Storage uses iron, gold and redstone. You can link chests you already own before you ever craft a disk.
- **It teaches itself.** Hold Shift over any Ironvault item for a short how-to, and follow the *Ironvault* advancement tab for a guided path. Every recipe shows up in your recipe book once you pick up iron or copper.
- **JEI support (optional).** Use JEI's "+" button to fill the Crafting Terminal from storage, press R or U on items in a Terminal, and drag items into Importer/Exporter filters.

![Ironvault devices in a world](docs/images/overview.png)

## Getting started

1. **Power:** craft a **Solar Panel** or **Coal Generator** (copper, no redstone) and a **Power Cell**, and place them next to each other.
2. Craft some **Vault Circuits** (iron, gold, redstone). Every storage device uses one.
3. Craft **Cable** (copper + redstone, 8 at a time) and connect it to the Power Cell.
4. Craft a **Chest Link** and place it against a chest you already use. That chest is now network storage.
5. Craft a **Terminal**, connect it, and open it. You'll see every item from every linked chest in one searchable, sortable view.

When the chests fill up, add a **Disk Drive** and **Storage Disks** for dense storage.

## Power

| Device | Upkeep (FE/tick) |
|---|---|
| Cable, Power Cell | 0 |
| Terminal, Chest Link | 1 |
| Crafting Terminal | 2 |
| Disk Drive | 1 + 1 per disk |
| Importer, Exporter | 2 + 1 per upgrade |

- **Power Cell:** stores 100,000 FE and accepts FE from any side, from Ironvault generators or any other mod's. Every network needs at least one. Right-click it to see stored energy and the network's upkeep.
- **Solar Panel:** 8 FE/tick in daylight with open sky (half in rain). One panel runs a small network day and night.
- **Coal Generator:** 20 FE/tick from any furnace fuel. Hoppers can feed it.
- **Out of power:** the network goes offline (Terminals show "No power", Importers and Exporters stop). Nothing is lost. It restarts once the Power Cells hold a second's worth of upkeep.
- **Config:** `config/ironvault-common.toml` has `requirePower` (default `true`) and both generators' output.

## Blocks and items

| | What it does |
|---|---|
| **Cable** | Connects devices. Devices that touch each other connect without cable, too. |
| **Terminal** | Shows everything in the network. Left-click takes a stack, right-click takes half, shift-click sends a stack to your inventory. Click with an item to store it, or shift-click items in your inventory to store them. Search by name, or type `@modid` to filter by mod. Right-click the search box to clear it. Sort by count, name or mod. |
| **Crafting Terminal** | A Terminal with a 3×3 crafting grid. After each craft, emptied grid slots refill from storage, so one shift-click on the result crafts as many as your storage allows. The ✕ button returns the grid to storage. |
| **Chest Link** | Adds the inventory it faces (any block with an item handler) to the network. |
| **Disk Drive** | Holds 8 Storage Disks. Its screen shows a fill bar and a green/amber/red light for each disk, plus a total for the drive. New item types go to disks before linked chests. |
| **Storage Disks** | Iron: 4,096 items / 64 types · Gold: 16,384 / 64 · Diamond: 65,536 / 128 · Netherite: 262,144 / 256. Made from a Disk Housing plus a Storage Chip. Sneak-use an empty disk to get both back. |
| **Importer** | Pulls items from the inventory it faces into the network (16 every half second). With an empty filter it imports everything. A filter can be set to *Only listed items* or *All but listed*. |
| **Exporter** | Pushes the items in its filter from the network into the inventory it faces, which is good for feeding furnaces and machines. |
| **Wireless Terminal** / **Wireless Crafting Terminal** | Sneak-use on any network block to bind it, then open it from up to 64 blocks away. Upgrade cards go in the side panel of its screen. |
| **Power Cell, Solar Panel, Coal Generator** | See [Power](#power). |

Facing devices (Chest Link, Importer, Exporter) point at the block you clicked when you placed them.

## Upgrade cards

Up to 4 cards per device, placed in the side panel of its screen.

| Card | Goes in | Effect |
|---|---|---|
| **Range Upgrade** | Wireless terminals | +64 blocks range each (up to 320) |
| **Dimensional Upgrade** | Wireless terminals | Unlimited range, from any dimension. The network's area must stay loaded. |
| **Speed Upgrade** | Importer, Exporter | Transfers more often: every 10 → 6 → 4 → 2 → 1 ticks |
| **Stack Upgrade** | Importer, Exporter | Doubles the items moved per transfer: 16 → 32 → 64 → 128 → 256 |

## Recipes

Power uses copper, storage uses iron, gold and redstone, and the higher disk tiers ramp up.

| Item | Recipe |
|---|---|
| Solar Panel | `GGG` / `CCC`: glass, copper ingot |
| Coal Generator | `CCC` / `CFC` / `SSS`: copper ingot, furnace, cobblestone |
| Power Cell | `ICI` / `CBC` / `ICI`: iron, copper ingot, block of copper |
| Vault Circuit ×2 | ` R ` / `IGI` / ` R `: iron ingot, gold ingot, redstone |
| Cable ×8 | `CRC`: copper ingot, redstone |
| Terminal | `IGI` / `ICI` / `IRI`: iron, glass pane, circuit, redstone |
| Crafting Terminal | Terminal + crafting table + circuit (shapeless) |
| Disk Drive | `III` / `CHC` / `III`: iron, circuit, chest |
| Chest Link | Cable + circuit + chest (shapeless) |
| Importer / Exporter | Cable + circuit + hopper / dropper (shapeless) |
| Disk Housing | `IPI` / `I I` / `III`: iron, glass pane |
| Iron Storage Chip | `RIR` / `ICI` / `RIR`: redstone, iron, circuit |
| Gold Storage Chip | `GRG` / `XCX` / `GXG`: gold, redstone, circuit, **3 Iron Chips** |
| Diamond Storage Chip | `DRD` / `XCX` / `DXD`: diamond, redstone, circuit, **3 Gold Chips** |
| Netherite Storage Chip | `DND` / `XCX` / `DXD`: diamond, netherite ingot, circuit, **3 Diamond Chips** |
| Storage Disk (any tier) | Disk Housing + Storage Chip (shapeless) |
| Wireless Terminal | ` E ` / `GTG` / ` G `: ender pearl, gold, Terminal |
| Wireless Crafting Terminal | Wireless Terminal + crafting table + circuit (shapeless) |
| Range Upgrade | ` E ` / `GCG` / ` R `: ender pearl, gold, circuit, redstone |
| Dimensional Upgrade | `EDE` / `DXD` / `EDE`: eye of ender, diamond, Range Upgrade |
| Speed Upgrade | `RSR` / `SCS` / `RSR`: redstone, sugar, circuit |
| Stack Upgrade | `RHR` / `ICI` / `RHR`: redstone, chest, iron, circuit |

## How disk contents are stored

A disk item carries only an ID and a small usage summary. Its contents live in the world's save data (`data/ironvault/disks.dat`), so item stacks stay tiny however full a disk is. Each disk tier also limits how many item types it holds (as AE2 does), which keeps the save file bounded. NeoForge writes the file atomically, so a crash mid-save can't corrupt it. A disk copied in creative shares its contents with the original and is only counted once. Disks only work in the world they were filled in.

## Screenshots

| Terminal | Crafting Terminal | Importer filter |
|---|---|---|
| ![Terminal](docs/images/terminal.png) | ![Crafting Terminal](docs/images/crafting_terminal.png) | ![Importer](docs/images/importer.png) |

## Building

Requires **JDK 25**.

```bash
./gradlew build
```

The mod jar is written to `build/libs/`. Useful tasks:

- `./gradlew runClient`: launch a development client
- `./gradlew runGameTestServer`: run the automated in-world tests (`src/main/java/dev/ironvault/gametest`)
- `python3 tools/gen_assets.py`: regenerate textures, models, recipes, loot tables, advancements and the English lang file (needs Pillow)

## How it works (for contributors)

- `power/`: Power Cell, generators and the FE helpers. Each network charges its total upkeep to its Power Cells once per tick (`StorageNetwork.updatePower`).
- `compat/jei/`: optional JEI plugin, loaded only when JEI is installed.
- `network/`: a network is found by flood-filling from any block that implements `NetworkBlock`. Results are cached per level, and the cache is cleared whenever a network block is placed or removed. Storage is gathered fresh on each operation, so swapping disks or filling a chest by hand is seen right away.
- `storage/`: disk contents live in world saved data keyed by a UUID on the disk item, so item stacks stay small however full a disk is.
- `menu/` and `packet/`: the Terminal grid isn't made of real slots. The server sends the network contents when they change, and the client sends click actions back.
- Chest Links, Importers and Exporters use NeoForge's `ResourceHandler` transfer API, so they work with vanilla and modded inventories.

## Not in this version

Autocrafting (crafting patterns and crafting CPUs), fluid storage, and EMI/REI integration aren't implemented yet.

## License

MIT. See [LICENSE](LICENSE).
