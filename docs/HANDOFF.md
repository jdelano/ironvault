# Handoff notes (for continuing in a new Claude Code session)

`main` is release 0.5.0, tagged `v0.5.0` with a GitHub release (jars for every release are on the `downloads` branch).
`v0.5-wip` is the branch the 0.5 work was done on, and `v0.4-wip` the 0.4 work.

## In 0.4.0
- Fluid Disks (Fluid Disk Housing + Storage Chip); fluids show in the Terminal, buckets fill and empty there, and
  Importers, Exporters and Storage Buses work on tanks.
- System 7 look for every Ironvault window (`client/GuiUtil`, `client/IronvaultScreen`), with a `VANILLA` fallback in
  `config/ironvault-client.toml`.
- Terminal redesign: search row, tool column, zoom and grow boxes, 9/12/15 columns and small/medium/tall/auto height
  (client config). Sizes change live: `Slot.x`/`y` are writable here (access transformer), and
  `GridMenu.applyLayout` moves the slots.
- Terminals mount on cables as thin panels (`bus/TerminalPart`, `bus/TerminalItem`); the Disk Drive front shows its disks.
- Facade items render as a thin plate of their block (`client/FacadeItemModel`).
- Pattern Encoding Terminal (`menu/PatternTerminalMenu`, `crafting/PatternEncoder`, `client/PatternTerminalScreen`):
  ghost grid, crafting and processing modes, JEI "+" transfer (`compat/jei/PatternTransferHandlers`, a universal handler
  for processing) and ghost drag. Terminal variants are `menu/TerminalKind`.
- Processing patterns (`PatternData.processing`) and the Pattern Provider (`crafting/PatternProviderBlockEntity`): it
  pushes a step's inputs into a neighbouring machine in one transaction, takes results back through an insert-only
  handler or by pulling from the sides it pushed into, and `StorageNetwork.insert` credits waiting `CraftingJob`s first.

## Ideas not done yet
- Fluids in processing patterns (fluid inputs and outputs, a fluid-capable provider).
- Byproducts the planner can rely on (they are recorded on patterns but not counted on).
- A Pattern Provider cable part; EMI/REI integration.

## Build environment
- JDK 25 (`apt-get install openjdk-25-jdk-headless`), then `./gradlew build` and `./gradlew runGameTestServer` (27 tests).
- Network hosts needed: maven.neoforged.net, maven.blamejared.com (JEI), plugins.gradle.org, plugins-artifacts.gradle.org,
  services.gradle.org, piston-meta.mojang.com, piston-data.mojang.com, launchermeta.mojang.com, libraries.minecraft.net,
  resources.download.minecraft.net.
- `python3 tools/gen_assets.py` regenerates textures, models, recipes, loot tables, advancements and lang (needs Pillow).
  Lang keys live there, not in `en_us.json`.
- In-game checks were done with Xvfb + `./gradlew runClient` and xdotool (`-PquickPlay=<world>` opens a world directly);
  do not accept the Minecraft EULA on the owner's behalf (no dedicated server); NeoForge's "Create Test World" button
  makes a creative test world.
- Release: set `mod_version` in `gradle.properties`, `./gradlew build`, fast-forward `main`, and commit
  `build/libs/ironvault-<version>.jar` plus a README line to the `downloads` branch.
