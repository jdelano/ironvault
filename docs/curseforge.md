# Iron Vault

**Searchable storage from day one that grows into a full network with autocrafting, wireless terminals and a classic Mac look.**

Iron Vault is a storage and autocrafting mod for NeoForge. If you've played Applied Energistics 2, the pieces will feel familiar: disks, terminals, cable parts, patterns and autocrafters. The difference is how easy it is to start, and how far it goes once you have:

- **No channels.** Every cable and device you connect is one network. Connect as many devices as you like.
- **Useful on day one.** One Vault Chest is searchable storage, with no power and no redstone.
- **Simple power, or none.** A Solar Panel or a few Potato Batteries run a starter network. A network whose devices cost nothing needs no power at all, and power can be turned off in the config.
- **It teaches itself.** Hold Shift over any Iron Vault item for a short how-to, and follow the *Iron Vault* advancement tab for a guided path.

![Iron Vault devices in a world](overview.png)

## Start with one chest

Craft a **Vault Chest** from planks, a glass pane, a Copper Storage Chip and two Cables. It comes with a disk inside: right-click it for a searchable terminal, and swap in a bigger disk any time. Link several with Cable and they share one inventory.

When you want more, add a Power Cell, a Terminal, and a Chest Link on each chest you already own. The same cables carry the whole network, so nothing you built on day one goes to waste.

![The Vault Chest](vault_chest.png)

## Storage

- **Storage Disks** in eight tiers, from Copper (1,024 items) to Cosmic (almost 17 million), built from ever-pricier chips and circuits. A Disk Drive holds 10 and shows each one's fill on its front.
- **Fluid Disks** keep fluids beside your items. Fill and empty buckets right in the Terminal.
- **Chest Links** add the chests, barrels and other mods' inventories you already have to the network. **Storage Buses** do the same with filters, priorities and access modes, and work on tanks too.
- **Advanced Disk Drive:** holds 20 disks, and a filter and a priority decide what it stores. **Void excess** destroys a farm's overflow once the drive is full.
- **Disk Workbench:** give a single disk its own filter, which travels with it into any drive, or move a disk's contents onto another disk. It handles AE2 cells too.
- **Interfaces** let any mod's pipes put items and fluids into the network and take out what they keep ready. The **Advanced Interface** sets how much to keep, how much to leave in the network, and what pipes may put in, and with an **Autocrafting Card** it crafts what runs out. Slim versions of both mount on a cable.
- **The Terminal** searches by name, by mod (`@create`) or by tag (`#c:ingots`), and combines them (`#c:ingots iron`). Sort by count, name or mod, show only what you can craft, and resize it up to 15 columns wide. Hold Shift and drag across your inventory to store many stacks at once.
- **Crafting Terminal:** a 3×3 grid that refills from storage, so one shift-click crafts as many as you can afford.

![The Terminal showing only what the network can craft](terminal_craftable.png)

## Cable parts

Importers, Exporters, Chest Links, Storage Buses, Level Emitters, Block Breakers, Block Placers, Slim Pattern Providers and terminals mount as thin plates on a cable. Sneak-use one on a chest or machine and it takes no extra block space.

- **Filters** take items, tags and mods, to allow or to block.
- **Exporters** can keep a set amount in a machine, and order what's missing from your Autocrafters.
- **Block Breakers** mine the block in front of them into storage with the tool you give them: only what that tool is made for, with its enchantments, and it wears out as in your hand. Give one an **Autocrafting Card** and a pattern, and it replaces a worn-out tool from storage or the Autocrafters. **Block Placers** put blocks from storage back into the world.
- **Speed, Stack and Redstone cards** make Importers, Exporters, Breakers and Placers faster, move more, or run on redstone.
- **Facades** cover cables with any block's look.

![Cable parts and facades](cable_bus.png)

## Autocrafting

- **Encode patterns without the ingredients** in a Pattern Encoding Terminal. With JEI or REI, press "+" on any recipe, from any mod, to fill the grid. Crafting patterns can allow **substitutes**, so any planks do for oak.
- **Crafting patterns** go in an Autocrafter. **Processing patterns** go in a Pattern Provider next to a furnace or any mod's machine. It finds the right faces by itself, and fluids work too.
- **Request items from any Terminal.** A preview shows what will be crafted, what it uses and what's missing. Sub-ingredients are crafted first, and results reach storage as each one is made.
- **Big jobs are fine.** The planner handles recipe trees with over a thousand different items in a few milliseconds, counts on a machine's byproducts for later steps, and spare Autocrafters take over queued jobs or work on a running job's steps side by side.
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

