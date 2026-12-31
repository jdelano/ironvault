# Iron Vault

**Searchable storage from day one that grows into a full network with autocrafting, wireless terminals, power for your machines and a classic Mac look.**

Iron Vault is a storage and autocrafting mod for NeoForge. If you've played Applied Energistics 2, the pieces will feel familiar: disks, terminals, cable parts, patterns and autocrafters. The difference is how easy it is to start, and how far it goes once you have:

- **No channels.** Every cable and device you connect is one network. Connect as many devices as you like.
- **Useful on day one.** One Vault Chest is searchable storage, with no power and no redstone.
- **Simple power, or none.** A Solar Panel or a few Potato Batteries run a starter network. A network whose devices cost nothing needs no power at all, and power can be turned off in the config.
- **One connection per machine.** A Pattern Provider or Interface feeds a machine its items, and with an FE Card it powers the machine too, from FE stored on the network.
- **It teaches itself.** Hold Shift over any Iron Vault item for a short how-to, and follow the *Iron Vault* advancement tab for a guided path.

![Iron Vault devices in a world](overview.png)

## Start with one chest

Craft a **Vault Chest** from planks, a glass pane, a Copper Storage Chip and two Cables. It comes with a disk inside: right-click it for a searchable terminal, and swap in a bigger disk any time. Link several with Cable and they share one inventory.

When you want more, add a Power Cell, a Terminal, and a Chest Link on each chest you already own. The same cables carry the whole network, so nothing you built on day one goes to waste.

![The Vault Chest](vault_chest.png)

## Storage

- **Storage Disks** in eight tiers, from Copper (1,024 items) to Cosmic (almost 17 million), built from ever-pricier chips and circuits. A Disk Drive holds 10 and shows each one's fill on its front.
- **Fluid Disks** keep fluids beside your items. Fill and empty buckets right in the Terminal. **FE Disks** store power in the same drives (see Power).
- **Chest Links** add the chests, barrels and other mods' inventories you already have to the network. **Storage Buses** do the same with filters, priorities and access modes, and work on tanks too.
- **Advanced Disk Drive:** holds 20 disks, and a filter and a priority decide what it stores. **Void excess** destroys a farm's overflow once the drive is full.
- **Disk Workbench:** give a single disk its own filter, which travels with it into any drive, or move a disk's contents onto another disk. It handles AE2 cells too.
- **The Terminal** searches by name, by mod (`@create`), by tag (`#c:ingots`) or by what the tooltip says, enchantments included (`~sharpness`), and combines them (`#c:ingots iron`, `~mending pickaxe`). Sort by count, name or mod (every terminal remembers your choice), show only what you can craft, and resize it up to 15 columns wide. Hold Shift and drag across your inventory to store many stacks at once.
- **Crafting Terminal:** a 3×3 grid that refills from storage, so one shift-click crafts as many as you can afford. With JEI or REI, "+" fills the grid from storage, and Ctrl-click orders whatever's missing from your Autocrafters.

![The Terminal showing only what the network can craft](terminal_craftable.png)

## Interfaces

- **Interfaces** let any mod's pipes, hoppers and conveyors put items and fluids into the network, and keep items ready for them to take out.
- **The Advanced Interface** gives each entry a mode: keep it ready for pipes, **push** it into the machine beside it, or **pull** it out of the machine into the network, with amounts to keep and to leave. One Advanced Interface can feed a machine, empty it and serve its pipes all at once. It filters what comes in, and with an **Autocrafting Card** it crafts what runs out.
- Slim versions of both mount on a cable.

## Cable parts

Importers, Exporters, Chest Links, Storage Buses, Level Emitters, Block Breakers, Block Placers, Slim (and Slim Advanced) Pattern Providers, Slim Interfaces and terminals mount as thin plates on a cable, or sneak-used straight onto a Disk Drive or Vault Chest.

- **Filters** take items, tags and mods, to allow or to block.
- **Exporters** can keep a set amount in a machine, and order what's missing from your Autocrafters.
- **Block Breakers** mine the block in front of them into storage with the tool you give them: only what that tool is made for, with its enchantments, and it wears out as in your hand. Give one an **Autocrafting Card** and a pattern, and it replaces a worn-out tool from storage or the Autocrafters. **Block Placers** put blocks from storage back into the world.
- **Upgrade cards:** Speed, Stack and Redstone cards make Importers, Exporters, Breakers and Placers faster, move more, or run on redstone. Every device keeps its cards the same way, in a panel beside its window, one card per slot.
- **Facades** cover cables with any block's look. Ladders and torches hold on them, and a terminal behind one still opens through it.

![Cable parts and facades](cable_bus.png)

## Autocrafting

