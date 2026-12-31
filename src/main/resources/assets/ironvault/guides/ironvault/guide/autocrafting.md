---
navigation:
  title: Autocrafting
  icon: ironvault:autocrafter
  parent: index.md
  position: 60
item_ids:
  - ironvault:autocrafter
  - ironvault:advanced_autocrafter
  - ironvault:autocrafter_upgrade_kit
  - ironvault:blank_pattern
  - ironvault:encoded_pattern
  - ironvault:pattern_editor
  - ironvault:pattern_provider
  - ironvault:advanced_pattern_provider
  - ironvault:slim_pattern_provider
  - ironvault:job_requester
  - ironvault:interface
  - ironvault:advanced_interface
  - ironvault:slim_interface
---

# Autocrafting

<Row>
  <ItemImage id="ironvault:autocrafter" scale="2" />
  <ItemImage id="ironvault:pattern_provider" scale="2" />
  <ItemImage id="ironvault:job_requester" scale="2" />
</Row>

1. Craft **Blank Patterns** and a **Pattern Encoding Terminal**. Set up a recipe in its grid (click items in, drag them
   from JEI, or press JEI's "+") and press ✓. Nothing is used up but the blank.
2. Put crafting, stonecutting and smithing patterns in an **Autocrafter**. Put **processing** patterns (furnaces and
   other machines) in a **Pattern Provider** against the machine.
3. In any Terminal the item now shows as craftable: click it, pick an amount and press **Start**. **Preview** lists the
   whole job; its **Tree** button shows what each crafted thing is made from, with big jobs folded down.
4. A fluid or chemical a processing pattern makes shows as craftable as well ("Craft" when none is stored). Click it
   with an empty cursor and ask for an amount in millibuckets.

## Encoding

- **Modes:** Crafting, Processing (inputs and outputs with amounts, fluids too), Stonecutting and Smithing.
- **Pattern trees:** the tree button encodes the pattern in the grid *and* every part it needs that has no pattern
  yet, after a list where you pick what to include. Raw materials (ingots, logs, ores) are left out unless you tick
  them.
- **Encode and upload:** with the upload switch on, a new pattern goes straight into an Autocrafter (crafting) or a
  Pattern Provider beside its machine (processing; JEI's "+" says which machine, or you pick from a list). The tree
  uploads its patterns too, and what doesn't fit goes to your inventory.
- **Faces:** in Processing mode, pick which face of the machine each input goes into; an **Advanced Pattern Provider**
  follows it.
- **Substitutes:** lets a crafting pattern use other items its recipe accepts (birch planks for oak).
- **×2 and ÷2:** in Processing mode, the buttons beside the arrow multiply or divide every amount in the grid (Shift:
  ×3 and ÷3).

## Pattern Editor

<ItemImage id="ironvault:pattern_editor" scale="2" />

Use the **Pattern Editor** in the air and put up to 27 encoded patterns in its window (closing it gives them back):

- **Multiply** or **Divide** every amount in the processing patterns by the factor beside the buttons. A pattern stays
  as it was if an amount would pass 99 items or 99 buckets, or wouldn't divide evenly.
- **Replace** one ingredient with another in all of them, in the same amounts: click the left slot with what to replace
  and the right slot with what takes its place (a bucket or tank sets its fluid or chemical). Crafting patterns change
  only if a recipe takes the new ingredients, and then make that recipe's result (oak planks to birch planks turns
  oak slabs into birch slabs).
- Patterns left as they were are marked red, and the line under the buttons says why.

## Autocrafters

An Autocrafter holds 9 patterns and runs jobs; spare Autocrafters share the work. It keeps a job's intermediate items
in its **crafting memory** (512 items built in; empty disks in its slots add more). The **Advanced Autocrafter** is
four times as fast, works on 4 steps at once, has 8,192 items of memory and takes Stack Upgrades (up to 45 patterns).
Each Speed Upgrade makes it 8 times as fast: with all four, a job is as good as instant. A regular Autocrafter takes 2
Speed Upgrades. An **Autocrafter Upgrade Kit** turns one into an Advanced Autocrafter where it stands.

The switch in an Autocrafter's title bar lets it [work on its own](standalone.md) instead.

## Other machines

A **Pattern Provider** pushes a batch into the machine beside it and takes the results back; tick **Blocking** so two
recipes never mix. The **Advanced Pattern Provider** holds up to 45 patterns and follows faces. A broken provider keeps
its patterns, cards and settings, and they go with it into its slim form or an Advanced Pattern Provider.

An **Interface** is where pipes meet the network: what they put in goes to storage, and its entries keep items ready for
them to take. With an **Autocrafting Card**, any Interface has the Autocrafters craft what an entry keeps ready when the
network runs out. The **Advanced Interface** can also push into and pull from the machine beside it.

A **Job Requester** keeps items in stock by asking for jobs itself: what to keep, a batch size, a most to keep, and a
safety stock for its ingredients.
