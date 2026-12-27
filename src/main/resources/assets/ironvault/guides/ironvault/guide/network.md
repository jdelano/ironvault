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
- **Importer:** pulls items (and fluids from a tank) from what it faces into the network.
- **Exporter:** pushes what its filter allows into what it faces. **Keep** tops a target up to an amount; **Craft if
  missing** asks the Autocrafters when storage has none.
- **Level Emitter:** a redstone signal by how much of an item or fluid the network holds.
- **Block Breaker / Block Placer:** break the block in front with a tool from its slot, or place one from the network.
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

## Filters

Storage Buses, Importers, Exporters and Disk Drives have 9 filter slots (click with an item; a bucket lists its fluid)
and a **Tags** field: `#namespace:path` for a tag (`#minecraft:logs`, `#c:ingots`) and `@modid` for a whole mod.
**Allow** passes only what's listed, **Block** everything else. A slot matches any version of its item (damaged,
enchanted); the Disk Drive and Advanced Interface have an **Exact** option.
