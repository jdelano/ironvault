---
navigation:
  title: Cables and parts
  icon: ironvault:cable
  parent: index.md
  position: 30
item_ids:
  - ironvault:cable
  - ironvault:chest_link
  - ironvault:storage_bus
  - ironvault:importer
  - ironvault:exporter
  - ironvault:level_emitter
  - ironvault:block_breaker
  - ironvault:block_placer
  - ironvault:facade
  - ironvault:ferrite_bead
  - ironvault:network_visualizer
---

# Cables and parts

<ItemImage id="ironvault:cable" scale="2" float="left" />

Touching network blocks form one network: there are no channels and no device limits. **Cable** joins them up, and
each cable is a *cable bus*: a core plus one part and one facade on each side.

Use a part on the side of a cable to mount it there, or **sneak-use it on the face of a block** to mount it in the space
in front with no cable. Break the bus and only the piece you're looking at comes off. Right-click a part with an empty
hand for its window.

## Parts

- **Chest Link:** adds the inventory it faces to the network.
- **Storage Bus:** a Chest Link with a [filter](network.md#filters), a priority and an access mode; on a tank it stores fluids.
  Its **Limit** keeps at most that many of each item in what it faces (buckets for fluids and chemicals); the rest goes
  to other storage.
- **Importer:** pulls items (and fluids from a tank) from what it faces into the network.
- **Exporter:** pushes what its filter allows into what it faces. **Keep** tops a target up to an amount; **Craft if
  missing** asks the Autocrafters when storage has none.
- **Storage Monitor:** a screen showing one item or fluid and how much the network holds. Use it with an item to show
  it, empty-handed to clear it; sneak-use it empty-handed to lock it. The **Conversion Monitor** also puts the item in
  (use it with the item; again at once for every one you carry) and takes a stack out (empty-handed).
- **Level Emitter:** a redstone signal by one item, fluid or chemical. Modes: *on at least* or *on below* an amount;
  *latched*, on once the network holds less than one amount and until it holds a second (a farm fills up, then stops);
  *while crafting*, while a job is making it; and *to craft*, which makes it craftable: a job that needs it turns the
  signal on (to run a farm or machine) until enough has come into the network.
- **Block Breaker / Block Placer:** break the block in front with a tool from its slot, or place one from the network.
- **Vacuum:** pulls dropped items near the block in front of it into the network (a mob farm's drops), up to 8 blocks
  from that block. List items to take only those, or all but those.
- **Slim Interface, Slim Pattern Provider** and every **Terminal** mount on cables as thin plates too.

## Facades and Ferrite Beads

<Row>
  <ItemImage id="ironvault:facade" scale="2" />
  <ItemImage id="ironvault:ferrite_bead" scale="2" />
</Row>

A **Facade** covers a cable's side with any full block's look; a part on that side shows through, framed by it.

A **Ferrite Bead** keeps a cable from joining the cable or device on one side, so two networks can run side by side, or
a cable can pass a device without taking it in. Click it onto the cable's arm that runs into the block (or sneak-use it
on that block's face beside the cable). Like a real ferrite bead it stops the signal but lets power through: each
network's upkeep can come from the other's Power Cells and FE Disks.

<RecipeFor id="ironvault:ferrite_bead" />

## Network Visualizer

<ItemImage id="ironvault:network_visualizer" scale="2" float="left" />

The **Network Visualizer** shows a network laid over the world, through walls, so you can find a cable buried in the
floor or a device you've hidden. Right-click any cable or device with it to pick that network, then hold it:

- its **cables** are cyan lines, along the sides each one joins (a cable that stops short shows where the network breaks);
- its **devices** are boxes coloured by what they do: blue storage, orange crafting, white terminals, purple Interfaces,
  yellow power, green wireless;
- **cable parts** are small boxes on their side of the cable: teal Importers, Exporters, Breakers and Placers, blue
  Storage Buses, and a red one for a **Ferrite Bead**;
- a basic **Wireless Hub**'s reach is a green ring, and each **wireless link** is an arrow from hub to client: green when
  connected, yellow when the hub has no place free for it, red when it's out of range (with how far), grey when it isn't
  loaded. A client in another dimension is named over the end that's here.

Over your hotbar it counts the whole network's devices, cables, parts and links. It shows blocks within 64 of you, and
only networks you may use. Sneak-use it in the air to stop.

<RecipeFor id="ironvault:network_visualizer" />

## Filters

Storage Buses, Importers, Exporters and Disk Drives have 9 filter slots (click with an item; a bucket lists its fluid)
and a **Tags** field: `#namespace:path` for a tag (`#minecraft:logs`, `#c:ingots`) and `@modid` for a whole mod.
**Allow** passes only what's listed, **Block** everything else. A slot matches any version of its item (damaged,
enchanted); the Disk Drive and Advanced Interface have an **Exact** option.
