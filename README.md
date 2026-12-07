# Ironvault

**Channel-free item storage for Minecraft 26.1.2 (NeoForge).**

Ironvault is a full storage, management and retrieval system in the spirit of Applied Energistics 2, minus the parts that make AE2 hard to get into:

- **No channels.** Every connected cable and device is one network. Connect as many devices as you like.
- **Useful from the first hour.** Everything is built from iron, gold, copper and redstone. You can link chests you already own before you ever craft a disk.
- **No power and no controller.** Place it, connect it, and it works.
- **It teaches itself.** Hold Shift over any Ironvault item for a short how-to, and follow the *Ironvault* advancement tab for a guided path. Every recipe shows up in your recipe book once you pick up iron or copper.

![Ironvault devices in a world](docs/images/overview.png)

## Getting started

1. Craft some **Vault Circuits** (iron, gold, redstone). Every device uses one.
2. Craft **Cable** (copper + redstone, 8 at a time).
3. Craft a **Chest Link** and place it against a chest you already use. That chest is now network storage. Link as many chests, barrels or modded inventories as you want.
4. Craft a **Terminal**, connect it with cable, and open it. You'll see every item from every linked chest in one searchable, sortable view.

When the chests fill up, add a **Disk Drive** and **Storage Disks** for dense storage.

## Blocks and items

| | What it does |
|---|---|
| **Cable** | Connects devices. Devices that touch each other connect without cable, too. |
| **Terminal** | Shows everything in the network. Left-click takes a stack, right-click takes half, shift-click sends a stack to your inventory. Click with an item to store it, or shift-click items in your inventory to store them. Search by name, or type `@modid` to filter by mod. Right-click the search box to clear it. Sort by count, name or mod. |
| **Crafting Terminal** | A Terminal with a 3×3 crafting grid. After each craft, emptied grid slots refill from storage, so one shift-click on the result crafts as many as your storage allows. The ✕ button returns the grid to storage. |
| **Chest Link** | Adds the inventory it faces (any block with an item handler) to the network. |
| **Disk Drive** | Holds 8 Storage Disks. New item types go to disks before linked chests. Items already stored somewhere keep stacking there. |
| **Storage Disks** | Iron: 4,096 items / 64 types · Gold: 16,384 / 64 · Diamond: 65,536 / 128 · Netherite: 262,144 / 256. The tooltip shows how full a disk is. Contents survive moving a disk between drives. |
| **Importer** | Pulls 16 items every half second from the inventory it faces into the network. With an empty filter it imports everything. A filter can be set to *Only listed items* or *All but listed*. |
| **Exporter** | Pushes the items in its filter from the network into the inventory it faces, which is good for feeding furnaces and machines. |
| **Wireless Terminal** | Sneak-use it on any network block to bind it, then open the Terminal from anywhere within 128 blocks in the same dimension. |

Facing devices (Chest Link, Importer, Exporter) point at the block you clicked when you placed them.

## Recipes

Every recipe uses early-game materials, except the two highest disk tiers.

| Item | Recipe |
|---|---|
| Vault Circuit ×2 | ` R ` / `IGI` / ` R `: iron ingot, gold ingot, redstone |
| Cable ×8 | `CRC`: copper ingot, redstone |
| Terminal | `IGI` / `ICI` / `IRI`: iron, glass pane, circuit, redstone |
| Crafting Terminal | Terminal + crafting table + circuit (shapeless) |
| Disk Drive | `III` / `CHC` / `III`: iron, circuit, chest |
| Chest Link | Cable + circuit + chest (shapeless) |
| Importer | Cable + circuit + hopper (shapeless) |
| Exporter | Cable + circuit + dropper (shapeless) |
| Iron Storage Disk | `IRI` / `ICI` / `III` |
| Gold Storage Disk | `GRG` / `GCG` / `GGG` |
| Diamond Storage Disk | `DRD` / `DCD` / `DDD` |
| Netherite Storage Disk | `DND` / `RCR` / `DDD`: diamond, netherite ingot, redstone, circuit |
| Wireless Terminal | ` E ` / `GTG` / ` G `: ender pearl, gold, Terminal |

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

- `network/`: a network is found by flood-filling from any block that implements `NetworkBlock`. Results are cached per level, and the cache is cleared whenever a network block is placed or removed. Storage is gathered fresh on each operation, so swapping disks or filling a chest by hand is seen right away.
- `storage/`: disk contents live in world saved data keyed by a UUID on the disk item, so item stacks stay small however full a disk is.
- `menu/` and `packet/`: the Terminal grid isn't made of real slots. The server sends the network contents when they change, and the client sends click actions back.
- Chest Links, Importers and Exporters use NeoForge's `ResourceHandler` transfer API, so they work with vanilla and modded inventories.

## Not in this version

Autocrafting (crafting patterns and crafting CPUs), fluid storage, and JEI/EMI recipe transfer aren't implemented yet.

## License

MIT. See [LICENSE](LICENSE).
