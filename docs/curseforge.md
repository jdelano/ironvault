# Iron Vault

**Searchable storage from day one that grows into a full network: autocrafting, wireless terminals, power for your machines, and a classic Mac look.**

Iron Vault is a storage and autocrafting mod for NeoForge. If you've played Applied Energistics 2, the pieces will feel familiar: disks, terminals, cable parts, patterns and autocrafters. What's different is how easy it is to start, and how far it goes once you have.

- **No channels.** Every cable and device you connect is one network, as big as you like.
- **Useful on day one.** One Vault Chest is searchable storage, with no power and no redstone.
- **Simple power, or none.** A Solar Panel or a few Potato Batteries run a starter network, and power can be turned off in the config.
- **One connection per machine.** A Pattern Provider or Interface feeds a machine its items, and with an FE Card it powers the machine too.
- **Built for big bases.** Tested on a network at the size cap, with 500 drives of the biggest disks, 10,000 kinds of items and 400 Autocrafters crafting non-stop: Iron Vault's share of a tick there is about 5 ms.
- **It teaches itself.** An in-game guide book, a short how-to on every item (hold Shift), and an advancement tab that walks you through.

![Iron Vault devices in a world](overview.png)

## Start with one chest

Craft a **Vault Chest** from planks, a glass pane, a Copper Storage Chip and two Cables. It comes with a disk inside: right-click it for a searchable terminal, and swap in a bigger disk any time. Link several with Cable and they share one inventory.

When you want more, add a Power Cell, a Terminal, and a Chest Link on each chest you already own. The same cables carry the whole network, so nothing you built on day one goes to waste.

## Storage

- **Storage Disks** in eight tiers, from Copper (1,024 items) to Cosmic (almost 17 million). A **Disk Drive** holds 10 and shows each one's fill on its front; an **Advanced Disk Drive** holds 20, with a filter, a priority, and **Void excess** for a farm's overflow.
- **Fluid Disks** keep fluids beside your items, **FE Disks** store power for your machines, and with Mekanism, **Chemical Disks** hold its gases and liquids.
- **Chest Links** add the chests, barrels and other mods' inventories you already have to the network. **Storage Buses** do the same with filters, priorities and access modes, on tanks too.
- **Disk Workbench:** give one disk its own filter, which travels with it into any drive; move a disk's contents onto another; or, as an **IO Port**, empty disks into the network or fill them from it.

## Terminals

- **Search** by name, by mod (`@create`), by tag (`#c:ingots`) or by what the tooltip says, enchantments included (`~sharpness`), and combine them (`#c:ingots iron`, `~mending pickaxe`).
- **Sort** by count, name or mod, show only what you can craft, and widen it up to 15 columns. Every terminal remembers how you left it.
- **Fill and empty** buckets and tanks right in the grid, and Shift-drag across your inventory to store many stacks at once.
- **Crafting Terminal:** a 3×3 grid that refills from storage, so one shift-click crafts as many as you can afford. With JEI or REI, "+" fills it from storage and Ctrl-click orders whatever's missing.

![The Terminal showing only what the network can craft](terminal_craftable.png)

## Autocrafting

**Patterns**

- **Encode without the ingredients** in a Pattern Encoding Terminal: crafting, processing (items, fluids and chemicals in and out), stonecutting and smithing. With JEI or REI, press "+" on any recipe from any mod.
- **Encode a whole tree at once:** the item and every part it needs that has no pattern yet, after a list where you choose what to include. With upload on, new patterns go straight into the right Autocrafter or Pattern Provider.
- **Substitutes:** any planks do for oak, and a worn or charged item stands in for a new one.
- **Pattern tools:** double or halve a processing pattern's amounts as you encode it, and use the **Pattern Editor** to multiply, divide or replace an ingredient in up to 27 patterns at once.

![The Pattern Encoding Terminal with a processing pattern](pattern_terminal.png)
![Encoding a whole pattern tree](pattern_tree.png)

**Machines**

- **Autocrafters** run crafting, stonecutting and smithing patterns, so netherite gear can be ordered like anything else. The **Advanced Autocrafter** is far faster, works on several steps at once and holds up to 45 patterns.
- **Pattern Providers** run any mod's machines, furnaces included: they find the right faces themselves, keep recipes apart in **blocking mode**, and put each item in its own slot for machines with a crafting grid. The **Advanced Pattern Provider** holds up to 45 patterns and puts each input in the face you picked.
- **Standalone Autocrafters** work like a crafter on a conveyor, fed by pipes or Importers, with their results going on to your main network.

**Jobs**

- **Request anything a pattern makes** from any terminal: items, and fluids or chemicals in millibuckets. The preview itemizes what the job uses, crafts and is missing, or shows it as a tree.
- **The planner handles big jobs:** recipe trees with over a thousand different items in a few milliseconds, machine byproducts counted for later steps, and spare Autocrafters working side by side.
- **Crafting Status Terminal:** every job, its progress and what it's waiting on, down to the furnace and its fuel. Cancel a job and everything goes back to storage.
- **Pattern Access Terminal:** every pattern on the network in one window. Search by what a pattern makes or uses, and click a machine to outline it in the world.
- **Job Requester:** keeps items in stock, with a safety stock for ingredients, and tells you exactly what it's short of.

![The itemized crafting preview](craft_preview.png)
![Crafting Status Terminal with jobs waiting on furnaces](crafting_status_terminal.png)

