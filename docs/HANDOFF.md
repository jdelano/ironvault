# Handoff notes (for continuing in a new Claude Code session)

`main` is release 0.8.0 (tag `v0.8.0`; jars for every release are on the `downloads` branch). `v0.6-wip` carries
0.9.0 work on top of it (`docs/releases/0.9.0.md`):
- Fluids and chemicals requested from a terminal: craftables are any `Resource` (`GridSync`, `GridContentsPayload`
  with `Resources.STREAM_CODEC`, `GridMenu.getClientCraftables`); `GridScreen.rebuildView` adds craftable fluids and
  chemicals with amount 0 and marks them; a click with an empty cursor opens `CraftAmountScreen` for them (mB, unit
  1,000, `GridMenu.maxRequest`: 100,000 items or 100,000,000 mB). `CraftRequestPayload` / `CraftPlanPayload` carry a
  `Resource`. `GridMenu.request` returns a `CraftOutcome` (used by `handleCraftRequest` and the game test
  `terminal_requests_fluids_and_chemicals` in `Tests09`). Payload registrar version is "7".
- Pattern tools: `PatternEncoder.scale/canScale` (processing; 99 items / `GhostFluid.MAX_AMOUNT` mB per slot) and
  `replace` (same kind only, `sameGhost`: item with its data, fluid, chemical), shared by the encoder's ×2/÷2 buttons
  (`PatternTerminalMenu.BUTTON_TIMES_2..DIVIDE_3`, Shift for 3) and `crafting/PatternTools`, which loads a pattern into a
  throwaway encoder, changes it, `refresh`es (recipe result) and encodes again. `item/PatternEditorItem` opens
  `menu/PatternEditorMenu` (27 temporary pattern slots given back in `removed`, two ghost slots, factor and results as
  data slots, unchanged slots as a bit mask) / `client/PatternEditorScreen`. Test `pattern_tools` in `Tests09`.
