# Iron Vault

**Channel-free item and fluid storage and autocrafting for Minecraft 26.1.2 (NeoForge).**

Iron Vault is a full storage, management and retrieval system in the spirit of Applied Energistics 2, minus the parts that make AE2 hard to get into:

- **Useful on day one.** A **Vault Chest** (planks, two Cables and a Copper Storage Chip) is searchable storage in one block, with no power and no redstone. Link several with **Cable** (copper and a Ferrite Ingot) and they share one inventory. Grow into a full network later.
- **No channels.** Every connected cable and device is one network. Connect as many devices as you like.
- **Simple power.** A copper Solar Panel, a Coal Generator or a Potato Battery feeding a Power Cell runs a starter network, and other mods' FE generators work too. Networks whose devices cost nothing to run need no power at all. Power can be turned off in the config.
- **One connection per machine.** FE Disks in a Disk Drive store power for your machines, and a Pattern Provider or Interface with an **FE Card** powers the machine it's attached to as well as feeding it items, like a USB-C cable.
- **AE2-style parts.** Importers, Exporters, Chest Links, Storage Buses, Level Emitters, Ferrite Beads, Block Breakers, Block Placers and Vacuums are thin plates on a cable bus, mounted on the side of a cable. Filters take items, tags (`#minecraft:logs`) and mods (`@create`), to allow or to block. Exporters can keep a set amount in a machine and order what's missing from the Autocrafters, and a Redstone Card puts Importers and Exporters under redstone control. Facades cover cables with any block's look.
- **Plays well with pipes.** An **Interface** lets any mod's pipes, conduits and hoppers (or any other block next to it) put items and fluids into the network and take out what it keeps ready. The **Advanced Interface** adds rows, per-item amounts to keep and to leave in the network, a filter on what may come in, and with an **Autocrafting Card** it crafts what runs out. Slim versions of both mount on a cable.
- **Your network, your rules.** A **Network Lock** keeps a network to you and the players you trust: nobody else can open its windows, use its wireless terminals, cable into it or break it. Trust a player as a **User** (its terminals: put items in, take them out, craft) or an **Admin** (everything).
- **Fluids too.** Fluid Disks store fluids alongside your items. Fill and empty buckets right in the Terminal, and Importers, Exporters and Storage Buses work on tanks. Processing patterns can take and make fluids.
- **Wireless terminals with extras.** Plug expansion cards into a Wireless Terminal: a **Magnet** that pulls drops into your inventory or straight into storage, **Restock** to keep your hotbar full, **Pick Block** to pull blocks out of storage with a middle click, and **Universal** for all the crafting terminals' tabs in your pocket.
- **Wireless links.** A **Wireless Hub** on your main network and **Wireless Clients** on outposts join them into one network, exactly as if a cable ran between them. Basic versions stay in their own dimension; Advanced versions link across any distance and between dimensions, and keep both ends' chunks loaded.
- **End game.** Stellar Disks hold over a million items each (Galactic, Cosmic, Quantum and Singularity Disks 4, 16, 64 and 256 times that), and the Advanced Autocrafter works on several steps of a job at once and takes Stack and Speed Upgrades for up to 45 patterns and five times the speed.
- **Ferrite.** A new ore, about as common as copper, smelted into the Ferrite Ingots that Vault Circuits need. It uses the shared `c:` tags, so ferrite from another mod works in Iron Vault recipes and Iron Vault's works in theirs. With **Mystical Agriculture** installed, you can grow it too.
- **Autocrafting.** Encode patterns in a Pattern Encoding Terminal (no ingredients needed): crafting, stonecutting and smithing patterns for an Autocrafter, processing patterns for a Pattern Provider next to a furnace or any mod's machine. Encode a whole **pattern tree** at once (an item and every part it needs that has no pattern yet), then request items from any Terminal. An Autocrafter can be switched to work on its own, fed by pipes. Sub-ingredients are crafted or processed automatically, and you see a preview of what a craft will use first. Keep items in stock with a Job Requester, watch and cancel jobs in a Crafting Status Terminal, manage every pattern from a Pattern Access Terminal, or combine the crafting terminals into one tabbed Universal Terminal.
- **A 90s desktop look.** Devices wear a platinum case with CRT screens, drive slots and copper cable ports, to match the System 7 windows.
- **It teaches itself.** Hold Shift over any Iron Vault item for a short how-to (over an encoded pattern, a picture of what goes in and what comes out; and while Shift is down, every encoded pattern in sight draws as what it makes), and follow the *Iron Vault* advancement tab for a guided path. Every recipe shows up in your recipe book once you pick up copper or iron.
- **GuideME (required).** Iron Vault's in-game guide runs on GuideME, the guidebook mod AE2 uses.
- **JEI or REI (optional).** Use the "+" button to fill the Crafting Terminal from storage or to encode any recipe (crafting, smelting, or another mod's machine) in the Pattern Encoding Terminal, look up recipes for items in a Terminal, drag items and fluids into filters and pattern slots, and sync the search boxes.
- **Jade (optional).** Look at a device to see whether its network has power or is locked, a Disk Drive's disks and settings, an Autocrafter's job, or what a part is doing.
- **Applied Energistics 2 cells (optional).** With AE2 installed, a Disk Drive takes AE2 storage cells, and other mods' cells built on them (infinite cells for cobblestone or water, for one), next to its own disks. What's on a cell joins the network and stays on the cell when you take it out, so moving a base over is a matter of moving its cells.
- **Mekanism chemicals (optional).** With Mekanism installed, Chemical Disks store gases, infusion types, pigments and slurries; terminals show them, Storage Buses, Importers, Exporters and Interfaces move them (Interfaces connect to Mekanism's tubes), and processing patterns use them. See [Mekanism chemicals](#mekanism-chemicals).
- **Curios (optional).** With Curios installed, players get a **Terminal** slot that takes any wireless terminal. A terminal there works as it does in the inventory: the Open Wireless Terminal key opens it and its expansion cards keep working.
- **Ready for translation.** Every word on screen comes from the language file; see [Translating](docs/TRANSLATING.md).

![Iron Vault devices in a world](docs/images/overview.png)

## Getting started

**In-game guide:** Iron Vault needs [GuideME](https://www.curseforge.com/minecraft/mc-mods/guideme) (AE2 uses it too). A Book and a Cable make the **Iron Vault Guide**, a book covering everything below with pictures and live recipes. Hold the guide key over an Iron Vault item's tooltip to open its page.

**Day one:** craft a **Vault Chest**: planks with a glass pane on top, a **Copper Storage Chip** (copper and glass) in the middle and a **Cable** on each side of it. It comes with a Copper Storage Disk installed. Right-click it for a searchable terminal. Swap in a bigger disk any time. Link several Vault Chests with **Cable** (a Ferrite Ingot between two copper ingots, no redstone) and each one's screen shows them all. That needs no power, so it works before you've found any redstone, and the same cables join a full network later.

**A real network:**
1. **Power:** a **Solar Panel** or **Coal Generator** (copper, no redstone) next to a **Power Cell**, or next to any cable on a network that has one.
2. **Vault Circuits** (iron, a Ferrite Ingot, redstone): every network device uses one. **Ferrite Ore** turns up about as often as copper, from the surface down into the deepslate; mine it with a stone pickaxe or better and smelt the raw ferrite.
3. **Cable** (copper and ferrite) connected to the Power Cell.
4. **Chest Link:** sneak-use it on a chest you already own. That chest is now network storage.
5. **Terminal:** connect it and open it to see everything in one searchable, sortable view.

Add a **Disk Drive** and **Storage Disks** for dense storage, then **Autocrafters** when you're ready.

## Power

| Device | Upkeep (FE/tick) |
|---|---|
| Cable, Power Cell, Vault Chest | 0 |
| Terminal, Crafting Status Terminal, Chest Link | 1 |
| Crafting Terminal, Pattern Encoding Terminal, Pattern Access Terminal, Storage Bus, Wireless Antenna | 2 |
| Universal Terminal | 4 |
| Pattern Provider, Slim Pattern Provider (Advanced ones too), Level Emitter | 1 |
| Disk Drive / Advanced Disk Drive | 1 / 2, + 1 per disk or cell |
| Importer, Exporter | 2 + 1 per upgrade |
| Autocrafter | 2 (4 while crafting, plus 4 per Speed Upgrade); working on its own, 40 FE a craft instead |
| Advanced Autocrafter | 8 (32 while crafting, plus 8 per Speed Upgrade) |
| Wireless Hub | 4 + 1 per upgrade |
| Advanced Wireless Hub | 16 + 1 per Link Upgrade |
| Wireless Client / Advanced Wireless Client | 2 / 8 |
| Job Requester | 2 |
| Interface / Advanced Interface (block or slim) | 2 / 4 |
| Block Breaker, Block Placer | 2 + 1 per Speed Upgrade |
| Vacuum | 2 + 1 per Speed Upgrade + 1 per 2 blocks of range |
| Network Lock | 0 |

- **Power Cell:** stores 100,000 FE, accepts FE from any side (Iron Vault generators or any mod's) as fast as it comes, with no rate limit, and shows its charge as a battery gauge on its sides. Right-click it to see stored energy and the network's upkeep.
- **Solar Panel:** 8 FE/tick in daylight with open sky (half in rain).
- **Coal Generator:** 20 FE/tick from any furnace fuel. Hoppers can feed it.
- **Potato Battery:** a potato with a copper and an iron nugget stuck in it. 2 FE/tick, day and night, forever, from three cheap items. Like the Solar Panel it sits low: put it on a Power Cell, beside one, or on a cable. A few of them keep a small network running without any upkeep of their own.
- **Generators on a cable:** a generator (Iron Vault's or any mod's) beside a cable pushes its power into the cable, which charges the network's Power Cells. The cable reaches out to Iron Vault generators (to a Solar Panel when the panel sits on top of it; a panel beside a cable still feeds it) and to other mods' blocks that offer FE on that side, so another mod's power cable (Mekanism's Universal Cable, for one) meets it arm to arm. A side with a part on it doesn't take power.
- **Free networks:** a network whose devices cost nothing (for example a lone Vault Chest) runs without a Power Cell.
- **Creative Power Cell:** creative mode only (no recipe), for testing. Any network it touches runs for free, however much it uses, and it never runs down. Generators can't charge it, and the right-click status says "unlimited". Power Cells on the same network keep their charge.
- **FE Disks and the FE Card:** see [Powering machines](#powering-machines).
- **Out of power:** the network goes offline. Terminals show "No power" and Importers/Exporters stop, but nothing is lost. It restarts once the cells hold a second's worth of upkeep.
- **Config:** `config/ironvault-common.toml` has `requirePower` (default `true`), the generators' output (Coal Generator, Solar Panel, Potato Battery), `advancedWirelessChunks` (default `9`; `0` turns off chunk loading) and `accessControl` (default `true`; `false` makes every Network Lock do nothing), and for Accelerator Cards `acceleratorEnabled` (default `true`), `acceleratorMaxCards` (default `3`, 8×) and `acceleratorFePerTick` (default `32`). Every option is also in the in-game config screen (Mods → Iron Vault → Config).
- **Client config:** `config/ironvault-client.toml` has `theme` (`SYSTEM7`, the classic Mac OS look, or `VANILLA`), the Terminal size (`terminalWidth`, `terminalHeight`), how terminals sort and filter (`terminalSort`, `terminalSortDescending`, `terminalShow`; the terminal's sort, direction and show buttons change and save them, so every terminal, block or wireless, keeps them after a restart) and `jeiSearchSync` (search sync with JEI or REI).

### Powering machines

A Pattern Provider or Interface already moves a machine's items; with an **FE Card** it powers the machine too, from FE stored on the network's **FE Disks**, so one device per machine does both.

- **FE Disks** go in a Disk Drive like any other disk (Disk Drive and Advanced Disk Drive; not a Vault Chest or an Autocrafter). Copper 1M FE · Iron 4M · Gold 16M · Diamond 64M · Netherite 256M · Stellar 1G · Galactic 4G · Cosmic 16G · Quantum 65G · Singularity 262G. Each tier holds four times as much as the one below, and its chip costs about three of the chips below it, so a bigger disk stores FE more cheaply, and in fewer drive slots (each disk costs 1 FE/t, like any disk). A big disk is a big buffer: it carries machines through the night on solar power, or through a machine's bursts of heavy use. The charge stays with the disk wherever it goes; an empty one comes apart into its housing and chip like other disks.
- **Charging:** FE coming into the network (from a generator, a cable, any mod's power) goes to the Power Cells first. Only what they can't take (because they're full) charges the FE Disks, and only while the network is running. FE pushed into a full Power Cell is passed on to the disks the same way. A Creative Power Cell keeps the network's FE Disks full.
- **The network comes first:** upkeep is paid from the Power Cells. If they run dry, it is paid from the FE Disks before any machine gets power, so the network stays up as long as there is any FE left.
- **FE Card:** in a Pattern Provider or an Interface (block or slim, in the upgrade panel at the right of its window), it pushes FE from the FE Disks into the machines the device is attached to, every tick, as fast as they take it: all six sides for the block, the side it faces for the slim one. Blocks of the network itself never get any. Without the card the device sends no power, so a device next to a battery you don't want filled just goes without one. Sneak-use the card on a device to put it in.
- **Power priority:** with a card in, a priority shows under it in the upgrade panel (-99 to 99; Shift-click + or - for steps of 10; the Advanced Interface also lists it with its other cards). When the FE Disks hold less than every machine wants, devices with a higher priority are served in full first; once the disks are empty, machines go without until more FE comes in.
- The Disk Drive's window shows each FE Disk's charge as a bar (its light: green with a quarter or more, amber when low, red when empty) and the drive's FE total beside the item total.

## Cable bus, parts and facades

The Cable is a *cable bus*: a cable core plus up to one part and one facade on each side.

- **Placing a part:** use it on the side of a cable, or **sneak-use it on the face of a block** to mount it as a thin plate in the space in front, with no cable. As in AE2, a part with no cable in its space joins the network only through the block it's mounted on: on a Disk Drive or Vault Chest it joins that network, but on a chest or machine it joins nothing until you use a Cable on its space to put a cable in with it. Then it joins every cable and device around it. A terminal that isn't joined to anything says so.
- **Removing:** break the bus and only the piece you're looking at (part, facade or cable core) comes off.
- **Part screens:** right-click a part with an empty hand.
- **Pick block** (middle click) gives the piece you're looking at. Other mods that show what's next to their machine (Mekanism's side configuration, for one) see the part facing them, not "Cable".

| Part | What it does |
|---|---|
| **Chest Link** | Adds the inventory it faces (any block with an item handler) to the network. |
| **Storage Bus** | A Chest Link with settings: a [filter](#filters) (allow or block listed items), a priority (higher fills first), an access mode (In & Out, In Only, Out Only), and a **Limit**: the network puts at most that many of each item in what it faces (that many buckets of each fluid or chemical) and sends the rest to other storage, so a chest beside a machine holds a stack of each ingredient rather than everything. On a tank it stores fluids as well; a bucket in the filter lists its fluid. |
| **Importer** | Pulls items from the inventory it faces into the network, 16 every half second. With an empty filter it imports everything; a [filter](#filters) set to *Allow* imports only what it lists, set to *Block* everything else. Facing a tank or cauldron, it pulls fluids too (2 buckets per transfer). |
| **Exporter** | Pushes what its [filter](#filters) allows from the network into the inventory it faces, which is good for feeding furnaces and machines: in *Allow* mode the listed items (the first slots first), in *Block* mode everything else. A bucket in the filter exports that fluid into a tank. **Keep** stops it once the target holds that many of each item (buckets for fluids), so a furnace gets topped up instead of filled. **Craft if missing** (Allow mode) asks the Autocrafters for an item in its slots when storage has none, one job at a time: enough to reach the Keep amount, or one transfer's worth. |
| **Level Emitter** | Gives off a redstone signal from the cable side it's on, by one item, fluid or chemical: set it (click with it, or drag it from JEI; a bucket or tank picks its fluid or chemical). The button picks the mode (Shift-click goes back): **On at least** or **On below** an amount (buckets for fluids and chemicals); **Latched: low to full**, which comes on once the network holds less than the first amount and stays on until it holds the second, so a farm fills storage up and then stops rather than flickering around one number; **On while crafting it**, while a running job still has some to make or waits for it from a machine; and **On to craft it**, which makes the item craftable through the emitter: a job that needs it (from a terminal, a Job Requester, an Exporter or Interface) turns the signal on until enough has come into the network, from the farm or machine the signal runs, by any way in (an Importer, a pipe into an Interface). Crafting Status shows the emitter as the machine the job waits on. It powers the block it faces too, like a lever, and its head glows red while it's on. Checks twice a second. |
| **Storage Monitor** | A screen mounted on a cable that shows one item or fluid and how much of it the network holds, kept up to date (∞ for an Infinite Disk's). Use it with an item to show that item (a bucket: its fluid), empty-handed to clear it, and sneak-use it empty-handed to lock it so it can't be changed by accident. On a floor or ceiling, the screen turns to face whoever set it. |
| **Conversion Monitor** | A Storage Monitor (copper bezel) that's also a quick way in and out of storage for its item: use it with the item to put the stack in (use it again at once: every one you carry goes in), and empty-handed to take a stack out. Sneak-use it empty-handed to lock it. |
| **Block Breaker** | Breaks the block in front of it with the tool in its slot and puts the drops into the network, every 16 ticks (faster with Speed Upgrades). It needs a tool, and only breaks what that tool is made for (a pickaxe mines stone, not dirt; a shovel dirt, not stone). The tool's enchantments apply (Fortune, Silk Touch, Unbreaking) and it wears out as it would in your hand. With an **Autocrafting Card**, a pattern slot appears: put in a pattern for its tool, and when the tool breaks it takes an unused one from storage, or has the Autocrafters craft one. It leaves containers and Iron Vault devices alone and stops when the network has no room for the drops. |
| **Block Placer** | Places a block from the network in the space in front of it, as a player would. List up to 9 blocks (click with one, shift-click one in your inventory, or drag it from JEI or REI); it places the first listed block the network holds, and waits while the space is taken. |
| **Vacuum** | Pulls dropped items lying near the block in front of it into the network: a mob farm's drops, a Block Breaker's, anything on the ground. It reaches 0 to 8 blocks from that block in every direction (set with − and + in its window; 3 to start, a 7×7×7 area). List up to 9 items and take **only those**, or **all but those** (with an empty list, everything); items match by kind, whatever their damage, enchantments or name. Items wait out their pickup delay as for a player (2 seconds after a player throws one), and it leaves items meant for one player and items other mods mark as not to be moved (`PreventRemoteMovement`, which the Magnet Card now honours too). What storage can't take stays on the ground. Speed Upgrades make it look more often; a Redstone Card switches it. |
| **Terminals** (every kind) | Use one on the side of a cable and it mounts as a thin screen panel facing out, instead of a full block. Same screen, same power use. Anywhere else it places as a full block. |
| **Ferrite Bead** | Keeps a cable from joining the cable or device on one side, so two networks can run side by side, or a cable can pass a device without taking it in. Click it onto the cable arm that runs into the block (or sneak-use it on that block's face beside the cable, or use it on a free side of a cable before something goes there). Like AE2's Quartz Fiber, it still passes power: each network's upkeep can come from the other's Power Cells, FE Disks and standalone Autocrafters (after its own). It costs no upkeep. |
| **Pattern Editor** | Use it in the air to change up to 27 encoded patterns at once: multiply or divide processing patterns' amounts, or replace an ingredient in all of them. See [Pattern tools](#pattern-tools). |
| **Network Visualizer** | Right-click a cable or device, then hold it: that network shows over the world, through walls. Cables are cyan lines along the sides they join; devices are boxes coloured by what they do (blue storage, orange crafting, white terminals, purple Interfaces, yellow power, green wireless); cable parts are small boxes on their side (teal Importers, Exporters, Breakers and Placers, blue Storage Buses, red Ferrite Beads); a basic Wireless Hub's reach is a ring; wireless links are arrows from hub to client, green when connected, yellow when waiting for a place, red when out of range (with how far), grey when not loaded. Over the hotbar it counts the network's devices, cables, parts and links. Shows blocks within 64 of you, and only networks you may use; sneak-use in the air to stop. |
| **Facade** | Use it on a cable to cover that side with any full block's look (four Cables around any full block make 4 facades). A part on that side shows through the middle, framed by the facade, and keeps working: right-click it through the frame to use it. A facade's face is solid, so ladders and torches hold on it. Facades only go on cables. |

Importers and Exporters take **Speed**, **Stack** and **Redstone** cards in a side panel, Block Breakers and Placers take **Speed** and **Redstone** cards, and Block Breakers an **Autocrafting Card** too. An empty card slot shows faintly what it takes. Breakers and Placers act as the player who placed the cable, so protection and claim mods treat them like that player. With a Redstone Card a button appears under the cards: *always on*, *with a signal*, *without a signal*, or *once per pulse* (one transfer per rising edge). A signal into the block the part is in counts, from any side.

### Filters

Storage Buses, Importers, Exporters and Disk Drives have 9 filter slots (click with an item to list it; a bucket lists its fluid) and a **Tags** field under them. In the field, list any of these, separated by spaces or commas:

- `#namespace:path`: an item or fluid tag, such as `#minecraft:logs`, `#c:ingots` or `#c:water`.
- `@modid`: everything from a mod, such as `@minecraft` or `@create`.

The slots and the field add up to one list. **Allow** passes only what's on it; **Block** passes everything else. The field saves itself a moment after you stop typing (or when you press Enter or close the screen).

A filter slot matches any version of its item: a damaged or enchanted sword matches a plain one. The Disk Drive and Advanced Interface have an **Exact** option for when only identical items should match.

## Blocks and items

| | What it does |
|---|---|
| **Vault Chest** | One-block storage with a built-in terminal and one disk slot (any tier). No power needed on its own; connect it to a network and its disk joins in. |
| **Portable Vault** | A Vault Chest to carry: use it to open a terminal over the disk inside, anywhere, with no network and no power. Any Storage, Fluid or Chemical Disk fits, in the slot at the right of its window; the disk and what's on it stay with the Portable Vault. |
| **Terminal** | Shows everything in the network. Left-click takes a stack, right-click takes half, shift-click sends a stack to your inventory. Click with an item to store it, or shift-click items in your inventory (hold Shift and drag across several stacks to store them all). Search by name, `@modid` for a mod's items, `#tag` for a tag (`#logs`, `#c:ingots`; JEI's `$tag` works too), or `~text` for what an item's tooltip says: its enchantments (`~sharpness` finds swords and enchanted books with Sharpness), potion effects, a custom name or lore, and anything other mods add to the tooltip (`~"tier 3"` for a jetpack's tier). With advanced tooltips on (F3+H), what they add can be searched too. Combine words to narrow it down: `#c:ingots iron`, `~mending pickaxe`. Double quotes keep words together: `~"sharpness v"`. Right-click the box to clear it. Sort by count, name or mod, and show everything, only what's craftable, or only what isn't. The sync button keeps the search box in step with JEI's or REI's. Craftable items show even when none are stored. Fluids show with their amount (in buckets): click one with a bucket to fill it, or right-click anywhere with a filled bucket to empty it into storage. The width and height buttons resize it (9, 12 or 15 columns wide, and as tall as your window allows), and the zoom box in the title bar makes it as big as possible. |
| **Crafting Terminal** | A Terminal with a 3×3 grid that refills from storage, so one shift-click on the result crafts as many as your storage allows. ✕ returns the grid to storage. JEI's "+" fills it from storage and your inventory as a crafting table's does, used items included: a charged jetpack, a worn or enchanted piece of armour (new ones first when there are both). When an ingredient is missing but the network has a pattern for it, the "+" turns blue and still works (the missing slots are marked blue; ones nothing can craft are red): a click fills the rest of the grid, and Ctrl-click also opens Request Crafting for each missing ingredient, so when the job is done you drag it into the empty slot. |
| **Pattern Encoding Terminal** | A Terminal with a ghost grid for writing patterns: slots only record items, so you can encode recipes for things you don't have. An ingredient or result the network can already craft gets a small green corner, as in the storage grid. Four buttons left of the grid pick the mode (the one in use is pressed in): **Crafting** is a 3×3 recipe; **Processing** takes up to 9 inputs and 3 outputs with amounts (scroll over a slot to change it), and its **Faces** button lets you pick which face of the machine each input goes into; **Stonecutting** takes one item and lets you pick which of the stonecutter's results the pattern makes (click or scroll over the result); **Smithing** takes a template, a base and an addition. The tree button under the mode buttons encodes a [pattern tree](#pattern-trees). The ✓ button writes the grid onto a Blank Pattern; put an encoded pattern in the lower slot to load it back and edit it. To wipe a pattern, put it in the lower slot, clear the grid and press ✓: it goes back on the blank stack. The grid and patterns stay in the terminal. |
| **Crafting Status Terminal** | Lists every crafting job on the network, Autocrafter by Autocrafter: what it makes, its progress, and what it is doing or waiting for (ingredients, a free machine, storage space, or a machine's results). A job waiting on machines names the machine and shows its picture: how long it has left ("Furnace ×2: 1:34 left"), or what's stopping it (out of fuel, low on fuel, output full, unloaded, gone). Hover a job for each machine's position and details: for furnaces, smokers and blast furnaces, what's cooking and how far along, the fuel left and the time left; for other mods' machines, which of the job's inputs they still hold and how much is ready to collect. Click a job's ✕ to cancel it, and its items go back into storage. |
| **Pattern Access Terminal** | The pattern slots of every Autocrafter and Pattern Provider on the network, each under its name (an Advanced Autocrafter's rows in use form one grid, like your inventory), so you can add, swap or take out patterns without walking to them. Each pattern shows as what it makes (with the amount), and its tooltip is still the pattern's. Providers are named after the machine they feed. Shift-click a pattern from your inventory to put it in the first holder that takes it. The **search** box keeps only the machines with a pattern that makes or uses what you type (a name, `@mod` or `#tag`), or named that, and fades their other patterns. **Click a machine's name or icon** to find it: the window closes and the machine is outlined in the world for 15 seconds, through walls, with chat saying where it is and how far. |
| **Universal Terminal** | The Crafting, Pattern Encoding, Pattern Access and Crafting Status Terminals in one. Switch modes with the tabs on the left of its window; it opens on the tab you used last. |
| **Disk Drive** | Holds 10 Storage or Fluid Disks, with a fill bar and a green/amber/red light per disk plus a drive total. Its front shows every inserted disk in its tier's colours, with the same fill light. New item types go to disks before linked chests. With Applied Energistics 2 installed it also takes AE2 storage cells, item or fluid, and other mods' cells built on them (such as infinite cells): see [Applied Energistics 2 cells](#applied-energistics-2-cells). Broken, a drive keeps its disks inside, like a shulker box: its tooltip lists them, and placed again it has them back (crafting a Disk Drive into an Advanced one keeps them too). An Advanced Disk Drive keeps its filter, Void excess and priority as well. |
| **Advanced Disk Drive** | Holds 20 disks. Its front has the same 10 bays, each showing a pair of slots. Its **Settings** button opens a [filter](#filters) (allow or block, with Exact matching) for what the network may store on its disks, a **priority** (drives with a higher one fill first and are emptied last; the default is 10), and **Void excess**: with an allow list, listed items that keep coming once the disks are full are destroyed instead of spilling into other storage, which suits farm overflow. |
| **Disk Workbench** | Sets up one disk at a time. A disk's own **filter** (up to 18 items or fluids plus tag and mod terms, as an allow or block list, with Exact matching) goes with the disk into any drive or Vault Chest: the disk then takes only what its filter lets in, and an allow list makes it the first place those things go, ahead of other disks. In an Advanced Disk Drive the drive's filter applies as well, so a disk takes only what both let in. **From contents** lists what the disk holds now. The **→** button moves everything on the disk into the disk in the slot beside it, as much as fits there (its filter and type limit apply), and says how much moved. With Applied Energistics 2 installed it works on AE2 cells too: see [Applied Energistics 2 cells](#applied-energistics-2-cells). **IO Port:** the switch at the right end of its title bar also makes it an IO Port, once a cable joins it to a network. *Empty into network* empties the disk in its top slot into the network; *Fill from network* fills it with whatever its filter lets in. When a disk is done (empty, or nothing more fits) it moves to the second slot, and pipes can put disks in the top slot and take finished ones from the second. It moves up to 16,384 items and 256 buckets every 4 ticks, for 2 FE/t while in either IO mode. |
| **Storage Disks** | Copper 1,024 items / 32 types · Iron 4,096 / 64 · Gold 16,384 / 64 · Diamond 65,536 / 128 · Netherite 262,144 / 256 · Stellar 1,048,576 / 512 · Galactic 4,194,304 / 1,024 · Cosmic 16,777,216 / 2,048 · Quantum 67,108,864 / 4,096 · Singularity 268,435,456 / 8,192. Made from a Disk Housing plus a Storage Chip. Sneak-use a disk on a Disk Drive, Vault Chest or Autocrafter to put it in; sneak-use an empty disk in the air to get both parts back. |
| **FE Disks** | Store FE for machines: Copper 1M · Iron 4M · Gold 16M · Diamond 64M · Netherite 256M · Stellar 1G · Galactic 4G · Cosmic 16G · Quantum 65G · Singularity 262G. Made from an FE Disk Housing plus a Storage Chip. They go in a Disk Drive. See [Powering machines](#powering-machines). |
| **Infinite Disks** | An **Infinite Cobblestone Disk** or **Infinite Water Disk** in a Disk Drive gives the network an endless supply: terminals show it as ∞, and jobs, Exporters and anything else take as much as they want. Cobblestone or water put away goes into the disk, so it never fills your other disks; what's taken comes from your other storage first, so any stored before gets used up. They go only in a Disk Drive and cost 1 FE/t like any disk. |
| **Fluid Disks** | Store fluids: one bucket per item the same chip holds, so Copper 1,024 buckets / 8 fluids · Iron 4,096 / 16 · Gold 16,384 / 16 · Diamond 65,536 / 32 · Netherite 262,144 / 64 · Stellar 1,048,576 / 128 · Galactic 4,194,304 / 256 · Cosmic 16,777,216 / 512 · Quantum 67,108,864 / 1,024 · Singularity 268,435,456 / 2,048. Made from a Fluid Disk Housing plus a Storage Chip. They go in the same Disk Drive and Vault Chest slots as item disks. |
| **Chemical Disks** | With Mekanism installed: store Mekanism's chemicals (gases, infusion types, pigments, slurries), as many buckets as a Fluid Disk of the same tier. Made from a Chemical Disk Housing (copper and Mekanism's HDPE Sheets) plus a Storage Chip. Same Disk Drive and Vault Chest slots as other disks; see [Mekanism chemicals](#mekanism-chemicals). |
| **Interface** | Where other mods' pipes meet the network. Anything a pipe, hopper or other block next to it puts in goes into storage. Each of its 9 entries keeps a stack of one item (or 16 buckets of a fluid) ready for them to take out, topped up from storage. Pick an entry's item by clicking with it, shift-clicking it in your inventory or dragging it from JEI or REI; a bucket picks its fluid. With an **Autocrafting Card**, when the network runs out of an entry's item, it asks the Autocrafters to craft the stack. |
| **Advanced Interface** | An Interface with more control, and a combined Importer and Exporter for the machine beside it. Each entry has a **mode** (the button under its name in the editor; a small arrow on the entry shows Push in orange, Pull in blue): **Keep ready** holds some for pipes and machines to take out, **Push into machine** sends it from the network into the blocks it's attached to, and **Pull from machine** takes it out of them into the network (a stack, or 4 buckets, per entry every quarter second). The editor shows only the amounts the mode uses: *Hold up to* / *Leave in network* / *Take in below* for Keep ready; *Keep in machine* (0: as many as fit) / *Leave in network* for Push; *Leave in machine* (0: pull everything) / *Stop at* (stop once the network has this many) for Pull. The block works on all six sides, the slim one on the side it faces; the network's own blocks are never pushed into or pulled from. With an Autocrafting Card, Push entries with a *Keep in machine* amount also get crafted when the network runs out. An **Accepts** button picks what pipes may put in: anything, only listed things, all but listed, or only what the network already holds; listed means the entries plus a tag and mod field, with Exact matching if you want it. Stack Upgrades add a row of 9 entries each (up to 45). With an **Autocrafting Card**, when the network runs out of what an entry keeps ready, it asks the Autocrafters for enough to top the entry up. |
| **Slim Interface** / **Slim Advanced Interface** | The Interfaces as cable parts: a thin plate on a cable that pipes reach only through its face, so a cable and an Interface share one block. Same window, entries, filter and Stack Upgrades as the block. Craft the block on its own for the slim one, and the slim one on its own to get the block back. |
| **Network Lock** | Locks the network it's on to whoever placed it and the players they trust: only they can use it. A **User** can use its terminals and wireless terminals (put items in, take them out, craft); an **Admin** can also open its other devices, change them, build onto the network and break it. Add players in its window (they start as Users; click a role to switch it), or with `/ironvault trust <player> [user\|admin]`, `/ironvault untrust <player>` and `/ironvault trusted`; the list is yours and covers all your locks. Every network block remembers who placed it, so nobody can cable into a locked network and a lock can't take over someone else's devices. Operators get past locks, and `accessControl` in the config turns them off. |
| **Wireless Antenna** | Wireless terminals work within 64 blocks of an Antenna on their network. Range Upgrades add 64 each (up to 4); a Dimensional Upgrade removes the limit. |
| **Wireless Terminal** / **Wireless Crafting Terminal** | Sneak-use on any network block to link it, then use it near an Antenna. Its side panel, right of the window, has 6 card slots: Range and Dimensional Upgrades add personal range, and the [expansion cards](#wireless-terminal-expansion-cards) add features. Sneak-use it anywhere else to see its cards on their own. The terminal stays put in your inventory while its screen is open. Set a key for **Open Wireless Terminal** in Controls to open one from anywhere in your inventory without holding it (or from the Curios Terminal slot, with Curios installed; Curios uses G for its own inventory). |
| **Wireless Hub** | Goes on your main network. Wireless Clients linked to it join their networks to it as if a cable ran between them: one network, sharing storage, power, patterns and Antennas. It serves 8 clients (Link Upgrades add 8 each) within 64 blocks (Range Upgrades add 64 each), in its own dimension only. Its screen lists its clients with where they are and whether they're connected; ✕ unlinks one. |
| **Wireless Client** | Goes on a remote network. Sneak-use it on a Wireless Hub to link it (the item remembers the hub), then place it. Right-click it to see its link; sneak-use it with an empty hand to unlink it. Broken, it keeps its link, so you can move it. Clients past the hub's places wait until one frees up. A basic client never links across dimensions, whatever the hub. Both ends' areas must be loaded. |
| **Advanced Wireless Hub** / **Advanced Wireless Client** | Linked to each other, they reach any distance, in any dimension. An Advanced Hub also serves basic clients within its range in its own dimension, and an Advanced Client works with a basic hub the same way. **Chunk loading:** while linked (a hub with at least one client, a client with a hub), each keeps its own chunk loaded, then the chunks of the network cabled to it and the machines and storage that network touches, nearest first, up to 9 chunks each (`advancedWirelessChunks` in the config). The chunks run as if you were there, so a far outpost and its farms keep working while you're away, even after a restart. The hub's screen and the client's status show how many chunks each keeps loaded. Unlinking or breaking one lets its chunks go. |
| **Ferrite Ore** / **Deepslate Ferrite Ore** | Drops Raw Ferrite (Fortune works; Silk Touch keeps the ore). Smelt or blast it, or the ore, into a **Ferrite Ingot**. Nuggets, ingots and raw ferrite pack into blocks. |
| **Ferrite Seeds** / **Ferrite Essence** (with Mystical Agriculture) | A tier 3 resource crop, added through Mystical Agriculture's plugin API (Iron Vault doesn't need the mod). Craft the seeds the way Mystical Agriculture's own are made, from any Ferrite Ingot (`c:ingots/ferrite`); 8 Ferrite Essence in a ring make 4 Ferrite Ingots. |
| **Autocrafter** | Holds 9 crafting patterns and crafts them on request. Its pattern grid shows each pattern as what it makes (elsewhere a pattern looks like a pattern unless you hold Shift). It also runs jobs that use processing patterns. More Autocrafters run more jobs at once (8 queued each), and spare ones share the work: an Autocrafter with no job of its own takes over a job waiting in another's queue, or else works on steps of a running job, its crafts and step lanes added to those of the Autocrafter running it, on the current step or on a later one whose ingredients are ready. Its window then shows what it's making and for which job. Its **crafting memory** holds the parts a job makes along the way; up to 4 empty item or fluid disks in its disk slots add their space to it. Its upgrade panel takes up to 2 **Speed Upgrades** (each adds its base speed again). The button at the right end of its title bar switches it to [work on its own](#autocrafters-on-their-own). |
| **Advanced Autocrafter** | An end-game Autocrafter: four times as fast (about 40 crafts a second), works on up to 4 steps of a job at once (while one step waits for a machine, steps that already have their ingredients carry on), 8,192 items and 256 buckets of built-in memory, and 32 queued jobs. Uses 8 FE/t idle and 32 FE/t while crafting. Its window has five rows of 9 pattern slots and a column on the right for the memory disks (one stack: click with a disk to add it, click to take the last one out). Its upgrade panel takes up to 4 **Stack Upgrades** (each opens another row of patterns; a row locked again keeps its patterns but doesn't use them) and up to 4 **Speed Upgrades** (each makes it 8 times as fast, for 8 FE/t more while crafting: with all four it does 32,768 crafts an operation, over 8,000 a tick, so a job is as good as instant), one card per slot; hovering a card slot says how many rows are open and how fast it crafts. |
| **Autocrafter Upgrade Kit** | Sneak-use it on an Autocrafter to turn it into an Advanced Autocrafter where it stands, keeping its patterns, disks, memory and jobs. Or craft it together with an Autocrafter. |
| **Pattern Provider** | Holds 9 processing patterns. Tick **Blocking** to send a new batch only once the machine's input slots are empty, so two recipes never mix in one machine. When a job needs one, it pushes a batch of inputs into a machine next to it (only if the machine takes all of them) and takes the awaited outputs back out of it. It uses whichever faces of the machine suit, whatever side it is on: a furnace, smoker or blast furnace gets what it cooks in the top and fuel in the side, and gives up its results from the bottom. Other machines get inputs through the face the provider touches, and through their other faces only what that face refuses. Machines, hoppers and Importers can also send outputs back into it. Tick **Redstone pulse** to give the machine one short redstone pulse after each batch, for machines that start on a signal; machines with a crafting grid get each item in its own slot (see [Machines with a crafting grid](#machines-with-a-crafting-grid)). Craft it on its own for a Slim Pattern Provider. Broken, it keeps its patterns and cards inside (only items still coming back from the machine drop), and its settings (Blocking, the redstone pulse, its FE Card's priority); they go with it into its slim form or an Advanced Pattern Provider. |
| **Slim Pattern Provider** | A Pattern Provider that mounts on a cable as a thin plate facing one machine, so a cable and a provider share one block. Craft it on its own to get the block back. |
| **Advanced Pattern Provider** | A Pattern Provider with a row of 9 pattern slots, and another row of 9 for each **Stack Upgrade** in its upgrade panel (up to 4: 45 slots; a row locked again keeps its patterns but doesn't use them). A processing pattern can name the face of the machine each of its inputs goes into (see [Choosing faces](#choosing-faces)); this provider follows it, while the regular one puts inputs wherever they fit, as before. Takes an FE Card like the regular one. Craft it on its own for a **Slim Advanced Pattern Provider**, and back. |
| **Job Requester** | Keeps items in stock by asking the Autocrafters for jobs; it crafts nothing itself, so the network needs enough Autocrafters (and patterns) for everything it asks for. See [Keeping items in stock](#keeping-items-in-stock). |
| **Power Cell, Solar Panel, Coal Generator, Potato Battery** | See [Power](#power). |

## Autocrafting

1. Craft **Blank Patterns** (paper + a Vault Circuit) and a **Pattern Encoding Terminal**.
2. Put blanks in the terminal's top-right slot. Set up a recipe in the grid by clicking items in, dragging them from JEI, or pressing JEI's "+" on any recipe, then press **✓**. Nothing is used up except the blank. In processing mode a slot can hold a fluid instead: click it with a bucket (or any tank item) for 1 bucket of its fluid, click again to add another, scroll to change the amount (by a bucket, or 100 mB with Shift), or drag a fluid from JEI. Right-click with the bucket to put the bucket item itself.
3. Put **crafting** patterns in an **Autocrafter**. Put **processing** patterns in a **Pattern Provider** placed against the machine, or in a **Slim Pattern Provider** on a cable facing it. A provider works a furnace from any side and brings the results back itself. To keep the furnace burning, put fuel in the pattern (for example 8 Cobblestone + 1 Coal → 8 Stone) or fuel it yourself.
   In crafting mode, **Substitutes** marks a pattern as able to use other items its recipe accepts: a job short of oak planks then takes birch planks from storage before crafting more oak, or, with no pattern for oak planks, crafts birch planks from a birch planks pattern. If no pattern makes any other planks either, it uses the vanilla recipes in the same family as your planks pattern: next to an Oak Log → Oak Planks pattern, a Crafting Table pattern with Substitutes on gets acacia planks crafted from acacia logs. That only happens for a recipe that takes any planks; acacia logs never make oak planks, and acacia planks don't show as craftable on their own. A copy of an ingredient carrying other data stands in too, when the recipe still takes it: a charged Iron Jetpack for the uncharged one encoded in a Gold Jetpack pattern (the charge carries over to the new jetpack), a filled shulker box for an empty one. Worn copies of an ingredient that wears (an Infusion Crystal) stand in for new ones. Off, it uses only the exact items you encoded.
   To reuse a pattern, **sneak-use it in the air** (or encode an empty grid over it in the terminal) and it's a Blank Pattern again.
4. In any Terminal the item now shows as craftable. Click it when none are stored (or Ctrl-click any time), choose an amount, check the summary (what it will craft, what it uses, anything missing), and press **Start**. **Preview** opens the whole job itemized like an invoice: a row for every item and fluid with its icon and how much comes from storage, is crafted on the way or is missing (missing rows in red), with totals underneath. Its **Tree** button shows the job as a tree instead: what each crafted thing is made from, with how much is needed there and whether it's crafted, taken from storage or missing. Click a row to open or shut its branch. Big jobs start folded (only the request's own ingredients show), an item crafted earlier in the tree shows "See above" rather than repeating its branch, and very deep or very large trees are cut short. You can start the job from there too.
   **Fluids and chemicals** a processing pattern makes show as craftable too, with "Craft" in place of an amount when none are stored. Click one (with nothing on the cursor) to ask for it: the amount is in millibuckets and the buttons step by 1, 10 and 64 buckets. The job, its preview and its tree work as for items, and the result goes to storage.

### Pattern tools

- **In the Pattern Encoding Terminal**, Processing mode has two small buttons beside the arrow: **×2** multiplies every amount in the grid (inputs and outputs, fluids and chemicals too) and **÷2** divides them. Hold Shift for ×3 and ÷3. A button greys out when an amount would pass 99 items or 99 buckets, or wouldn't divide evenly.
- **The Pattern Editor** (Blank Pattern + Vault Circuit + Ferrite Ingot) changes up to 27 encoded patterns at once. Use it in the air to open its window and put patterns in its slots; closing the window gives them back.
  - **Multiply** and **Divide** change every amount in the processing patterns by the factor beside them (2 to 99; Shift-click the arrows to step by 10). Crafting patterns keep the amounts their recipe sets.
  - **Replace** puts one ingredient in place of another in every pattern, with the same amounts: click the left slot with what to replace and the right slot with what takes its place (an item, or a bucket or tank for its fluid or chemical; right-click for the container itself). The arrows button swaps them, to undo a replace. A crafting or smithing pattern changes only if a recipe takes the new ingredients, and then makes what that recipe makes (oak planks to birch planks turns an Oak Slab pattern into a Birch Slab one). A stonecutting pattern changes only if the stonecutter still makes its result.
  - Under the buttons it says how many patterns changed; the ones left as they were are marked red.

### Stonecutting and smithing patterns

An Autocrafter runs **stonecutting** and **smithing** patterns as well as crafting ones. In the Pattern Encoding Terminal, cycle the mode to Stonecutting, put in the item to cut, and click (or scroll over) the result until it shows the one you want ("Result 2 of 3"); or press JEI's or REI's "+" on a stonecutter recipe. In Smithing mode, put in the template, the base and the addition, or use "+" on a smithing recipe. Netherite gear can then be requested like anything else, and the planner works out the parts.

A pattern that makes more of something it takes in, such as the recipe that copies a **smithing template** (one template, seven diamonds and netherrack make two), is planned with the template as a **seed**: the job takes one from storage to start, gets it back with each copy, and makes only as many copies as it needs. With none in storage the preview shows one template missing. So a netherite sword's job can copy the template it uses, as long as you keep one.

### Encode and upload

The upload switch in the Pattern Encoding Terminal (under the mode buttons) makes **Encode** put the new pattern straight into the network instead of the encoded slot:

- **Crafting, stonecutting and smithing patterns** go into the first Autocrafter (working for the network) with a free pattern slot.
- **Processing patterns** go into a Pattern Provider beside the recipe's machine. JEI's "+" tells the terminal which machine a recipe is for (a Furnace for smelting, a Crusher for Mekanism's crushing), so a pattern filled that way finds its provider by itself. When it can't tell (a pattern filled by hand, or no provider beside that machine has room), a list of the providers with free slots opens, each named after the machine it feeds; pick one, or keep the pattern in the terminal.
- With no free slot anywhere, the pattern stays in the encoded slot and the terminal says so.

### Pattern trees

The tree button in the Pattern Encoding Terminal (under the mode buttons, outside Processing mode) encodes the pattern in the grid **and** a pattern for every part it needs that has none yet, and their parts, in one go. First a list shows the whole tree, one row per part, indented under what needs it:

- **New pattern** (ticked): a pattern will be encoded, from the part's first recipe: crafting table first (vanilla's recipes before other mods'), then stonecutter, smithing table, furnace. If there's more than one, arrows pick another ("< 1/3 >").
- **Has a pattern**: the network already makes it; the tree stops there.
- **Raw material**: ingots, gems, dusts, ores, logs, stone, sand, crops and the like get no pattern unless you tick them, even if a mod adds a recipe (Mystical Agriculture's iron ingot from essence stays raw). The list is the item tag `ironvault:tree_raw_materials`, so packs can change it.
- **Furnace recipe**: something only a furnace makes (glass) waits for a tick; ticked, it becomes a processing pattern for a furnace beside a Pattern Provider.
- A recipe that only turns something back into what it was made from (cobblestone from stone, which only comes from cobblestone) is never picked on its own, and one that needs something higher up the tree is skipped.

Tick or untick any row to put it (and its parts) in or leave it out, then press **Encode**: the patterns are written on Blank Patterns from the terminal, your inventory or storage, and go into your inventory. With **upload** on (the same switch, also at the bottom left of the tree's list), they go into the network instead: crafting patterns into Autocrafters, the tree's furnace patterns into providers beside a furnace. The list says beforehand how many fit and how many free slots are short; whatever doesn't fit goes into your inventory. Hover a row to see what its recipe takes and how much of it is stored.

### Choosing faces

Some machines want a particular input in a particular face (fuel in the side, a catalyst in the bottom). In Processing mode, turn on **Faces** (the button under the mode buttons) and click an input to pick its face: any, bottom, top, north, south, west or east (right-click goes back). Each input shows its face as a small letter. An **Advanced Pattern Provider** puts each input in through the face you picked, and the rest wherever they fit; a regular Pattern Provider ignores faces, so the same pattern works in both.

### Autocrafters on their own

The button at the right end of an Autocrafter's title bar switches it between working for the network's jobs (**Network**, the default) and working **on its own** (**Standalone**), like a crafter on a conveyor. It switches to Standalone only when it has no jobs: its memory disks come out into your inventory (onto the ground if it's full), and anything left in its built-in memory goes to storage, or out with them. Switched back, what's in its Input, Output and Keep slots comes out the same way (reservations stay). Working on its own it takes no jobs and its patterns don't count as the network's, even on a network with storage, and it needs no network at all. Its window shows an **Input** grid (9 slots), an **Output** grid (6 slots) and six **Keep** slots in place of the job and the memory:

- Pipes (or you) put ingredients into the input; it crafts the **first** of its patterns it has everything for and puts the result in the output, where pipes take it. Pipes can't take from the input.
- **Its network feeds it too.** It's still part of the network on its sides (through cables, Importers and other devices), as storage that only takes things in: what its patterns use, by the same rules as pipes, before any other storage there. So Importers on a cable beside it fill its input, and it hands nothing back out to that network. What its patterns don't use (seeds from planters, say) passes on through an Interface facing it to the network beyond, after any other storage on its own network has had the chance to take it. Ingredients never pass on: while its input is full, they wait where they are (in the planters), so none skip it uncombined.
- **An Interface is where its network ends.** It never joins the network through an Interface facing it (an Interface block, or a Slim Interface on a cable). Results go out in this order:
  1. into each Interface facing it, which passes them on to its own network as it does for pipes;
  2. into storage on its own network, but never its own input (another standalone Autocrafter there takes them if one of its patterns uses them);
  3. if nothing takes them, they stay in its output.
- **Power through the Interface:** put an FE Card in that Interface and it powers the Autocrafter from the network beyond (its FE Disks, then its Power Cells, leaving them enough to keep that network running). The Autocrafter's FE then keeps its own network running (the Importers' upkeep), and it shares its FE with the other standalone Autocrafters there, each taking half the difference from any that hold more. Several Autocrafters can share one Interface block, each pushing results into it and taking power through it.
- **Chains:** for steps that go Importers → Autocrafter → Interface → Autocrafter → Interface → storage, each Interface (with an FE Card) passes results and power one link along. A Slim Interface on the next cable does this; an Interface *block* touching two standalone Autocrafters joins neither of them, so give it a cable on its other side. Autocrafters side by side share a network, so results pass between them without an Interface.
- **Where a pattern's result goes:** working on its own, each pattern has a small checkbox in its top-right corner. Check it to send what the pattern makes back into the input instead of the output (for another of its patterns, like the next tier of Mystical Agriculture essence). Such a pattern crafts only when the input has room for its result. If none of its patterns uses that result, the input won't take it, so it still goes to the output (the pattern's tooltip says so).
- An ingredient a recipe gives back as itself, such as Mystical Agriculture's **infusion crystals** (worn a little more, or not at all), goes back into the input and is used again; anything else a recipe gives back (an empty bucket) goes to the output. With Substitutes on, worn crystals stand in for new ones, the most worn first.
- Only what its patterns use goes in, into any free input slot, whether by hand, by pipes or by its network. To keep a flood of one ingredient from leaving another without room, reserve slots (below).
- **Reserved slots:** press the padlock above the input grid, then click an input slot with an item to keep that slot for it (click with an empty hand to reserve it for what's in it, or to clear it), and press the padlock again when done. A reserved slot takes only its item (any copy, worn or not), and shows the item faded while it's empty; a reserved slot that holds something has a blue corner. Reserve a slot for each ingredient of a recipe and a flood of one ingredient can never leave another without room.
- **Keep slots** hold what every craft uses and gets back, such as an infusion crystal or a tool a recipe returns. They're yours alone: pipes can't put anything in or take anything out. A craft takes an ingredient from Keep only if its recipe gives it back, and it goes back to Keep, so nothing kept is ever used up by accident (a crystal that wears out on its last use is the exception).
- **It runs on FE: 40 FE a craft.** An Interface facing it with an FE Card, a generator beside it (a Solar Panel, Potato Battery or Coal Generator), another mod's cable or generator, or Power Cells on its network power it. It holds 4,000 FE (an Advanced Autocrafter 32,000), and the more FE comes in, the faster it crafts, up to its full speed: about 10 crafts a second for 20 FE/t (an Advanced Autocrafter 40 a second for 80 FE/t; Speed Upgrades raise the top speed, so then only the FE coming in and what's in its input limit it). A Potato Battery's 2 FE/t is a craft a second. Its FE shows as a red bar under the arrow, and it says *Needs power* when it has none.
- On a network it also draws FE from the network's FE Disks, then its Power Cells (leaving the cells enough to keep the network running).

### Machines with a crafting grid

Some machines craft from a 3×3 grid and start on a redstone signal, such as the Eternal Forge from The Eternal Blade. Their mods list them in the block tag `ironvault:keeps_pattern_layout`, and a Pattern Provider then lays each batch out as the pattern has it: pattern input 1 goes into the machine's slot 1, input 4 into slot 4, and so on, through the face the provider touches. A batch goes in only if every item fits in its own slot; nothing is ever put in another slot, since an item in the wrong place isn't a recipe there.

- Tick **Redstone pulse** in the provider's window so each batch is followed by one short pulse into the machine (weak power, toward that machine only): one batch, one craft.
- Tick **Blocking** as well, so the next batch waits until the machine has used up the last one. The provider takes the results back out as usual.
- With JEI, a recipe shown on a 3×3 grid (nine input slots, blank ones included) is encoded with its layout: each slot becomes the pattern input of the same number.

Ingredients are reserved from storage when a job starts, intermediate items are made as needed (requesting chests from logs makes the planks first; requesting iron blocks from ore smelts the ingots first), and each finished item goes into storage as soon as it's made. Fluids work the same way: a Pattern Provider pours a pattern's fluids into the machine's tank (or a cauldron) and drains fluid outputs back out. A job needs an Autocrafter on the network to run, even if all its steps are processing. A processing step waits for its main output to come back: any of that item entering the network goes to the waiting job first. An ingredient that a crafting recipe gives back unchanged after each craft, such as Mystical Agriculture's **Master Infusion Crystal**, is needed only once per job: it goes back to the job after every craft and is used again, and returns to storage when the job is done. An ingredient that wears with each craft, such as the regular **Infusion Crystal**, counts by the crafts it has left when the pattern has **Substitutes** on: worn copies stand in for new ones, the most worn first, so five crystals with 200 uses left make 1,000 crafts, and only what they can't cover needs new ones. Without Substitutes the pattern uses only the exact item encoded, so each craft needs a new one. Something that comes back as a different item (an empty bucket) isn't the ingredient again. A processing pattern's extra outputs (encoded as second and third outputs) count as **byproducts**: when a later step of the same job uses one, the job waits for it to come back instead of taking it from storage or crafting it. Jobs survive a world reload. A **Crafting Status Terminal** (or the Universal Terminal's status tab) shows every job on the network with its progress and what it waits for, down to the machine it's waiting on and how far along that machine is, and cancels any of them. A processing step counts towards a job's progress as its results come back, so the bar keeps moving while a furnace cooks; the Autocrafter's own screen shows its current job and has a **Cancel** button too. Cancelling returns everything to storage.

### Keeping items in stock

A **Job Requester** on the network asks for crafting jobs by itself to keep items stocked. Its window has a row of 8 jobs, with a tick box under each; every **Stack Upgrade** adds another row of 8 (up to 4, so 40 jobs). Click a job slot with an item (or shift-click it in your inventory, or drag it from JEI) to pick what to keep, then set:

- **Batch:** how many to ask for in one job.
- **Stop at:** the most to keep. While storage holds fewer, the requester asks for a batch (or just enough to reach this, if that's less). Once storage holds this many it stops asking, and starts again when the count drops.
Fluids work too: click a job slot with a filled bucket (or drag a fluid from JEI) and its amounts are in millibuckets (1,000 to a bucket). So do Mekanism chemicals: drag one from JEI or click the slot with a tank holding it. (Terminals list craftable items only, so a Job Requester is how you ask for a fluid or chemical on its own.)

- **Keep each:** a safety stock for ingredients. A batch is only requested if every ingredient it takes from storage stays at or above this amount afterwards (buckets for fluids). With 10 logs and *Keep each* at 6, a requester making planks uses 4 logs and then waits for more. If a smaller batch would fit, it still waits for a full one.

Tick a job's box to start it, untick to stop (a batch already running still finishes). Each job asks for one batch at a time and waits for it to finish before asking for another, and the jobs carry a tag so a world reload doesn't double them up. The light beside each box shows what the job is doing: green while crafting, blue when stocked, amber when it's waiting on ingredients it must keep or on busy Autocrafters, and red when something needs fixing (no pattern, missing ingredients, not enough crafting memory, no Autocrafter, or the network is offline). Select a job to see the reason in full. When it's waiting on ingredients, the job's panel and tooltip list what it's short of and how many (or, with *Keep each*, which ingredients a batch would take below the safety stock). A job that can't start tries again after 1 second, then backs off to every 10 seconds. Right-click a job slot to clear it. Requested jobs show up in the Crafting Status Terminal like any other and can be cancelled there; untick the job first, or it will ask again.

### Crafting memory

Each Autocrafter keeps the intermediate items a job crafts (the planks on the way to chests) in its own **crafting memory** until a later step uses them. Results and raw ingredients never go there. On its own the memory holds 512 items of up to 16 kinds, and 16 buckets of up to 4 fluids for fluid patterns (an Advanced Autocrafter: 8,192 items of 64 kinds and 256 buckets of 16 fluids). Put up to 4 **empty Storage Disks or Fluid Disks** in the slots under the memory (on an Advanced Autocrafter, on the memory stack in the column at the right of its window) to add each disk's space; disks with something on them don't fit.

- The preview shows how much memory a job needs at its peak. A job goes to the least busy Autocrafter with enough memory; if none has enough, the preview says so and shows the largest memory on the network.
- The memory is read-only: click an item to take a stack (right-click for half, Shift-click straight to your inventory), but nothing can be put in. A job that loses items it was holding waits for more of them to reach the network.
- A disk can't be removed while it holds items or while the jobs queued there need its space; a padlock marks it. Anything left in memory when the Autocrafter goes idle goes back to storage.
- Breaking a powered Autocrafter returns its jobs and memory to the network. Items still on the built-in memory drop, and items on a disk stay on that disk.

### How big a job can be

The planner works on the recipe graph, not a tree: each distinct item is planned once, however many recipes use it, so a step list has one step per item. It takes a few milliseconds for jobs with over a thousand distinct items (the game tests plan a 20-layer graph of 801 craftable items and check the result). Recipe loops such as ingots ↔ blocks are skipped. What limits a big job in practice is crafting memory and time: an Autocrafter runs about 10 crafts a second, one step at a time. Idle Autocrafters on the network **help**: each one with no job of its own lends its crafts per operation to a busy one (its screen says *Helping*), so a big job goes faster for every spare Autocrafter. An **Advanced Autocrafter** runs about 40 a second and works on up to 4 steps at once, so a step waiting on a slow furnace doesn't hold up the parts of the job that don't depend on it.

![Requesting a craft](docs/images/craft_request.png)

## Upgrade cards

Every device keeps its cards the same way: in an **upgrade panel** hanging off the right edge of its window, one card per slot, each empty slot showing faded what it takes (hover it for the list). Shift-click a card in your inventory to fill every free slot that takes it, or sneak-use a card on the device (or on a part on a cable) to put one in. Anything a card adds to the window sits under the cards in the same panel: the Redstone Card's mode button, the Magnet Card's mode button, the FE Card's power priority. How many: 4 slots on most devices, 6 in a wireless terminal; Pattern Providers and Interfaces have 3 Accelerator Card slots above their FE Card (an Advanced Interface has 4 Stack Upgrades and an Autocrafting Card above those, an Advanced Pattern Provider 4 Stack Upgrades); 8 on an Advanced Autocrafter (4 Stack and 4 Speed Upgrades); one Redstone, Autocrafting or FE Card each.

| Card | Goes in | Effect |
|---|---|---|
| **Range Upgrade** | Wireless Antenna or Wireless Hub (or a wireless terminal, for a personal bonus) | +64 blocks each |
| **Link Upgrade** | Wireless Hub | 8 more clients each |
| **Dimensional Upgrade** | Wireless Antenna or wireless terminal | Unlimited range, from any dimension. The network's area must stay loaded. |
| **Speed Upgrade** | Importer, Exporter | Transfers more often: every 10 → 6 → 4 → 2 → 1 ticks |
| | Block Breaker, Block Placer, Vacuum | Works more often: every 16 → 8 → 4 → 2 → 1 ticks |
| | Autocrafter | Up to 2; its 2 crafts per operation again each: 2 → 4 → 6 |
| | Advanced Autocrafter | 8 times as many crafts per operation each: 8 → 64 → 512 → 4,096 → 32,768 (every 4 ticks) |
| **Stack Upgrade** | Importer, Exporter | Doubles the items moved per transfer: 16 → 32 → 64 → 128 → 256 |
| | Advanced Autocrafter, Advanced Pattern Provider | Another row of 9 pattern slots each: 9 → 18 → 27 → 36 → 45 |
| | Job Requester | Another row of 8 jobs each: 8 → 16 → 24 → 32 → 40 |
| | Advanced Interface (block or slim) | Another row of 9 entries each: 9 → 18 → 27 → 36 → 45 |
| **Redstone Card** | Importer, Exporter, Block Breaker, Block Placer, Vacuum | Redstone control, with a mode button under the cards |
| **Autocrafting Card** | Block Breaker | A pattern slot for its tool: a worn-out tool is replaced from storage or crafted |
| | Interface and Advanced Interface (block or slim) | Crafts what an entry keeps ready when the network runs out |
| **FE Card** | Pattern Provider, Interface (block or slim, Advanced too) | Powers the machines it's attached to from the network's FE Disks, with a priority (see [Powering machines](#powering-machines)) |
| **Accelerator Card** | Pattern Provider, Interface (block or slim, Advanced too) | Up to 3: the machines it's attached to run 2, 4 or 8 times as fast. Each game tick their own logic runs 1, 3 or 7 more times, so a furnace smelts and burns fuel faster, and a machine with its own power uses that faster too. The network pays 32 FE for every extra tick of every machine (added to the device's upkeep). One device speeds a machine up at a time. It never speeds up Iron Vault's own blocks, crops or blocks in the `ironvault:not_accelerated` tag (spawners by default). |
| **Magnet Card** | Wireless terminal | See below |
| **Restock Card** | Wireless terminal | See below |
| **Auto-stock Card** | Wireless terminal | See below |
| **Pick Block Card** | Wireless terminal | See below |
| **Universal Card** | Wireless terminal | See below |
| **Charging Card** | Wireless terminal | See below |

### Wireless terminal expansion cards

These work while the terminal is anywhere in your inventory (hotbar, backpack slots or offhand) or in the Curios Terminal slot, and anything that touches storage needs you in range of the network, as when you open the terminal.

| Card | What it does | Recipe |
|---|---|---|
| **Magnet Card** | Pulls dropped items within 8 blocks to you. A button under the card slots switches between *into the inventory* (the default), *into the network* (straight into storage while you're in range, your inventory when you're not) and *off*. It leaves alone items that can't be picked up yet, such as ones you just threw. | `IRI` / `ECE` / `IRI`: iron, redstone, ender pearl, circuit |
| **Restock Card** | Keeps the stackable stacks in your hotbar full from storage, so you never run out of the block you're building with. It pauses while a screen is open and in creative. | `IHI` / `RCR` / `IHI`: iron, hopper, redstone, circuit |
| **Auto-stock Card** | Keeps set amounts of up to 18 items anywhere in your inventory (64 torches, 16 ender pearls, a stack of steak) from storage while you're in range. Its list is in its own window: the button under the terminal's card slots opens it. Click an entry with an item to list it (to keep as many as you hold, or a stack for a single item), shift-click one in your inventory, or drag one from JEI; click an entry to type its amount, or use the mouse wheel on it (Shift for a stack); right-click to take it off. *Extras: sent to the network* also sends back what you carry over an amount, and an amount of 0 sends all of it: junk you pick up goes straight into storage. Items match exactly (damage, enchantments, name). Like Restock it pauses while a screen is open and in creative; Restock leaves the items on this list to it. | A Restock Card, a comparator and a chest (shapeless) |
| **Pick Block Card** | Pick block (middle click) on a block you have none of takes a stack of it out of storage into your hotbar. Survival only; creative pick block already makes items. | ` S ` / `RCR` / ` E `: spyglass, redstone, circuit, ender pearl |
| **Wireless Pattern Encoding Terminal** / **Wireless Pattern Access Terminal** / **Wireless Crafting Status Terminal** | The block terminals in your pocket, linked and used like a Wireless Terminal. The Pattern Encoding one keeps its grid and patterns on the item and has the card panel; the other two take cards by sneak-use in the air. Patterns and jobs are for the network's admins, so a player trusted only as a user is turned away. |
| **Wireless Universal Terminal** | A Universal Terminal in your pocket: a wireless terminal with a Universal Card built in. Its cards are in the Crafting tab; a player trusted only as a user gets the Crafting tab alone. |
| **Charging Card** | Charges everything in your inventory that stores FE (armor, tools, a jetpack) from the network's FE Disks, as fast as each item takes it, while you're in range. | `GLG` / `RCR` / `GLG`: gold ingot, lightning rod, redstone, circuit |
| **Universal Card** | The terminal opens as a Universal Terminal: Crafting, Pattern Encoding, Pattern Access and Crafting Status tabs. The tab it's on and the encoder's grid and patterns are kept on the item. Change cards in the Crafting tab. | ` U ` / `ECE` / ` R `: Universal Terminal, ender pearl, circuit, redstone |

## Recipes

Day-one items use only copper, glass and wood. Power uses copper and cobblestone. Network devices use iron, ferrite, gold and redstone, and the higher disk tiers ramp up. Recipes that take ferrite accept any mod's (`c:ingots/ferrite`), and furnaces smelt any mod's ferrite ore and raw ferrite.

| Item | Recipe |
|---|---|
| Copper Storage Chip | ` C ` / `CGC` / ` C `: copper ingot, glass |
| Disk Housing | `CPC` / `C C` / `CCC`: copper ingot, glass pane |
| Copper Storage Disk | Disk Housing + Copper Storage Chip (shapeless) |
| Vault Chest | `PGP` / `CDC` / `PPP`: planks, a glass pane top-centre, a Copper Storage Chip in the middle with a Cable either side (comes with a Copper Storage Disk installed) |
| Solar Panel | `GGG` / `CCC`: glass, copper ingot |
| Coal Generator | `CCC` / `CFC` / `SSS`: copper ingot, furnace, cobblestone |
| Potato Battery | potato + copper nugget + iron nugget (shapeless) |
| Power Cell | `ICI` / `CBC` / `ICI`: iron, copper ingot, block of copper |
| Ferrite Ingot | smelt or blast Ferrite Ore or Raw Ferrite; or (with Mystical Agriculture) `EEE` / `E E` / `EEE`: Ferrite Essence, makes 4 |
| Vault Circuit ×2 | ` R ` / `IFI` / ` R `: iron ingot, Ferrite Ingot, redstone |
| Advanced Vault Circuit ×2 | `QGQ` / `CDC` / `QGQ`: Nether Quartz, gold ingot, Vault Circuit, diamond (any mod's quartz, gold and diamonds, by their `c:` tags) |
| Stellar Vault Circuit | ` E ` / `ANA` / ` E `: echo shard, Advanced Vault Circuit, Netherite Scrap |
| Cable ×8 | `CFC`: copper ingot, Ferrite Ingot, copper ingot in a row |
| Terminal | `IGI` / `ICI` / `IRI`: iron, glass pane, circuit, redstone |
| Crafting Terminal | Terminal + crafting table + circuit (shapeless) |
| Disk Drive | `III` / `CHC` / `III`: iron, circuit, chest |
| Advanced Disk Drive | `GXG` / `ARA` / `DGD`: gold, Disk Drive, Advanced Vault Circuit, comparator, diamond |
| Disk Workbench | `ICI` / `HWH` / `III`: iron, circuit, Disk Housing, crafting table |
| Chest Link | Cable + circuit + chest (shapeless) |
| Storage Bus | Chest Link + circuit + 2 gold ingots (shapeless) |
| Importer / Exporter | Cable + circuit + hopper / dropper (shapeless) |
| Facade ×4 | ` C ` / `CBC` / ` C `: four Cables around any full block |
| Iron Storage Chip | `IRI` / `XCX` / `IXI`: iron, redstone, circuit, **3 Copper Chips** |
| Gold Storage Chip | `GRG` / `XAX` / `GXG`: gold, redstone, Advanced Vault Circuit, **3 Iron Chips** |
| Diamond Storage Chip | `DRD` / `XAX` / `DXD`: diamond, redstone, Advanced Vault Circuit, **3 Gold Chips** |
| Netherite Storage Chip | `DND` / `XAX` / `DXD`: diamond, netherite ingot, Advanced Vault Circuit, **3 Diamond Chips** |
| Stellar Storage Chip | `EXE` / `XSX` / `ECE`: end crystal, Nether Star, Stellar Vault Circuit, **3 Netherite Chips** |
| Galactic Storage Chip | `SXS` / `XEX` / `SCS`: Shulker Shell, echo shard, Stellar Vault Circuit, **3 Stellar Chips** |
| Cosmic Storage Chip | `BXB` / `XHX` / `BCB`: Dragon's Breath, Heavy Core, Stellar Vault Circuit, **3 Galactic Chips** |
| Quantum Storage Chip | `NXN` / `XSX` / `NCN`: Netherite Ingot, Nether Star, Stellar Vault Circuit, **3 Cosmic Chips** |
| Singularity Storage Chip | `SXS` / `XHX` / `SCS`: Nether Star, Heavy Core, Stellar Vault Circuit, **3 Quantum Chips** |
| Storage Disk (any tier) | Disk Housing + Storage Chip (shapeless) |
| Fluid Disk Housing | `CPC` / `CBC` / `CCC`: copper ingot, glass pane, bucket |
| Fluid Disk (any tier) | Fluid Disk Housing + Storage Chip (shapeless) |
| Chemical Disk Housing (Mekanism) | `CHC` / `HPH` / `CCC`: copper ingot, HDPE Sheet, glass pane |
| Chemical Disk (any tier, Mekanism) | Chemical Disk Housing + Storage Chip (shapeless) |
| FE Disk Housing | `CPC` / `CRC` / `CCC`: copper ingot, glass pane, block of redstone |
| FE Disk (any tier) | FE Disk Housing + Storage Chip (shapeless) |
| Infinite Water Disk | ` W ` / `AHA` / ` W `: water bucket, Advanced Vault Circuit, Fluid Disk Housing (the buckets come back) |
| Infinite Cobblestone Disk | ` L ` / `AHA` / ` W `: lava bucket, Advanced Vault Circuit, Disk Housing, water bucket (the buckets come back) |
| Wireless Antenna | ` E ` / `ICI` / `IGI`: ender pearl, iron, circuit, gold |
| Wireless Terminal | ` E ` / `GTG` / ` G `: ender pearl, gold, Terminal |
| Portable Vault | ` T ` / `ICI` / ` I `: Terminal, iron ingot, Vault Circuit |
| Wireless Crafting Terminal | Wireless Terminal + crafting table + circuit (shapeless) |
| Wireless Pattern Encoding, Pattern Access, Crafting Status and Universal Terminals | Wireless Terminal + the matching block terminal (shapeless) |
| Wireless Hub | `EAE` / `CRC` / `III`: ender pearl, Wireless Antenna, circuit, block of redstone, iron |
| Wireless Client | `IEI` / `CRC` / `III`: iron, ender pearl, circuit, redstone |
| Advanced Wireless Hub | `GXG` / `YHY` / `GXG`: gold ingot, Dimensional Upgrade, eye of ender, Wireless Hub |
| Advanced Wireless Client | ` X ` / `GWG` / ` Y `: Dimensional Upgrade, gold ingot, Wireless Client, eye of ender |
| Autocrafter | `ICI` / `RTR` / `ICI`: iron, circuit, redstone, crafting table |
| Autocrafter Upgrade Kit | `DGD` / `VAV` / `DGD`: diamond, block of gold, Advanced Vault Circuit, Autocrafter |
| Advanced Autocrafter | Autocrafter + Autocrafter Upgrade Kit (shapeless), or sneak-use the kit on a placed Autocrafter |
| Pattern Encoding Terminal | Terminal + Blank Pattern + circuit (shapeless) |
| Crafting Status Terminal | Terminal + circuit + clock (shapeless) |
| Job Requester | `FKF` / `CTC` / `FWF`: Ferrite Ingot, comparator, circuit, Terminal, clock |
| Pattern Access Terminal | Terminal + Blank Pattern + ender pearl (shapeless) |
| Universal Terminal | Crafting + Pattern Encoding + Pattern Access + Crafting Status Terminals (shapeless) |
| Pattern Provider | `ICI` / `PHP` / `ICI`: iron, circuit, Blank Pattern, hopper; or a Slim Pattern Provider on its own |
| Slim Pattern Provider | a Pattern Provider on its own |
| Advanced Pattern Provider | `GDG` / `AXA` / `GDG`: gold ingot, diamond, Advanced Vault Circuit, Pattern Provider; or a Slim Advanced Pattern Provider on its own |
| Slim Advanced Pattern Provider | an Advanced Pattern Provider on its own |
| Blank Pattern ×4 | ` P ` / `PCP` / ` P `: paper, circuit |
| Range Upgrade | ` E ` / `GCG` / ` R `: ender pearl, gold, circuit, redstone |
| Dimensional Upgrade | `EDE` / `AXA` / `EDE`: eye of ender, diamond, Advanced Vault Circuit, Range Upgrade |
| Speed Upgrade | `RSR` / `SCS` / `RSR`: redstone, sugar, circuit |
| Stack Upgrade | `RHR` / `ICI` / `RHR`: redstone, chest, iron, circuit |
| Link Upgrade | `IEI` / `CRC` / `IEI`: iron, ender pearl, circuit, redstone |
| Redstone Card | `RTR` / `QCQ` / `RTR`: redstone, redstone torch, quartz, circuit |
| Autocrafting Card | ` P ` / `RCR` / ` W `: paper, redstone, a Vault Circuit, a crafting table |
| FE Card | `RCR` / `TVT` / `RCR`: redstone, copper ingot, redstone torch, circuit |
| Accelerator Card | `GKG` / `SAS` / `GKG`: gold ingot, clock, Speed Upgrade, Advanced Vault Circuit |
| Level Emitter | Cable + circuit + comparator + redstone torch (shapeless) |
| Storage Monitor | glass pane + circuit + Ferrite Ingot + glowstone dust (shapeless) |
| Conversion Monitor | Storage Monitor + hopper (shapeless) |
| Ferrite Bead (2) | ` N ` / `N N` / ` N `: Ferrite Nuggets |
| Network Visualizer | `FGF` / `FCF` / ` K `: Ferrite Ingots, a glass pane, a Vault Circuit, a Cable |
| Pattern Editor | Blank Pattern + circuit + Ferrite Ingot (shapeless) |
| Block Breaker | Cable + circuit + iron pickaxe (shapeless) |
| Block Placer | Cable + circuit + dispenser (shapeless) |
| Vacuum | Importer + ender pearl (shapeless) |
| Interface | `IHI` / `CXC` / `IHI`: iron, hopper, circuit, chest; or a Slim Interface on its own |
| Advanced Interface | `GDG` / `AXA` / `GEG`: gold, diamond, Advanced Vault Circuit, Interface, ender pearl; or a Slim Advanced Interface on its own |
| Slim Interface | an Interface on its own |
| Slim Advanced Interface | an Advanced Interface on its own |
| Network Lock | `IGI` / `ITI` / `ICI`: iron, gold, tripwire hook, Cable |
| Magnet, Restock, Pick Block and Universal Cards | see [Wireless terminal expansion cards](#wireless-terminal-expansion-cards) |

## Screenshots

| Vault Chest | Crafting Terminal | Pattern Encoding Terminal |
|---|---|---|
| ![Vault Chest](docs/images/vault_chest.png) | ![Crafting Terminal](docs/images/crafting_terminal.png) | ![Pattern Encoding Terminal with a processing pattern](docs/images/pattern_terminal.png) |

![Cable bus parts and facades](docs/images/cable_bus.png)

## How disk contents are stored

A disk item carries only an ID and a small usage summary. Its contents live in the world's save data, one file per disk (`data/ironvault/disks/<id>.dat`, and `fluid_disks/` for Fluid Disks), so item stacks stay tiny however full a disk is, and an autosave writes only the disks that changed. Worlds from before 0.6.1 kept every disk in one file (`data/ironvault/disks.dat`); the disks move into their own files the first time the world loads. Each disk tier also limits how many item types it holds (as AE2 does), which keeps each file bounded. NeoForge writes the files atomically, so a crash mid-save can't corrupt them. A disk copied in creative shares its contents with the original and is only counted once. Disks only work in the world they were filled in.

## Applied Energistics 2 cells

With Applied Energistics 2 installed (optional; 26.1 or later), Disk Drives and Advanced Disk Drives take AE2's storage cells, item and fluid, and any other mod's cells built on AE2's cell API, such as infinite cells. Put one in as you would a disk: in the drive's window, or by sneak-using it on the drive.

- What's on the cell joins the network, next to the drive's disks. AE2's own rules for the cell still apply: its bytes and types, its partition, and its upgrades (a Void Card, say). A partitioned cell takes the things it lists first, as in an ME Drive.
- The contents stay on the cell. Take it out and it carries them, to another drive or back to an ME Drive. Unlike Iron Vault disks, a cell works in any world.
- An Advanced Disk Drive's filter, priority and Void excess cover its cells too.
- A cell uses 1 FE/t, like a disk.
- The drive's window shows each cell's fill; hover its bar for bytes and types. The drive total counts a cell as 8 items per byte, as AE2 sizes them, and leaves out cells with no fixed size, such as infinite ones.
- A **Disk Workbench** sets an AE2 cell's partition (AE2's own list, so it works in an ME Drive too) and moves contents between AE2 cells and Iron Vault disks in either direction, so a base can move off AE2 cell by cell. AE2's partition is an allow list; its Inverter and Fuzzy Cards, set in AE2's Cell Workbench, still change how it matches.
- Iron Vault disks don't work in AE2's drives; move their contents onto an AE2 cell in a Disk Workbench instead.

## Mekanism chemicals

With Mekanism installed (optional; 10.8 for 26.1 or later), the network stores and moves Mekanism's chemicals alongside items and fluids. Amounts are in buckets and millibuckets, as Mekanism counts them.

- **Chemical Disks** hold them (see the table above). A Disk Drive's filter, priority and Void excess, the Disk Workbench (moving contents, partitions, the IO Port) and an Autocrafter's crafting memory all take chemical disks; an Autocrafter also has a built-in chemical memory as big as its fluid one.
- **Terminals** list chemicals with Mekanism's own icons and colours. Left-click a chemical with a Mekanism tank (any tank item) on the cursor to fill it; right-click anywhere in the grid to empty a tank into the network. A chemical a pattern makes shows as craftable: click it with nothing on the cursor to request it, in millibuckets.
- **Storage Bus, Importer, Exporter:** a Storage Bus on a Mekanism chemical tank makes it network storage; an Importer pulls chemicals out of what it faces and an Exporter pushes listed ones in (Keep works too). Mekanism machines and tanks choose per face what they take and give: set the face your part touches with Mekanism's Configurator.
- **Interfaces** (block and slim) connect to Mekanism's pressurized tubes: what the tubes put in goes to the network, and an entry set to a chemical (click it with a tank holding that chemical, or drag the chemical from JEI) keeps it ready for tubes to take. An Advanced Interface pushes and pulls chemicals for the machine beside it.
- **Filters** list a chemical with a marker (click a filter slot with a tank, or drag it from JEI), a tank holding it, `@mekanism`, or a chemical tag.
- **Processing patterns** take chemicals as inputs and outputs: in processing mode, click a grid slot with a tank (each click adds a bucket; scroll or right-click to change it), or use JEI's "+" on a Mekanism recipe. A Pattern Provider puts the chemicals into the machine with the rest of the batch and collects the chemical results (or takes them when the machine pushes them out). Jobs, the crafting preview, Crafting Status, the Job Requester and Level Emitters all count chemicals.
- Without Mekanism there's no recipe for chemical disks and they're left out of the creative tab; a disk that already holds chemicals keeps them until Mekanism is back.

## Upgrading from 0.8

Worlds load as they are. Clients and servers must both have 0.9.0: its network messages changed.

## Upgrading from 0.7

Worlds load as they are, and patterns encoded before keep working (as crafting or processing patterns, with no faces chosen). Autocrafters keep working for the network's jobs; the new button in their title bar switches one to work on its own.

## Upgrading from 0.5

Worlds load as they are, and nothing needs re-placing. Parts mounted without a cable now join the network only through the block they're mounted on; any such part that was joined through a cable or device beside it gets a cable added to its space the first time it loads, so nothing goes offline. Disks and devices you already have keep working; from now on, the Gold, Diamond and Netherite Storage Chips and the advanced devices take an **Advanced Vault Circuit**, and the Stellar chip a **Stellar Vault Circuit**. Disk Drives now hold 10 disks and store what they did before; the new filter, priority and Void excess settings are on the **Advanced Disk Drive** (a Disk Drive plus diamonds), which holds 20. Network blocks placed before 0.6 don't record who placed them. A Network Lock still covers them like any other block, but nobody counts as their owner: their builder can't break them past someone else's lock, and they don't stop a lock going onto their network. Existing patterns don't allow substitutes; re-encode a crafting pattern to turn them on.

## Upgrading from 0.4

Worlds load as they are, and patterns and running jobs carry on. Ferrite Ore only appears in chunks generated after you update. Advanced Wireless Hubs and Clients start keeping their chunks loaded as soon as the world loads. Three recipes changed: **Cable** is now a Ferrite Ingot between two copper ingots (makes 8) and needs no redstone, so early Vault Chests can be linked; the **Vault Chest** takes two Cables beside its chip (`PGP` / `CDC` / `PPP`); and the **Vault Circuit** takes a Ferrite Ingot where it took gold. Results of a job now reach storage as each one is made instead of all at the end. The **Advanced Autocrafter** is now an Autocrafter plus an **Autocrafter Upgrade Kit** (the kit takes what the old recipe did, less one Autocrafter, plus a circuit); Advanced Autocrafters already placed keep everything and gain the upgrade column.

## Upgrading from 0.3

Worlds load as they are. Patterns encoded in 0.3 keep working. The Crafting Terminal no longer has an Encode button: encode new patterns in a **Pattern Encoding Terminal** (Terminal + Blank Pattern + circuit). Two recipes changed: Facades are four Cables around a block (makes 4), and the Vault Chest is `PGP` / `PDP` / `PPP`.

## Upgrading from 0.2

Importers, Exporters and Chest Links are now cable bus parts instead of full blocks. Any you placed in 0.2 disappear when you load a 0.3 world, so re-place them as parts. Existing cables load fine and become cable buses.

## Building

Requires **JDK 25**.

```bash
./gradlew build
```

The mod jar is written to `build/libs/`. Useful tasks:

- `./gradlew runClient`: launch a development client (JEI included; add `-PwithJade` for Jade, `-PwithRei` to swap JEI for REI, `-PwithMysticalAgriculture` for Mystical Agriculture, `-PwithAe2` for Applied Energistics 2, `-PwithCurios` for Curios, `-PwithIronJetpacks` for Iron Jetpacks, or `-PwithMekanism` for Mekanism)
- `./gradlew runGameTestServer`: run the automated in-world tests (`src/main/java/dev/ironvault/gametest`); add `-PwithAe2` to also run the AE2 tests, or `-PwithCurios` for the Curios test (with Curios, the tests that use mock server players fail: Curios can't sync their slots)
- `python3 tools/gen_assets.py`: regenerate textures, models, recipes, loot tables, advancements and the English lang file (needs Pillow)

## How it works (for contributors)

- `network/`: a network is found by flood-filling from any block that implements `NetworkBlock`, and across wireless links: a block entity that implements `NetworkLink` (a Wireless Hub or Client) reports the blocks it is joined to, in any level, so one network can span dimensions. Results are cached per level and cleared whenever a network block is placed or removed or a link changes. Storage is gathered fresh on each operation. Each network charges its total upkeep to its Power Cells once per tick (`StorageNetwork.updatePower`). Whether a network was running is kept on its Power Cells, so a rebuilt network carries on (or keeps waiting to restart) as before.
- `bus/`: the cable bus block entity holds the core, parts and facades. `CableBusModel` (client) draws them from model data, and facades are clipped from the covered block's own model.
- `crafting/`: patterns (items and fluids alike: plans, jobs and memory are keyed by NeoForge `Resource`, see `Resources`), the `CraftingPlan` (a depth-first pass picks one pattern per item, then demand is pushed through the items in topological order, so each item becomes one step), the Autocrafter's `CraftingMemory` (its built-in inventory plus its disks), persistent `CraftingJob`s, the Autocrafter, the Pattern Provider (its `PatternProviderLogic` is shared with the slim cable part, and picks the machine faces it pushes into and pulls from) and the encoder state kept by Pattern Encoding Terminals. A processing step pushes inputs through a provider and records what it awaits; `StorageNetwork.insert` and `insertFluid` hand awaited items and fluid to the job before storage. `CraftingJob.tick` runs the current step and, on an Advanced Autocrafter, later steps whose ingredients are already in hand (steps that make an item always come before the steps that use it, so this can't deadlock). The encoder grid holds fluids as a hidden marker item (`GhostFluid`).
- `storage/`: disk contents in world saved data, keyed by a UUID on the disk item.
- `menu/` and `packet/`: the Terminal grid isn't made of real slots. The server sends what changed (`GridSync`: the first load in pieces, then only items whose amounts changed), and the client sends click and craft-request actions back. `TerminalKind` maps each terminal to its menu; a Universal Terminal remembers its tab and reopens as another kind's menu when a tab is clicked (`TerminalHost.switchTab`). The Crafting Status menu sends its job list when it changes, and the Pattern Access menu holds real slots for every holder, showing a few rows at a time.
- `power/`: Power Cell, generators and the FE helpers.
- `wireless/`: the Wireless Hub (its list of clients, in the order they linked, and its upgrades) and Client (the hub it links to). A link is live while both ends are loaded, the hub lists the client within its places, and they're in the same dimension and in range, or both advanced. `WirelessChunkLoader` holds an advanced device's chunks with a NeoForge `TicketController` owned by the block's position; the device saves which chunks it holds, and a validation callback drops tickets whose owner is gone when the world loads.
- `compat/mysticalagriculture/`: the Ferrite crop, registered through Mystical Agriculture's plugin API (`@MysticalAgriculturePlugin`). It is only loaded when that mod is installed; the essence recipe has a `neoforge:mod_loaded` condition.
- `compat/jei/`, `compat/rei/`, `compat/jade/`: optional plugins, each loaded only when its mod is installed. JEI and REI share `compat/RecipeTransfer` (filling a terminal grid from a recipe) and `client/GhostTargets` (where a dragged item can be dropped), so the two behave the same.
- `workbench/`: the Disk Workbench. A disk's own filter is a data component on the item (`storage/DiskFilter`), applied by `InventoryStorage`; `ResourceStorage.prefers` lets a disk whose allow list names an item (or a partitioned AE2 cell) take it before other storage. Moving contents goes through `DiskMedia`, a storage view of an Iron Vault disk or a mounted AE2 cell.
- `compat/ForeignCells` and `compat/ae2/`: other mods' storage cells in Disk Drives, through AE2's cell API (`StorageCells`), so addon cells work too. AE2's classes are only touched when AE2 is installed. A drive mounts each cell once (`storage/MountedCell`) and writes its changes back onto the item a second after they happen, and whenever the cell leaves the slot or the drive is saved or broken.

## Not in this version

EMI integration (EMI has no official build for this Minecraft version; EMI loads JEI plugins, so Iron Vault's JEI support should work there).

## License

MIT. See [LICENSE](LICENSE).