## Automation

- **Cable parts:** Importers, Exporters, Chest Links, Storage Buses, Level Emitters, Block Breakers, Block Placers, Slim Pattern Providers, Slim Interfaces and terminals mount as thin plates on a cable. Filters take items, tags and mods, to allow or to block.
- **Exporters** keep a set amount in a machine and order what's missing. **Block Breakers** mine with the tool you give them and, with an Autocrafting Card, replace it when it wears out; **Block Placers** put blocks back into the world.
- **Interfaces** let any mod's pipes put items, fluids and chemicals in and take them out. The **Advanced Interface** can also push into and pull from the machine beside it, and craft what runs out.
- **Level Emitters** give a redstone signal by how much of something the network holds, latched from low to full for farms, while a job crafts it, or **to craft it**: a job that needs what your farm makes turns the farm on until enough has come in.
- **Upgrade cards** (Speed, Stack, Redstone, Autocrafting, FE) sit in a panel beside each device's window, one card per slot.
- **Facades** cover cables with any block's look, and **Ferrite Beads** keep neighbouring networks apart while power still crosses.
- **Network Visualizer:** see a network's hidden cables, devices, parts and wireless links through walls.

![The Network Visualizer showing a network through the floor](network_visualizer.png)
![Cable parts and facades](cable_bus.png)

## Wireless

- **Wireless Terminals** of every kind, and a **Universal Terminal** with them all as tabs. They work within 64 blocks of a Wireless Antenna; Range Upgrades reach further, and a Dimensional Upgrade removes the limit. Bind a key to open one from anywhere in your inventory, or wear it in a Curios slot.
- **Expansion cards:** a **Magnet** that pulls drops into your inventory or straight into storage, **Restock** to keep your hotbar full, **Pick Block** from storage, **Charging** for your jetpack, armor and tools, and **Universal** for every crafting terminal in one.
- **Wireless Hubs and Clients** join outposts to your main network as if a cable ran between them. Advanced ones link across any distance and between dimensions, and keep both ends loaded so far-off farms keep working.

![Wireless Hub with three connected clients](wireless_hub.png)

## Power

- **Power Cell:** stores 100,000 FE and takes power from any mod's generators, as fast as they give it.
- **Solar Panel** (8 FE/t in daylight), **Coal Generator** (20 FE/t from any furnace fuel) and **Potato Battery** (2 FE/t forever, from a potato and two nuggets).
- **FE Disks** store power from 1M FE to 16G FE, and an **FE Card** in a Pattern Provider or Interface powers the machine it's attached to, with a priority for who's served first.
- **Running out loses nothing:** the network pauses and starts again on its own.

## Multiplayer

A **Network Lock** keeps a network to you and the players you trust: nobody else can open its windows, use its wireless terminals, cable into it or break it. Trust friends as **Users** (its terminals) or **Admins** (everything), in the lock's window or with `/ironvault trust <player> [admin]`. Operators can always get in, and servers can turn locks off.

## Ferrite

A new ore, about as common as copper, smelted into the Ferrite Ingots that Iron Vault's circuits and cables use. It shares the `c:` tags, so ferrite from other mods works in Iron Vault's recipes and the other way round. With **Mystical Agriculture**, you can grow it too.

## A 90s desktop look

Every Iron Vault window is styled after the classic Mac OS: close and zoom boxes, striped title bars and crisp black-and-white controls. Devices wear a platinum case with CRT screens, drive slots and copper cable ports. Prefer the vanilla look? Set `theme = "VANILLA"` in `config/ironvault-client.toml`.

![The Crafting Terminal in the classic look and the vanilla theme](theme_comparison.png)

## Compatibility

- **Minecraft 26.1.2 with NeoForge**, on both client and server. **Requires GuideME**, which shows the in-game guide.
- **JEI or REI (optional):** fill the Crafting Terminal, encode any recipe as a pattern, look up recipes from the Terminal, drag items and fluids into filters, and sync the Terminal's search.
- **Jade (optional):** see a device's power, lock, disks, job or part status by looking at it.
- **Mekanism (optional):** chemicals in disks, terminals, buses, Interfaces (tubes connect) and processing patterns.
- **Applied Energistics 2 (optional):** Disk Drives take AE2 storage cells and cells built on them, so you can bring an AE2 base across cell by cell.
- **Curios (optional):** a Terminal slot for any wireless terminal. **Mystical Agriculture (optional):** a Ferrite crop.
- **Every other mod:** its chests, tanks, machines and pipes work with Iron Vault's parts, its generators charge Power Cells, and Iron Vault cables connect to its power cables.

## Configuration

- `config/ironvault-common.toml`: turn power requirements off, set the generators' output, limit chunk loading by Advanced Wireless Hubs and Clients, and turn Network Locks off.
- `config/ironvault-client.toml`: the window theme, the Terminal's default size and sorting, and search sync with JEI or REI.
- Both are also in the in-game config screen.

## FAQ

**Can I use Iron Vault in my modpack?**
Yes. Iron Vault is MIT-licensed, so use it in any pack.

**Do I need Applied Energistics 2?**
No. Iron Vault stands alone: besides NeoForge it only needs GuideME.

**Is it stable?**
About 150 automated in-world tests cover storage, power, crafting and wireless on every build. As with any mod, back up your world before updating.