- **Encode patterns without the ingredients** in a Pattern Encoding Terminal. With JEI or REI, press "+" on any recipe, from any mod, to fill the grid; ingredients the network can already craft are marked. Crafting patterns can allow **substitutes**: any planks do for oak, a worn or charged item stands in for a new one, and the planner crafts an accepted alternative when nothing makes the encoded item.
- **Crafting, stonecutting and smithing patterns** go in an Autocrafter, so netherite gear can be ordered like anything else, and a pattern that copies a smithing template only needs one template to start. **Processing patterns** go in a Pattern Provider next to a furnace or any mod's machine. It finds the right faces by itself and fluids work too; **blocking mode** keeps recipes from mixing in one machine, and machines with a crafting grid get each item in its own slot. The **Advanced Pattern Provider** holds up to 45 patterns (a row more per Stack Upgrade) and puts each input in the face of the machine you picked for it.
- **Encode a whole pattern tree** in one go: the item and every part it needs that has no pattern yet. A list shows first, with raw materials (ingots, ores, logs...) and furnace recipes left out unless you tick them, and a choice of recipe where there's more than one.
- **Network Visualizer:** see a network's hidden cables, devices, parts and wireless links through walls.
- **Pattern tools:** double or halve a processing pattern's amounts as you encode it, and change many patterns at once with the Pattern Editor: multiply or divide amounts, or replace an ingredient in all of them.
- **Request fluids and chemicals** a pattern makes straight from a terminal, in millibuckets.
- **Level Emitter modes:** latched from low to full for farms, on while a job crafts an item, and on to craft it: a job that needs something your farm makes turns the farm on until enough has come in.
- **Built for big bases:** tested on a network at the size cap, with 500 drives of Cosmic disks, 10,000 kinds of items, 400 Autocrafters crafting non-stop, 150 Interfaces and 720 cable parts. Iron Vault's share of a tick there is about 5 ms.
- **Pattern Access search and highlight:** find patterns by what they make or use; click a machine to outline it in the world.
- **Encode and upload:** new patterns go straight into an Autocrafter or the Pattern Provider by the recipe's machine; pattern trees too.
- **Cheaper advanced recipes:** the Autocrafter Upgrade Kit and the Advanced Wireless Hub and Client no longer need a Nether Star, End Crystals or netherite.
- **Mekanism chemicals:** with Mekanism, Chemical Disks (HDPE recipe), chemicals in terminals, buses, Interfaces (tubes connect) and processing patterns.
- **In-game guide:** a Book and a Cable make the Iron Vault Guide. Iron Vault now requires GuideME.
- **IO Port:** the Disk Workbench empties disks into the network or fills them from it, fed by pipes.
- **Ferrite Beads:** keep a cable from joining the network next to it, while power still crosses, so separate networks can sit side by side.
- **Autocrafters on their own:** switch an Autocrafter to Standalone and it works like a crafter on a conveyor. Importers on its cable feed it, an Interface facing it takes its results to your main network and powers it with an FE Card, and each pattern can send its result back in for the next step. Pipes fill its input, it crafts the first pattern it can into its output, and items a recipe gives back (infusion crystals) stay inside to be used again. It runs on FE, so the more power you give it, the faster it crafts.
- **Request items from any Terminal.** An itemized preview lists everything the job uses, crafts and is missing. Sub-ingredients are crafted first, and results reach storage as each one is made.
- **Big jobs are fine.** The planner handles recipe trees with over a thousand different items in a few milliseconds, counts on a machine's byproducts for later steps, needs an ingredient a recipe gives back (an infusion crystal) only once per job, and spare Autocrafters take over queued jobs or work on a running job's steps side by side.
- **Crafting Status Terminal:** every job on the network, its progress, and what it's waiting on, down to the furnace it's using and how much fuel it has left. Cancel any job and everything goes back to storage.
- **Pattern Access Terminal:** every pattern on the network in one window, shown as what it makes.
- **Job Requester:** keeps items in stock, with a safety stock for ingredients, and tells you exactly what it's short of.
- **Advanced Autocrafter:** four times as fast, works on several steps of a job at once, and holds up to 45 patterns.

![Pattern Encoding Terminal with a smelting pattern](pattern_terminal.png)
![Requesting a craft](craft_request.png)

![Crafting Status Terminal with jobs waiting on furnaces](crafting_status_terminal.png)
![Job Requester listing what a job is short of](job_requester.png)

![Pattern Access Terminal](pattern_access_terminal.png)
![Advanced Autocrafter running a job](advanced_autocrafter.png)

## Wireless

