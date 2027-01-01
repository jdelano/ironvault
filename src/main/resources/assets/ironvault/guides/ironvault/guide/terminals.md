---
navigation:
  title: Terminals
  icon: ironvault:terminal
  parent: index.md
  position: 50
item_ids:
  - ironvault:terminal
  - ironvault:crafting_terminal
  - ironvault:pattern_terminal
  - ironvault:crafting_status_terminal
  - ironvault:pattern_access_terminal
  - ironvault:universal_terminal
---

# Terminals

<Row>
  <ItemImage id="ironvault:terminal" scale="2" />
  <ItemImage id="ironvault:crafting_terminal" scale="2" />
  <ItemImage id="ironvault:pattern_terminal" scale="2" />
</Row>

- **Terminal:** everything on the network in one grid. Left-click takes a stack, right-click half, shift-click to your
  inventory; click with an item (or shift-click in your inventory) to store it.
- **Crafting Terminal:** adds a 3×3 grid that refills from storage, so one shift-click crafts as many as you can make.
  JEI's and REI's "+" fill it.
- **Pattern Encoding Terminal:** writes [patterns](autocrafting.md) on Blank Patterns.
- **Pattern Access Terminal:** the pattern slots of every Autocrafter and Pattern Provider, so you can swap patterns
  without walking to them. Search by what a pattern makes or uses; click a machine's name to outline it in the world.
- **Crafting Status Terminal:** every crafting job, what it's doing and what it's waiting for.
- **Universal Terminal:** the crafting, encoding, access and status terminals in one, with tabs.

## Searching

Type a name, `@modid` for a mod's items, `#tag` for a tag (`#logs`, `#c:ingots`) or `~text` for what an item's tooltip
says (`~sharpness` finds swords and books with Sharpness). Double quotes keep words together: `~"sharpness v"`.

## Wireless

<ItemImage id="ironvault:wireless_terminal" scale="2" float="left" />

Sneak-use a **Wireless Terminal** on any network block to link it, then use it within range of a **Wireless Antenna**
on that network (64 blocks, more with Range Upgrades; a Dimensional Upgrade removes the limit). Its card slots take
the [wireless cards](upgrades.md): Magnet, Restock, Auto-stock, Pick Block, Charging and Universal. There are wireless versions of
every terminal, and a key you can bind to open yours.
