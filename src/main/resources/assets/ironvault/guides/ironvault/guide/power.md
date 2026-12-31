---
navigation:
  title: Power
  icon: ironvault:power_cell
  parent: index.md
  position: 20
item_ids:
  - ironvault:power_cell
  - ironvault:creative_power_cell
  - ironvault:solar_panel
  - ironvault:coal_generator
  - ironvault:potato_battery
  - ironvault:energy_card
---

# Power

<Row>
  <ItemImage id="ironvault:power_cell" scale="2" />
  <ItemImage id="ironvault:solar_panel" scale="2" />
  <ItemImage id="ironvault:coal_generator" scale="2" />
  <ItemImage id="ironvault:potato_battery" scale="2" />
</Row>

A network pays **upkeep** in FE every tick: a little for each device (a Terminal 1 FE/t, a Disk Drive 1 plus 1 per disk,
an Autocrafter 2, or 4 while crafting). Cables, Power Cells and Vault Chests cost nothing, so a lone Vault Chest runs free.

- **Power Cell:** stores 100,000 FE and takes FE from any side, any mod's, as fast as it comes. Right-click it for its
  charge and the network's upkeep.
- **Solar Panel:** 8 FE/t in daylight under open sky (half in rain).
- **Coal Generator:** 20 FE/t from any furnace fuel; hoppers can feed it.
- **Potato Battery:** a potato with a copper and an iron nugget in it: 2 FE/t, day and night, forever.
- **Generators on a cable** push their FE into the cable, which charges the network's Power Cells. Other mods' power
  cables meet Iron Vault cables arm to arm.

Out of power, the network goes offline (terminals say so, buses stop) but nothing is lost; it starts again once its
cells hold a second's worth of upkeep.

## FE Disks and the FE Card

**FE Disks** go in a Disk Drive and store FE for machines (Copper 1M up to Singularity 262G). FE coming in fills the Power
Cells first, then the disks; upkeep is paid from the cells first, then the disks.

An **FE Card** in a Pattern Provider or Interface pushes FE from the disks into the machines it's attached to, with a
priority (-99 to 99) for when the disks run low. In an Interface facing a
[standalone Autocrafter](standalone.md), it powers the Autocrafter and the network behind it.

<RecipeFor id="ironvault:power_cell" />