- Level Emitter modes (`LevelEmitterPart.MODE_*`, saved as "mode"; old saves' "below" still read; "until" for latched).
  To craft: `craftPattern()` is a processing pattern with no inputs (the planner now allows that for processing
  patterns only); `StorageNetwork.patternsNow` adds emitters' patterns last (`craftingEmitters()`); a job hands the whole
  step to `StorageNetwork.emitToCraft` (in `CraftingJob.attemptMany`, before the one-at-a-time path), records the
  emitter's position as its machine and awaits the output, which `creditJobs` gives it as it enters the network. The
  emitter is on while a job lists it as a machine for its pattern; `MachineStatus.inspect` shows it with its own icon.
  While crafting: the running job of each Autocrafter has unfinished steps making it, or awaits it. Tests
  `level_emitter_latched`, `level_emitter_crafting_modes` in `Tests09`.

What 0.8.0 (with 0.7.1, never released, folded in) added:
- Charging Card (`UpgradeItem.Type.CHARGING`, `WirelessCards.charge`: every 10 ticks, FE from `network.energyDisks()`
  into each inventory item's `Capabilities.Energy.ITEM`; `testItemEnergy` stands in for an FE item in game tests).
- Advanced Pattern Provider block and slim part (`PatternProviderLogic(host, advanced)`: 45 slots, a row of 9 open plus
  one per Stack Upgrade in `upgrades()` (`unlockedPatterns`), `insertByFace` follows `PatternData.faces()`; the menu reads
  its slot count from the open buffer; window 220 wide, 5 rows of 9, panel = 4 Stack slots then the FE Card).
- `PatternData.kind()` (CRAFTING, STONECUTTING, SMITHING) and `faces()` (a `Direction` ordinal per input or `AUTO`),
  both optional in the codec. `PatternRecipes.craft` runs any kind; `findRecipe` stays crafting-only. `PatternData.seed()`:
  a pattern that makes more of an item it takes (template copy) is planned with a seed from storage
  (`CraftingPlan.visit`/`distribute`; the current step tops up from storage, so a target's copies still work).
- `PatternEncoder.Mode` (CRAFTING, PROCESSING, STONECUTTING, SMITHING; saved as "mode", old "processing" still read),
  per-input faces and editing, stonecutter result choice (`stoneChoice`, `wantStoneResult`). The menu's data slots: mode
  bits, nine faces, stone choice/count. JEI/REI "+" for stonecutter and smithing (`RecipeTransfer.patternSingle`,
  `PatternTransferPayload.mode`). The encoder's four mode buttons sit 2x2 (12 px) left of the grid; `GRID_X` 28,
  `ARROW_X` 85, `OUT_X` 116.
- Pattern trees: `crafting/PatternTree` (recipe index per RecipeManager, rows with `Status`, `Choice` overrides, raw tag
  `ironvault:tree_raw_materials`, `convertsBack` skips round trips), `PatternTerminalMenu.tree`, `PatternTreeRequestPayload`
  / `PatternTreePayload`, `client/PatternTreeScreen`. Payload registrar version was "6" in 0.8.0.
- Standalone Autocrafters: 9 input, 6 output and 6 Keep slots (both grids 2x3) (player-only, used only for ingredients the recipe gives
  back, returned there); per-input-slot reservations (`reserve`, saved as "standalone_reserved", synced in
  `AutocrafterMemoryPayload.State.reserved`; `RESERVE_BUTTONS` + slot from the screen's padlock mode). Switched by `AutocrafterBlockEntity.setStandalone` (saved "standalone_mode"; not while `busy()`; disks and built-in memory
  come out going Standalone, `StandaloneCrafter.takeAll` coming back); `StorageNetwork.autocrafters()` leaves standalone
  ones out, so they get no jobs and their patterns aren't the network's. Standalone, `AutocrafterBlock.joinsOn` refuses a side
  with an Interface facing it (`interfaceFacing`: Interface block or `InterfacePart`), so the Interface ends its network.
  It's a `StorageProvider` (`StandaloneCrafter.storage()`: insert-only, `Integer.MAX_VALUE` priority, prefers what it
  accepts; plus `passThrough` at `Integer.MIN_VALUE`: what no pattern uses goes into the junction Interfaces). `standaloneTick` builds `Junction`s (facing Interfaces on a powered network that doesn't contain it), draws FE
  through those with an FE Card (`StorageNetwork.drawEnergyAcross`: disks, cells, then standalone crafters' spare), shares
  FE with standalone crafters on its own network (`shareEnergy`, half the difference), then pushes output into the
  junctions' item capability and into its own network (`insertExcept`, skipping its own storage). `updatePower` uses
  standalone crafters' FE last for upkeep. Per-pattern loop bits `loopPatterns` ("standalone_loops"), `LOOP_BUTTONS`,
  synced in `State.loops`, shown as checkboxes in the pattern slots' corners (`AutocrafterScreen.checkbox`/`onCheckbox`);
  `StandaloneCrafter.Entry(pattern, loop)` and `addToInput` (follows `mayInsert`; a result no pattern uses goes to the
  output anyway). Window: `PATTERN_Y` 28 under a "Patterns" label, heights 176/212; segmented FE bar
  (`extractEnergyBar`). `StandaloneCrafter` (9 input, 6 output; any free slot takes what a pattern uses, by hand, pipes or network alike (`mayInsert`, `ingredients()`); reservations are the only guard against crowding; reused items go back to the input). It crafts
  with its own FE (`standaloneEnergy`, Energy capability, 4,000/32,000 FE; FE Disks then Power Cells top it up via
  `StorageNetwork.drawEnergy`, which leaves the cells a second of upkeep), `STANDALONE_CRAFT_FE` = 40 a craft, so speed follows power; no upkeep then.
  Data slots 8 (standalone, starved, busy) and 9-10 (FE in two halves).
  `isHelping` had a Long.MIN_VALUE overflow (every idle Autocrafter counted as helping, paying crafting upkeep); fixed.
- Ferrite Bead (`FerriteBeadPart`, `PartType.FERRITE_BEAD`): `CableBusBlock.joinsOn` is false on its side;
  `NetworkManager.get` records network blocks across a bead (`CableBusBlock.beadBetween`, either side's bus) as
  `StorageNetwork.Link`s; `powerPartners()` follows them; `updatePower` pays its own upkeep from its own cells and FE disks,
  then the partners' cells and disks, then standalone crafters (own and partners'). `PartItem.armTarget`: a bead clicked
  on a cable arm goes on that arm's side.
- Speed: `craftsPerOperation(advanced, speed)`: regular 2 x (1 + speed), up to 2 cards in its own 2-slot panel
  (`REGULAR_UPGRADE_SLOTS`, Speed only); Advanced 8 x 8^speed (32,768 an operation with 4). `CraftingJob.attemptMany`
  does a plain pattern's crafts in bulk (one recipe lookup, `consume`/`keep` x n); processing and substitute patterns go
  one at a time. `StandaloneCrafter.recipeCache` reuses a pattern's recipe result while the grid is the same.
- Disk Workbench IO Port: the block is a `NetworkEntityBlock` now; `DiskWorkbenchBlockEntity.IoMode` (MOVE/EMPTY/FILL,
  saved "io_mode"), `serverTick` every 4 ticks (`emptyInto`/`fillFrom` through `DiskMedia`, 16,384 items and 256 B),
  finished disks to the TARGET slot; `pipes()` item capability (insert to DISK, extract from TARGET, IO modes only);
  menu `BUTTON_IO`, data slots for mode and status.
- Crafting preview tree: `PlanTree.build(plan, target, amount)` walks the plan's steps (one per output) from the request,
  ingredients per usage = pattern ingredients x crafts needed there; kinds CRAFTED/STORAGE/MISSING/SHOWN_ABOVE/CUT,
  pruned at 24 levels / 1,000 nodes, a crafted item shown once. Sent flattened with depths in `CraftPlanPayload.tree`;
  `CraftPreviewScreen` folds branches (`open`, `refreshShown`), List/Tree toggle remembered in a static.
- Performance (see docs/PERFORMANCE.md): `StorageNetwork` keeps its storage lists (unmodifiable) until
  `storagesChanged()`, each with a `ContentIndex`: totals, holders per resource, variants by base, and a journal of
  changed kinds for terminals (`itemSyncPoint`/`itemChangesSince`, used by `GridMenu`/`GridSync`). Disks report
  changes through `ResourceInventory.Watcher`; other storages are polled every `ContentIndex.POLL_TICKS` (5), and
  the network's own moves through them are applied at once (`movedThrough`, unless `holdsWhatItTakes()` is false).
  `ResourceStorage.mayPreferUnheld()` marks storages the first insert pass must ask about everything (voids, cells,
  standalone input). Anything that changes which storages a provider offers, or their order, must call
  `StorageNetwork.storagesChanged(level, pos)`: drives and Vault Chests do (disks, settings, load, `setRemoved`);
  `StorageBusPart` on settings; Storage Bus and Chest Link through `Part.targetChanged()` (capability cache
  listener). Patterns are kept until `patternsChanged(level, pos)` (Autocrafter and provider pattern and upgrade
  containers, load). The block entity list is kept until one is removed (and re-walked every second while members
  are unloaded); `devices()` leaves plain cables out. `resourceStock()` is a live read-only stock for planning
  (`StockView` lists an item's variants for the planner). `CableBusBlock.TICKING`: cables tick only with parts.
  Parts, Interfaces, Autocrafters and providers start their countdowns at a position-based offset. `TickProfiler`
  (off unless the benchmark starts it) times every ticker, part and named section. `BenchTests.bench_max_network`
  builds the biggest base and writes `run/bench-report.txt` and `.jfr` recordings; benchmarks run only with
  `-PtestOnly=bench...`. `CacheTests` covers the hooks, the index and the terminal journal.
- Network Visualizer: `NetworkVisualizerItem` (picks in `onItemUseFirst`, before the block's own use; sends a
  `NetworkView` every 10 ticks while held), `network/NetworkView` (built on the server from
  `StorageNetwork.forEachMember`, 64-block radius), `client/NetworkOverlay` (gizmos, always on top).
- Pattern Access search: client-only, `PatternAccessMenu.filter` keeps holder indices (`order`), and rows are counted by
  position in it (`shown(pos)`, `rowTops`, `hasName`). Highlight: `client/BlockHighlight` draws gizmos (`Gizmos.cuboid`
  always on top) from `ExtractLevelRenderStateEvent`; `PatternHolder` now carries its dimension.
- Encode and upload: `crafting/PatternUpload` finds targets (Autocrafters working for the network; providers,
  matched by the block items beside them against the encoder's `machines`, which JEI's "+" fills from the recipe's
  crafting stations). The menu uploads after BUTTON_ENCODE when `encoder.upload()`; with no match it sends
  `UploadChoicesPayload` and the client's `UploadTargetScreen` answers with `UploadPickPayload`. The tree uploads in
  `PatternTerminalMenu.tree` (furnace patterns use `PatternUpload.FURNACE`); the rest go to the inventory.
- Mekanism chemicals: `storage/ChemicalResource` (a chemical by registry id, a NeoForge `Resource`) stores and plans
  without Mekanism; `storage/Chemicals.Bridge` (names, tags, block/item tanks, JEI markers) and `client/ChemicalRender.Look`
  (icon, tint) are installed by `compat/mekanism` only when Mekanism is loaded (Ironvault constructor, first thing).
  The capability is looked up by name (`mekanism:chemical_handler`), so only Mekanism's API package is used. Chemical
  disks are `DiskKind.CHEMICAL` (`ChemicalDiskSavedData`, folder `chemical_disks`). In patterns, slots, filters and
  Interface entries a chemical is a `GhostChemical` marker stack; `PatternData.resourceOf/amountOf` read it. The provider
  checks chemicals fit (simulate) inside the batch transaction and puts them in after commit. Mekanism tank items cap each
  transfer, so terminal fill/empty loop. Tests: `MekanismTests` (only with `-PwithMekanism`); Mekanism's tanks placed with
  setBlock have every face off, so the tests configure faces. With Mekanism the mock-player tests fail (15, its
  player_data payload), like Mystical Agriculture's.
- Guide (GuideME, data-driven, no code): `assets/ironvault/guideme_guides/guide.json` defines `ironvault:guide`; pages in
  `assets/ironvault/guides/ironvault/guide/*.md` (front matter `navigation` and `item_ids`; links need the page name, even
  for anchors on the same page). GuideME is a required dependency (neoforge.mods.toml) and always on
  the dev runtime; the book recipe is `data/ironvault/recipe/guide.json`. Not in gen_assets: edit the files directly.
- Terminal search by tooltip text (`SearchQuery`: `~text` terms, quoted phrases, `tooltipText`; `GridScreen` caches
  each item's tooltip text while the screen is open, keyed by the advanced-tooltips setting).

0.7.0 (tag `v0.7.0`) had FE Disks and the FE Card, Power Cells with no input limit, one upgrade panel for every
device, and Advanced Interface entries that push and pull (the notes below describe 0.7.0 and earlier). In 0.6.8 a click through a facade's opening reaches the part on that side
(`CableBusBlock.pick`/`inHole`, using the part's plate as the model's hole does), and facades are sturdy faces for
ladders and torches: the cable block has `dynamicShape()` (its shape comes from the block entity, so faces aren't
cached as the bare core's) and every shape change updates the neighbours' shapes (`CableBusBlockEntity.changed`). 0.6.7 had terminals' sort order, direction and filter saved in the client config
(`ClientConfig.TerminalSort`/`TerminalShow`, `setTerminalView`; `GridScreen.loadView`/`saveView`), not only for the
session. And with Substitutes on, an alternative no pattern makes can be crafted with a recipe from the family of
a pattern for the encoded item (`crafting/RecipeFamily`: same recipe group, the grid with an ingredient swapped;
`CraftingPlan.borrowFamily`, only in the substitute step, never as patterns of the network). The Autocrafter's grid draws patterns as
their output (`GuiUtil.patternAsOutput`, shared with Pattern Access), and its job box cuts text to fit (`boxText`). The Pattern Encoding Terminal marks ghost slots holding a craftable item
(`PatternTerminalScreen.craftable`, the client's craftables set). 0.6.6 had JEI's "+" at
the Crafting Terminal stay usable when the network can craft a missing ingredient (`RecipeTransfer.planGrid`/`GridFill`/
`sendGrid`; the JEI handler's `CraftMissing` error is COSMETIC), filling the rest of the grid, and Ctrl-click opening
Request Crafting for each missing item (`CraftAmountScreen.requestAll`, run from `IronvaultClient.soon` once JEI's screen
has closed; REI's "+" is unchanged); Pattern Access showing an Advanced Autocrafter's rows as one grid
(`PatternHolder.row`; `PatternAccessMenu.rowTops`/`hasName` lay rows out by pixel height); and, with Substitutes on, the
planner crafting an accepted alternative for an ingredient no pattern makes (`CraftingPlan.craftSubstitute`, the
`craftable` set from `visit`). 0.6.5 had Wireless
Pattern Encoding, Pattern Access, Crafting Status and Universal Terminals (`WirelessTerminalItem` has a `TerminalKind`;
`KindHost` opens the non-grid kinds, `host()` is what tests use), a card screen for every wireless terminal
(`WirelessCardsMenu`, sneak-use in the air), the grid screens' side panel on the right (`GridMenu.sidePanelX`), encoded
patterns drawn as their output while Shift is down (`client/EncodedPatternItemModel`), and the Request Crafting screen's
Preview button opening `client/CraftPreviewScreen`, the job itemized (rows from `CraftPlanPayload`'s used/crafted/missing
lists; it reads the parent screen's plan, so updates and Start go through `CraftAmountScreen`). 0.6.4 had wireless
terminals work from a Curios "terminal" slot (`item/TerminalSlot`: an inventory or Curios slot;
`compat/curios/CuriosTerminals` is the only code that touches Curios); crafting ingredients a recipe gives back
unchanged planned once per job (`crafting/Reusables`, from `getRemainingItems`), and with Substitutes on, ingredients
that wear planned by crafts left (`CraftingPlan.wornFirst`, `CraftingJob.wornCopies`); and JEI's "+" at the Crafting
Terminal falling back to used items JEI counts as the same for recipes (`RecipeTransfer.SameKind`, JEI's
`getUidForStack(…, UidContext.Recipe)`). 0.6.3 had cables draw arms toward other mods' FE blocks
(`CableBusBlock.offersPower`, `refreshArms`); it was never published, so the 0.6.4 notes include its fix and upgrade
from 0.6.2. 0.6.2 had Pattern Providers keep a pattern's layout for blocks in
`ironvault:keeps_pattern_layout` and pulse redstone after each batch (the contract with The Eternal Blade's Eternal
Forge, github.com/jdelano/eternal-blade). 0.6.1 added numbered terminal updates (`menu/GridSync`), one save file per
disk (`storage/DiskFiles`) and a fast Exporter with thousands of item kinds. 0.7.0 has FE Disks and the FE Card. `item/EnergyDiskItem` (8 tiers, `DiskTier.energyCapacity`,
1M x4 to 16G) keeps its charge by disk id in `storage/EnergyDiskSavedData` (one file); `storage/DiskEnergy` is a disk's
transactional handler (one per disk, cached in the saved data, so every transaction sees one journal) and
`storage/EnergyPool` all of a network's disks. Disk Drives take them (`DiskDriveBlockEntity.provideEnergyDisks`; the drive
copies each charge onto its stack's `DISK_USAGE` once a second for the tooltip, charge bar and light). In
`StorageNetwork`: `updatePower` gathers the disks each tick and pays upkeep from them when the Power Cells run short (a
Creative Power Cell fills them); `acceptEnergy` is where all incoming FE goes (cells' own handlers first, then the disks
only while the network runs; `NetworkEnergyInput` and the Power Cell's overflowing handler both use it);
`supplyEnergy` (once a tick, called by any device with a card) pushes disk FE into machines through every
`power/EnergySupplier` (Pattern Provider and Interface, block and part) in priority order. `power/EnergySupply` is the
card slot, priority and the push itself (never into a `NetworkBlock`; `TEST_TARGETS` stands in for machines in game
tests). Power Cells take any rate (their handler's max insert is their capacity). Every
device's cards are in one upgrade panel (`menu/UpgradePanel`: off the window's right edge, one card per slot; menus
place their `UpgradeSlot`s with `slotX`/`slotY`, and `IronvaultScreen.upgradePanel` draws the panel, keeps JEI clear
of it and counts clicks on it as inside, from any active slot right of the window; `upgradePanelExtra` adds room for a
card's controls under the cards, such as `client/PriorityControl`). The Advanced Interface, Job Requester and Advanced
Autocrafter hold one card per slot now (per-type limits in their containers' `canPlaceItem`, which `UpgradeSlot.mayPlace`
also asks); old saves' stacks are split on load (`UpgradeItem.spread`). Advanced Interface entries have a `InterfaceLogic.Mode` (Keep
ready, Push, Pull) in their `Settings` (saved as "mode"; `cycleMode`, menu button `BUTTON_MODE + entry`); `move` /
`moveWith` push into or pull from `machines()` (the host's `machineSides`, never a `NetworkBlock`) every
`REFILL_INTERVAL`; `EntryView` carries the mode, and `held` is what the machines hold for Push/Pull (payload version 5). Before that it held 0.6.9: with Substitutes on, copies of an ingredient carrying other data stand in
(`Substitutes.acceptsVariant`/`carriesOver`: the result may differ only in data carried over from the copy;
`CraftingPlan.Variants`/`copies`, `CraftingJob.heldCopies`, `keep(..., isTarget)`), and a JEI crafting transfer into
the Pattern Encoding Terminal that makes nothing tries the viewer's other items per slot, then held or stored copies
stripped of data the recipe doesn't need (`PatternTerminalMenu.fitAlternatives`/`fitFromHeld`;
`PatternTransferPayload.alternatives`, payload registrar version 4). On CurseForge, 0.5.1 was never published (its upload was rejected as a duplicate of a deleted file), so the
0.6.0 changelog includes 0.5.1's ferrite change. Older work branches: `v0.5-wip`, `v0.4-wip`. Release notes for each version are in `docs/releases/`, and
`docs/curseforge.md` is the CurseForge project description.

## In 0.6.0
- Interface and Advanced Interface (`iface/`; the slim cable-part versions are `bus/InterfacePart`): pipes put
  anything in; entries keep items or fluids ready to take out; the advanced one adds keep/min/limit amounts, an
  accept filter, Stack Upgrade rows and an Autocrafting Card slot (`InterfaceLogic.craftShortages`).
- Network Lock (`security/`): every network block records its placer in a data attachment (`NetworkAccess.OWNER`);
  locks limit use, building and breaking to the lock owners and the players they trust (`TrustData`, `/ironvault
  trust`), as Users (terminals only) or Admins. `accessControl` in the common config turns it off.
- Pattern substitutes (`CraftingPlan`, `CraftingJob.attemptWithSubstitutes`), byproducts the planner counts on, and
  spare Autocrafters sharing the work: an idle one takes over another's queued job (`takeQueuedJob`) or works steps of
  a running job (`CraftingJob.tick` with a `Worker` per Autocrafter; each Autocrafter's lanes take different steps).
- Disk Workbench (`workbench/`): a disk's own filter (`storage/DiskFilter`, a data component; `InventoryStorage` applies
  it and `ResourceStorage.prefers` routes listed items to it first), AE2 cell partitions (`Ae2Cells.setPartition`), and
  moving contents between disks and cells (`DiskMedia`). Move results reach the window by `MenuMessagePayload`.
- Open Wireless Terminal key (`IronvaultClient.OPEN_TERMINAL`, unbound by default).
- Disk Drive holds 10 disks; the Advanced Disk Drive (same block entity, `isAdvanced()`) holds 20 and has the settings
  (`storage/StorageFilter`, `storage/VoidStorage`, `DiskDriveMenu` settings view).
- Block Breaker and Block Placer parts (`bus/WorldPart` and subclasses), acting through a FakePlayer as the cable's
  owner. The breaker needs the right tool and wears it; an Autocrafting Card adds a tool-pattern slot
  (`crafting/CardCrafting` requests the jobs).
- Ghost icons in empty upgrade slots (`client/SlotGhosts`).
- AE2 storage cells in Disk Drives (`compat/ForeignCells`, `compat/ae2/Ae2Cells`, `storage/MountedCell`), through
  AE2's `StorageCells` API so addon cells (infinite cells) work too. AE2 is `compileOnly`; `-PwithAe2` adds it (and
  GuideME) to runs. A drive mounts a cell once per stack and writes it back to the item on a 1 s timer, on removal,
  on save and when broken. Reported amounts are capped at 2^50 so infinite cells can't overflow totals.
- Connections: `NetworkBlock.joinsOn` says which sides a block joins through; every flood-fill uses
  `NetworkBlock.joined`. A cable bus with no core joins only through the sides its parts are on. Old saves (no
  `connections` tag) give such a bus a core on its first tick if it touched the network elsewhere.
- Terminal sync: `GridSync` remembers what a client has and sends only changes, numbering each item the first time
  (`GridUpdate`: number, data once, amount; 0 = gone), at most about 512 KB per update; `GridSync.Contents` applies
  them on the client.
- Machines with a crafting grid: `PatternProviderLogic.insertInPlace` puts pattern input i in slot i of the touching
  face for blocks in `KEEPS_PATTERN_LAYOUT` (all or nothing, no fallback). The redstone pulse (`tickRedstone`,
  `signal`) is on 2 ticks and off 2 between pulses, one per delivery, per side; the block and the slim part give weak
  power only (`Part.directSignal`). Game tests treat barrels as tagged (`testLayoutBlock`, set only inside tests).
  `RecipeTransfer.patternProcessing` keeps a nine-input-slot recipe's layout.
- Disk save data: one `DiskFile` per disk (`data/ironvault/disks/<id>.dat`), managed by `DiskFiles` (the old
  single-file saved data, emptied once its disks move out on first load). Raise the payload registrar version in `ModPayloads`
  whenever a payload's format changes.
- Circuits: Vault Circuit (everyday), Advanced Vault Circuit (gold/diamond/netherite chips and advanced devices),
  Stellar Vault Circuit (Stellar, Galactic and Cosmic chips). Disk tiers go up to Cosmic (`DiskTier`; the drive front
  picks models by tier name, see `DRIVE_KINDS` in `tools/gen_assets.py`).
- Optional integrations: `compat/jei`, `compat/rei`, `compat/jade`. JEI and REI share `compat/RecipeTransfer` and
  `client/GhostTargets`.
- `docs/TRANSLATING.md` for translators.

## Watch list
- Substitutes (reported, not reproduced): a furnace pattern encoded with cobbled deepslate, Substitutes on, used inside
  another recipe, was once refused as missing cobbled deepslate although cobblestone was stored. Game tests
  `furnace_from_cobblestone`, `furnace_from_mixed_stone` and `nested_furnace_from_mixed_stone` pass on 0.6.8 and 0.6.9;
  a likely cause is the job being short of stone overall (the shortfall is reported under the encoded item only). If it
  comes up again, get where it was refused, the amounts stored, and whether other jobs were running.

## Ideas not done yet
- EMI and Mekanism chemicals (no official 26.1 builds of either when 0.6.0 was made).
- An in-game guide (for example GuideME) and a public documentation page.

## Build environment
- JDK 25 (`apt-get install openjdk-25-jdk-headless`), then `./gradlew build` and `./gradlew runGameTestServer` (143 tests; 147 with `-PwithAe2`; `-PtestOnly=bench_max` runs the benchmark; `-PtestOnly=<text>` runs only the tests whose names contain it; `-PwithMysticalAgriculture` adds the Master and worn Infusion Crystal job tests and the standalone crystal test, and MA, like
Curios, makes the 17 mock-server-player tests fail (MA sends them a payload they can't receive); `-PwithCurios` adds the Curios test, and with Curios the tests that use mock server players fail because Curios can't sync their slots; `-PwithMekanism` runs Mekanism in the client, and the same 17 fail on its `mekanism:player_data` payload). `StressTests` log timings and sizes with "[stress]".
- Network hosts needed: maven.neoforged.net, maven.blamejared.com (JEI), cursemaven.com (Mystical Agriculture, Jade,
  REI, Architectury, Cloth Config), plugins.gradle.org, plugins-artifacts.gradle.org, services.gradle.org,
  piston-meta.mojang.com, piston-data.mojang.com, launchermeta.mojang.com, libraries.minecraft.net,
  resources.download.minecraft.net.
- `python3 tools/gen_assets.py` regenerates textures, models, recipes, loot tables, advancements and lang (needs Pillow).
  Lang keys live there, not in `en_us.json`.
- In-game checks were done with Xvfb + `./gradlew runClient` and xdotool (`-PquickPlay=<world>` opens a world directly;
  `-PwithJade`, `-PwithRei` and `-PwithMysticalAgriculture` add those mods). With REI, NeoForge shows a warning
  screen about REI's `@OnlyIn` use before the world opens; click "Proceed". Do not accept the Minecraft EULA on the
  owner's behalf (no dedicated server); NeoForge's "Create Test World" button makes a creative test world.
- Release: set `mod_version` in `gradle.properties`, `./gradlew build`, fast-forward `main`, and commit
  `build/libs/ironvault-<version>.jar` plus a README line to the `downloads` branch. The owner creates tags and GitHub
  releases.
