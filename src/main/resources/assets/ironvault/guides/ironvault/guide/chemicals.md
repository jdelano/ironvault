---
navigation:
  title: Mekanism chemicals
  icon: ironvault:iron_chemical_disk
  parent: index.md
  position: 45
item_ids:
  - ironvault:chemical_disk_housing
  - ironvault:copper_chemical_disk
  - ironvault:iron_chemical_disk
  - ironvault:gold_chemical_disk
  - ironvault:diamond_chemical_disk
  - ironvault:netherite_chemical_disk
  - ironvault:stellar_chemical_disk
  - ironvault:galactic_chemical_disk
  - ironvault:cosmic_chemical_disk
  - ironvault:quantum_chemical_disk
  - ironvault:singularity_chemical_disk
---

# Mekanism chemicals

<Row>
  <ItemImage id="ironvault:chemical_disk_housing" scale="2" />
  <ItemImage id="ironvault:iron_chemical_disk" scale="2" />
</Row>

With Mekanism installed, the network stores and moves Mekanism's chemicals (gases, infusion types, pigments and
slurries) alongside items and fluids. Amounts are in buckets, as Mekanism counts them.

## Chemical Disks

A **Chemical Disk Housing** is copper around Mekanism's HDPE Sheets and a glass pane (copper, sheet, copper; sheet,
pane, sheet; three copper). Add any Storage Chip for a **Chemical Disk**, which holds as many buckets as a Fluid Disk
of its tier. It goes in a Disk Drive or Vault Chest like any disk, and the Disk Workbench moves and partitions it.
Autocrafters keep chemicals they make between steps in their built-in chemical memory, or on a chemical disk.

## Terminals

Chemicals show in a terminal with Mekanism's own icons. With a Mekanism tank on the cursor, left-click a chemical to
fill the tank, or right-click anywhere in the grid to empty the tank into the network. A chemical a pattern makes is
marked craftable: click it with an empty cursor to request some, in millibuckets.

## Buses and Interfaces

A **Storage Bus** on a Mekanism chemical tank makes the tank network storage. An **Importer** pulls chemicals out of
what it faces; an **Exporter** pushes the chemicals its filter lists. Mekanism's machines and tanks decide face by face
what they take and give: set the face your part touches with Mekanism's Configurator.

An **Interface** connects to Mekanism's pressurized tubes. What the tubes put in goes to the network, and an entry set
to a chemical keeps it ready for them. To set an entry or a filter slot to a chemical, click it with a tank holding
that chemical, or drag the chemical from JEI.

## Patterns

In a processing pattern, click a grid slot with a tank to add a bucket of its chemical (scroll or right-click to change
the amount), or use JEI's "+" on a Mekanism recipe. A Pattern Provider puts the chemicals into the machine with the
rest of the batch, and collects the chemicals it makes. See [Autocrafting](autocrafting.md).

A Mekanism machine sends each output to the sides its side configuration says, and most machines let you put any
output on any side (the Isotopic Centrifuge sends nothing out its top). So place the Pattern Provider wherever suits you,
then set the side it touches to the output your pattern expects, in the machine's side configuration or with Mekanism's
Configurator. Mind the defaults: out of the box an Electrolytic Separator sends hydrogen out its left and oxygen out its
right, as you face its front. Leave out of the pattern any output that won't come back to the provider: dump it, or pipe
it away. Inputs follow the side configuration too: the Metallurgic Infuser's Extra input works once the machine allows
Extra input. With an **FE Card** in it, the provider powers the machine as well.

To keep a chemical in stock, set a [Job Requester](autocrafting.md) job to it: drag it from JEI.