- **Wireless Terminals** work within 64 blocks of a Wireless Antenna. Range Upgrades reach further, and a Dimensional Upgrade removes the limit. Bind a key to open one from anywhere in your inventory.
- **Expansion cards** for wireless terminals: a **Magnet** that pulls drops into your inventory or straight into storage, **Restock** to keep your hotbar full, **Pick Block** to pull blocks out of storage with a middle click, and **Universal** for all the crafting terminals in your pocket.
- **Wireless Hubs and Clients** join outposts to your main network as if a cable ran between them. Advanced ones link across any distance and between dimensions, and keep both ends loaded so far-off farms keep working while you're away. Chunk loading can be limited or turned off in the config.

![Wireless Hub with three connected clients](wireless_hub.png)

## Multiplayer

A **Network Lock** keeps a network to you and the players you trust: nobody else can open its windows, use its wireless terminals, cable into it or break it. Trust friends as **Users** (its terminals) or **Admins** (everything) in the lock's window or with `/ironvault trust <player> [admin]`. Operators can always get in, and servers can turn locks off in the config.

## Power

- **Power Cell:** stores 100,000 FE and takes power from any mod's FE generators.
- **Solar Panel** (8 FE/t in daylight), **Coal Generator** (20 FE/t from any furnace fuel) and **Potato Battery** (2 FE/t forever, from a potato and two nuggets).
- **Running out loses nothing:** the network pauses and restarts on its own once there's power again.
- **Creative Power Cell** for testing in creative mode.

## Ferrite

A new ore, about as common as copper, mined with a stone pickaxe and smelted into the Ferrite Ingots that Iron Vault's circuits and cables use. It uses the shared `c:` tags, so ferrite from other mods works in Iron Vault's recipes and Iron Vault's works in theirs. With **Mystical Agriculture** installed, you can grow it too.

## A 90s desktop look

Every Iron Vault window is styled after the classic Mac OS: close and zoom boxes, striped title bars and crisp black-and-white controls. Devices wear a platinum case with CRT screens, drive slots and copper cable ports. Prefer the vanilla look? Set `theme = "VANILLA"` in `config/ironvault-client.toml`.

![Crafting Terminal](crafting_terminal.png)

## Compatibility

- **Minecraft 26.1.2 with NeoForge.** Install it on both the client and the server.
- **JEI or REI (optional):** fill the Crafting Terminal from storage, encode any recipe as a pattern, look up recipes and uses from the Terminal, drag items and fluids into filters, and sync the Terminal's search with the viewer's.
- **Jade (optional):** see a device's power, lock, disks, job or part status by looking at it.
- **Mystical Agriculture (optional):** adds a Ferrite crop.
- **Applied Energistics 2 (optional):** Disk Drives take AE2 storage cells and other mods' cells built on them (infinite cells included). Their contents join the network and stay on the cell, so you can bring an AE2 base's storage across cell by cell, and a Disk Workbench moves them onto Iron Vault disks when you're ready.
- **Other mods:** any mod's chests, tanks and machines work with Chest Links, Storage Buses, Importers, Exporters and Pattern Providers, any mod's pipes work with Interfaces, and any mod's FE generators charge Power Cells.
- **EMI:** no official build for this Minecraft version yet. EMI loads JEI plugins, so Iron Vault's JEI support should work there.
- **Translations:** all text is in the language file, ready to translate.

## Configuration

- `config/ironvault-common.toml`: turn power requirements off, set the generators' output, set how many chunks an Advanced Wireless Hub or Client keeps loaded, and turn Network Locks off.
- `config/ironvault-client.toml`: the window theme, the Terminal's default size, and search sync with JEI or REI.
- Both are also in the in-game config screen.

## FAQ

**Can I use Iron Vault in my modpack?**
Yes. Iron Vault is MIT-licensed, so use it in any pack.

**Is it stable?**
It has automated in-world tests covering storage, power, crafting and wireless. As with any mod, back up your world before updating.

**Do I need Applied Energistics 2?**
No. Iron Vault stands alone and doesn't need any other mod besides NeoForge.
