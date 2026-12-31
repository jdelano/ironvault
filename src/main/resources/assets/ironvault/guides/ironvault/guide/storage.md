---
navigation:
  title: Storage
  icon: ironvault:disk_drive
  parent: index.md
  position: 40
item_ids:
  - ironvault:disk_drive
  - ironvault:advanced_disk_drive
  - ironvault:disk_workbench
  - ironvault:iron_storage_disk
  - ironvault:gold_storage_disk
  - ironvault:diamond_storage_disk
  - ironvault:netherite_storage_disk
  - ironvault:stellar_storage_disk
  - ironvault:galactic_storage_disk
  - ironvault:cosmic_storage_disk
  - ironvault:quantum_storage_disk
  - ironvault:singularity_storage_disk
  - ironvault:copper_fluid_disk
  - ironvault:copper_energy_disk
  - ironvault:infinite_cobblestone_disk
  - ironvault:infinite_water_disk
---

# Storage

<Row>
  <ItemImage id="ironvault:disk_drive" scale="2" />
  <ItemImage id="ironvault:advanced_disk_drive" scale="2" />
  <ItemImage id="ironvault:disk_workbench" scale="2" />
</Row>

## Disks

**Storage Disks** hold items: Copper 1,024 items of 32 types, Iron 4,096, Gold 16,384, Diamond 65,536,
Netherite 262,144, Stellar 1,048,576, Galactic 4,194,304, Cosmic 16,777,216, Quantum 67,108,864 and Singularity 268,435,456 (up to 8,192 types). **Fluid Disks** hold a
bucket for each item the same chip would, **FE Disks** store power ([Power](power.md)), and with Mekanism installed
**Chemical Disks** hold its chemicals ([Mekanism chemicals](chemicals.md)).

A disk is a Disk Housing plus a Storage Chip. Sneak-use a disk on a drive, Vault Chest or Autocrafter to put it in;
sneak-use an empty disk in the air to get both parts back. What a disk holds stays on it, wherever it goes.

## Infinite Disks

An **Infinite Cobblestone Disk** or **Infinite Water Disk** in a Disk Drive never runs out: terminals show ∞, and jobs
take as much as they need. Cobblestone or water put away goes into the disk, so it never fills your other disks, and
what's taken comes from your other storage first. They go only in Disk Drives.

<Row>
  <RecipeFor id="ironvault:infinite_cobblestone_disk" />
  <RecipeFor id="ironvault:infinite_water_disk" />
</Row>

## Disk Drives

A **Disk Drive** holds 10 disks and shows each one's fill on its front. The **Advanced Disk Drive** holds 20 and has
settings: a [filter](network.md#filters), a **priority** (higher fills first) and **Void excess** for farms that
overflow. With Applied Energistics 2 installed, drives take AE2 storage cells too. A broken drive keeps its disks inside,
like a shulker box, and has them back when placed again; an Advanced Disk Drive keeps its settings too.

## Disk Workbench

The **Disk Workbench** sets up one disk at a time:

- **A disk's own filter** (18 items or fluids plus tags and mods, allow or block) goes with the disk into any drive.
  **From contents** lists what it holds.
- **Moving contents:** put a second disk in the slot beside it and press the arrow to move everything that fits.
- **IO Port:** joined to a network by a cable, the switch in its title bar makes it an IO Port. *Empty into network*
  empties the disk in its top slot into the network; *Fill from network* fills it with whatever its filter lets in.
  A finished disk moves to the second slot. Pipes can put disks in the top slot and take finished ones out of the
  second.

<RecipeFor id="ironvault:disk_workbench" />
