# Handoff notes (for continuing in a new Claude Code session)

State as of the `v0.4-wip` branch. `main` is release 0.3.0 (jar on the `downloads` branch).

## Done on v0.4-wip
- Fixed z-fighting where a cable arm met a part (arms are skipped on sides with a part) or a facade (short arm models stop 2 px early).
- Facade recipe is now four Cables in a plus shape around the block (yields 4).
- Vault Chest recipe: `PGP` / `PDP` / `PPP` (planks, glass pane top-centre, Copper Storage Disk centre; ships with the disk installed).

## Still to do (requested by the owner)
1. **Facade items render as a slice of their block.** Plan: a custom item model registered with `RegisterItemModelsEvent`
   (codec `ironvault:facade`) that clips the facade block's quads to a thin slab, reusing `CableBusModel.clip`, with display
   transforms baked from a reference block model (see vanilla `CuboidItemModelWrapper.Unbaked.bake`).
2. **System 7 look for every Ironvault window** (old Mac OS style: pinstriped title bar with a centred title and close box,
   white/light-grey body, 1 px black outlines). All screens draw through `client/GuiUtil.panel`, so this is mostly a theme
   switch there. Add a client config option to fall back to the vanilla look.
3. **Terminal layout:** search box on its own row under the title (the title is being elided now); side buttons become an
   integrated icon strip; height options (small / medium / tall / auto-fill) and width options (9 / 12 / 15 columns).
   `Slot.x`/`y` are final, so a size change should re-open the menu (add `GridHost.reopen(ServerPlayer)`); the client menu
   factory reads the layout from the client config.
4. **Pattern Encoding Terminal** (separate from the Crafting Terminal, which loses its Encode button): ghost-slot grid so
   patterns can be encoded without owning the items; crafting and processing modes; a small check-mark button to encode;
   JEI "+" transfer for crafting and, via a universal transfer handler, any JEI category for processing patterns
   (that is how Mekanism recipes get encoded); JEI ghost-ingredient drag.
5. **Pattern Provider + processing patterns:** a block (and optionally a part) holding patterns; for a processing step it
   pushes the inputs into the adjacent machine through its item capability and accepts the outputs back (expose an
   insert-only item handler). Credit waiting jobs from any item that enters the network (hook in `StorageNetwork.insert`),
   so machines that auto-eject or an Importer also complete jobs. `CraftingPlan`/`CraftingJob` need a processing step type.
6. Tests, an in-game check, README, release 0.4.0.

## Build environment
- JDK 25 (`apt-get install openjdk-25-jdk-headless`), then `./gradlew build` and `./gradlew runGameTestServer` (21 tests).
- Network hosts needed: maven.neoforged.net, maven.blamejared.com (JEI), plugins.gradle.org, plugins-artifacts.gradle.org,
  services.gradle.org, piston-meta.mojang.com, piston-data.mojang.com, launchermeta.mojang.com, libraries.minecraft.net,
  resources.download.minecraft.net.
- `python3 tools/gen_assets.py` regenerates textures, models, recipes, loot tables, advancements and lang (needs Pillow).
- In-game checks were done with Xvfb + `./gradlew runClient` and xdotool; do not accept the Minecraft EULA on the owner's
  behalf (no dedicated server); NeoForge's "Create Test World" button makes a creative test world.