- **Wireless Terminals** of every kind: plain, Crafting, Pattern Encoding, Pattern Access, Crafting Status, and a **Universal Terminal** with them all as tabs. They work within 64 blocks of a Wireless Antenna; Range Upgrades reach further, and a Dimensional Upgrade removes the limit. Bind a key to open one from anywhere in your inventory, or wear it in a Curios slot.
- **Expansion cards** for wireless terminals: a **Magnet** that pulls drops into your inventory or straight into storage, **Restock** to keep your hotbar full, **Pick Block** to pull blocks out of storage with a middle click, **Charging** to top up your jetpack, armor and tools from the network's FE Disks, and **Universal** for all the crafting terminals in your pocket.
- **Wireless Hubs and Clients** join outposts to your main network as if a cable ran between them. Advanced ones link across any distance and between dimensions, and keep both ends loaded so far-off farms keep working while you're away. Chunk loading can be limited or turned off in the config.

![Wireless Hub with three connected clients](wireless_hub.png)

## Multiplayer

A **Network Lock** keeps a network to you and the players you trust: nobody else can open its windows, use its wireless terminals, cable into it or break it. Trust friends as **Users** (its terminals) or **Admins** (everything) in the lock's window or with `/ironvault trust <player> [admin]`. Operators can always get in, and servers can turn locks off in the config.

## Power

- **Power Cell:** stores 100,000 FE and takes power from any mod's FE generators, as fast as they give it.
- **Solar Panel** (8 FE/t in daylight), **Coal Generator** (20 FE/t from any furnace fuel) and **Potato Battery** (2 FE/t forever, from a potato and two nuggets).
- **FE Disks** store power for your machines in a Disk Drive, from 1M FE (Copper) to 16G (Cosmic). The Power Cells fill first and only what they can't hold charges the disks; if the cells run dry, the network's upkeep comes off the disks before any machine gets power.
- **FE Card:** in a Pattern Provider or Interface, it powers the machines it's attached to from the FE Disks, as fast as they take it. A priority decides who gets power first when FE runs short.
- **Running out loses nothing:** the network pauses and restarts on its own once there's power again.
- **Creative Power Cell** for testing in creative mode. It keeps the network's FE Disks full too.

## Ferrite

A new ore, about as common as copper, mined with a stone pickaxe and smelted into the Ferrite Ingots that Iron Vault's circuits and cables use. It uses the shared `c:` tags, so ferrite from other mods works in Iron Vault's recipes and Iron Vault's works in theirs. With **Mystical Agriculture** installed, you can grow it too.

## A 90s desktop look

Every Iron Vault window is styled after the classic Mac OS: close and zoom boxes, striped title bars and crisp black-and-white controls. Devices wear a platinum case with CRT screens, drive slots and copper cable ports. Prefer the vanilla look? Set `theme = "VANILLA"` in `config/ironvault-client.toml`.

![Crafting Terminal](crafting_terminal.png)

## Compatibility

- **Minecraft 26.1.2 with NeoForge.** Install it on both the client and the server.
- **JEI or REI (optional):** fill the Crafting Terminal from storage (Ctrl-click crafts what's missing), encode any recipe as a pattern, look up recipes and uses from the Terminal, drag items and fluids into filters, and sync the Terminal's search with the viewer's.
- **Jade (optional):** see a device's power, lock, disks, job or part status by looking at it.
- **Curios (optional):** a Terminal slot that takes any wireless terminal, which works there as it does in your inventory.
- **Mystical Agriculture (optional):** adds a Ferrite crop.
- **Applied Energistics 2 (optional):** Disk Drives take AE2 storage cells and other mods' cells built on them (infinite cells included). Their contents join the network and stay on the cell, so you can bring an AE2 base's storage across cell by cell, and a Disk Workbench moves them onto Iron Vault disks when you're ready.
- **Other mods:** any mod's chests, tanks and machines work with Chest Links, Storage Buses, Importers, Exporters, Pattern Providers and Interfaces, and any mod's pipes work with Interfaces. Any mod's FE generators charge Power Cells, Iron Vault cables connect to other mods' power cables (Mekanism's Universal Cable, for one), and an FE Card powers any mod's FE machines.
- **EMI:** no official build for this Minecraft version yet. EMI loads JEI plugins, so Iron Vault's JEI support should work there.
- **Translations:** all text is in the language file, ready to translate.

## Configuration

- `config/ironvault-common.toml`: turn power requirements off, set the generators' output, set how many chunks an Advanced Wireless Hub or Client keeps loaded, and turn Network Locks off.
- `config/ironvault-client.toml`: the window theme, the Terminal's default size, how terminals sort, and search sync with JEI or REI.
- Both are also in the in-game config screen.

## FAQ

**Can I use Iron Vault in my modpack?**
Yes. Iron Vault is MIT-licensed, so use it in any pack.

**Is it stable?**
It has automated in-world tests covering storage, power, crafting and wireless. As with any mod, back up your world before updating.

**Do I need Applied Energistics 2?**
No. Iron Vault stands alone and doesn't need any other mod besides NeoForge.
