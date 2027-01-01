package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.encoded;
import static dev.ironvault.gametest.IronvaultGameTests.lava;
import static dev.ironvault.gametest.IronvaultGameTests.network;
import static dev.ironvault.gametest.IronvaultGameTests.powered;
import static dev.ironvault.gametest.IronvaultGameTests.water;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.TerminalBlockEntity;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.GhostChemical;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.GridSync;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.CraftPlanPayload;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.ChemicalResource;
import dev.ironvault.storage.InfiniteStorage;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Game tests for 0.9.0. */
final class Tests09 {
    private Tests09() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("terminal_requests_fluids_and_chemicals", () -> Tests09::terminalRequestsFluids);
        tests.register("pattern_tools", () -> Tests09::patternTools);
        tests.register("level_emitter_latched", () -> Tests09::levelEmitterLatched);
        tests.register("level_emitter_crafting_modes", () -> Tests09::levelEmitterCraftingModes);
        tests.register("infinite_disks", () -> Tests09::infiniteDisks);
        tests.register("storage_bus_limit", () -> Tests09::storageBusLimit);
        tests.register("portable_vault", () -> Tests09::portableVault);
        tests.register("disk_tiers_past_cosmic", () -> Tests09::diskTiersPastCosmic);
        tests.register("devices_keep_contents", () -> Tests09::devicesKeepContents);
        tests.register("accelerator_card", () -> Tests09::acceleratorCard);
        tests.register("storage_monitors", () -> Tests09::storageMonitors);
        tests.register("vacuum", () -> Tests09::vacuum);
        tests.register("auto_stock", () -> Tests09::autoStock);
    }

    /**
     * A terminal lists a fluid and a chemical the network can make (water melted from lava; hydrogen split from water) as
     * craftable, and a player asks for them as for items: a preview, a refusal when there's too little, and a job for 1 B
     * of water that runs through the melter and ends with the water in storage.
     */
    private static void terminalRequestsFluids(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.TERMINAL.get());
        BlockPos melter = new BlockPos(0, 1, 2);
        h.setBlock(melter, Blocks.CAULDRON);
        h.setBlock(new BlockPos(2, 1, 2), Blocks.CHEST);
        var disks = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks();
        disks.setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        disks.setItem(1, new ItemStack(ModItems.IRON_FLUID_DISK.get()));
        disks.setItem(2, new ItemStack(ModItems.IRON_CHEMICAL_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        var melt = h.getBlockEntity(new BlockPos(0, 1, 1), PatternProviderBlockEntity.class);
        var split = h.getBlockEntity(new BlockPos(2, 1, 1), PatternProviderBlockEntity.class);
        ChemicalResource hydrogen = ChemicalResource.of(Identifier.fromNamespaceAndPath("mekanism", "hydrogen"));
        melt.logic().patterns().setItem(0, encoded(PatternData.processing(
                List.of(), List.of(lava().toStack(1000)), List.of(), List.of(water().toStack(1000)))));
        split.logic().patterns().setItem(0, encoded(PatternData.processing(
                List.of(), List.of(water().toStack(1000)), List.of(GhostChemical.stack(hydrogen, 1000)), List.of())));

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(net.insertFluid(lava(), 1000, false), 1000L, "1 B of lava stored");

        // The terminal lists both as craftable, with nothing of either stored
        GridSync sync = new GridSync();
        GridSync.Contents client = new GridSync.Contents();
        var update = sync.next(0, true, true, true, net.itemTotals(), net.fluidTotals(), net.chemicalTotals(), net.patterns().keySet(),
                h.getLevel().registryAccess());
        h.assertTrue(update != null, "a first update");
        client.apply(update);
        h.assertTrue(client.craftables().contains(water()), "water is listed as craftable");
        h.assertTrue(client.craftables().contains(hydrogen), "and so is hydrogen");

        // A player at the terminal asks for them
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        TerminalBlockEntity terminal = h.getBlockEntity(new BlockPos(1, 1, 1), TerminalBlockEntity.class);
        GridMenu menu = (GridMenu) terminal.createShownMenu(1, player.getInventory(), List.of());
        h.assertValueEqual(GridMenu.maxRequest(water()), 100_000_000, "up to 100,000 buckets of a fluid at once");
        h.assertValueEqual(GridMenu.maxRequest(ItemResource.of(Items.STONE)), 100_000, "and 100,000 items");

        GridMenu.CraftOutcome water = menu.request(player, water(), 1000, false);
        h.assertValueEqual(water.state(), CraftPlanPayload.OK, "1 B of water can be made");
        h.assertValueEqual(water.plan().reserve.get(lava()), 1000L, "from 1 B of lava");
        GridMenu.CraftOutcome gas = menu.request(player, hydrogen, 1000, false);
        h.assertValueEqual(gas.state(), CraftPlanPayload.OK, "1 B of hydrogen can be made");
        h.assertValueEqual(gas.plan().reserve.get(lava()), 1000L, "by way of water, from the lava");
        GridMenu.CraftOutcome tooMuch = menu.request(player, water(), 5000, false);
        h.assertValueEqual(tooMuch.state(), CraftPlanPayload.MISSING, "5 B of water can't: there's lava for 1 B");
        h.assertValueEqual(tooMuch.plan().missing.get(lava()), 4000L, "4 B of lava missing");

        GridMenu.CraftOutcome started = menu.request(player, water(), 1000, true);
        h.assertValueEqual(started.state(), CraftPlanPayload.STARTED, "the water job starts");
        h.assertValueEqual(crafter.queueSize(), 1, "on the Autocrafter");
        h.assertValueEqual(net.countFluid(lava()), 0L, "the lava taken for it");

        h.startSequence()
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.LAVA_CAULDRON, melter))
                .thenExecute(() -> h.setBlock(melter, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3)))
                .thenWaitUntil(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).countFluid(water()), 1000L, "1 B of water in storage");
                    h.assertValueEqual(crafter.queueSize(), 0, "the job finished");
                })
                .thenSucceed();
    }

    /**
     * Pattern tools: a processing pattern's amounts (items, fluids, chemicals) multiplied and divided, refused past 99 or
     * when they don't divide; ingredients replaced in processing, crafting and stonecutting patterns (a crafting pattern
     * follows its recipe, or stays as it was when none fits); and the Pattern Editor's window doing it to all its patterns,
     * and marking the ones it left.
     */
    private static void patternTools(GameTestHelper h) {
        var level = h.getLevel();
        ChemicalResource hydrogen = ChemicalResource.of(Identifier.fromNamespaceAndPath("mekanism", "hydrogen"));
        net.neoforged.neoforge.fluids.FluidStack none = net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        PatternData smelt = PatternData.processing(
                List.of(new ItemStack(Items.COBBLESTONE, 3), ItemStack.EMPTY, GhostChemical.stack(hydrogen, 1000)),
                List.of(none, water().toStack(500), none),
                List.of(new ItemStack(Items.STONE, 2), ItemStack.EMPTY),
                List.of(none, lava().toStack(1000))).withFaces(List.of(1, PatternData.AUTO, PatternData.AUTO, PatternData.AUTO,
                PatternData.AUTO, PatternData.AUTO, PatternData.AUTO, PatternData.AUTO, PatternData.AUTO));

        PatternData doubled = dev.ironvault.crafting.PatternTools.scale(smelt, 2, false);
        h.assertTrue(doubled != null, "a processing pattern doubles");
        h.assertValueEqual(doubled.inputs().get(0).getCount(), 6, "6 cobblestone");
        h.assertValueEqual(doubled.fluidInputs().get(1).getAmount(), 1000, "1 B of water");
        h.assertValueEqual(GhostChemical.amount(doubled.inputs().get(2)), 2000, "2 B of hydrogen");
        h.assertValueEqual(doubled.output().getCount(), 4, "4 stone");
        h.assertValueEqual(doubled.fluidOutputs().getFirst().getAmount(), 2000, "2 B of lava");
        h.assertValueEqual(doubled.faces().getFirst(), 1, "the input keeps its face");
        h.assertValueEqual(dev.ironvault.crafting.PatternTools.scale(doubled, 2, true), smelt, "halved back to what it was");
        h.assertTrue(dev.ironvault.crafting.PatternTools.scale(smelt, 3, true) == null, "500 mB doesn't divide by 3: left as it was");
        h.assertTrue(dev.ironvault.crafting.PatternTools.scale(smelt, 34, false) == null, "102 cobblestone would pass 99");
        h.assertTrue(dev.ironvault.crafting.PatternTools.scale(smelt, 33, false) != null, "99 cobblestone is fine");

        List<ItemStack> plankRow = List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS),
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        PatternData slabs = new PatternData(plankRow, new ItemStack(Items.OAK_SLAB, 6));
        h.assertTrue(dev.ironvault.crafting.PatternTools.scale(slabs, 2, false) == null, "a crafting pattern's amounts come from its recipe");

        // Replace: processing keeps amounts; a fluid for a fluid; never across kinds
        PatternData deepslate = dev.ironvault.crafting.PatternTools.replace(smelt, new ItemStack(Items.COBBLESTONE),
                new ItemStack(Items.COBBLED_DEEPSLATE), level);
        h.assertTrue(deepslate != null && deepslate.inputs().getFirst().is(Items.COBBLED_DEEPSLATE), "cobblestone replaced");
        h.assertValueEqual(deepslate.inputs().getFirst().getCount(), 3, "3 of it, as before");
        h.assertValueEqual(deepslate.fluidInputs().get(1).getAmount(), 500, "the water untouched");
        PatternData lavaIn = dev.ironvault.crafting.PatternTools.replace(smelt, dev.ironvault.crafting.GhostFluid.stack(water(), 1),
                dev.ironvault.crafting.GhostFluid.stack(lava(), 1), level);
        h.assertTrue(lavaIn != null && lavaIn.fluidInputs().get(1).getFluid() == net.minecraft.world.level.material.Fluids.LAVA,
                "water replaced by lava");
        h.assertValueEqual(lavaIn.fluidInputs().get(1).getAmount(), 500, "500 mB, as before");
        h.assertTrue(dev.ironvault.crafting.PatternTools.replace(smelt, new ItemStack(Items.COBBLESTONE),
                dev.ironvault.crafting.GhostFluid.stack(lava(), 1), level) == null, "an item isn't replaced by a fluid");
        h.assertTrue(dev.ironvault.crafting.PatternTools.replace(smelt, new ItemStack(Items.DIRT), new ItemStack(Items.SAND), level) == null,
                "nothing to replace");

        // Crafting: the recipe decides
        PatternData birch = dev.ironvault.crafting.PatternTools.replace(slabs, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS), level);
        h.assertTrue(birch != null && birch.output().is(Items.BIRCH_SLAB), "birch planks make birch slabs");
        h.assertValueEqual(birch.output().getCount(), 6, "six of them");
        h.assertTrue(dev.ironvault.crafting.PatternTools.replace(slabs, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.DIRT), level) == null,
                "no recipe takes three dirt: left as it was");
        PatternData cut = PatternData.of(PatternData.Kind.STONECUTTING, List.of(new ItemStack(Items.STONE)), new ItemStack(Items.STONE_SLAB, 2));
        h.assertTrue(dev.ironvault.crafting.PatternTools.replace(cut, new ItemStack(Items.STONE), new ItemStack(Items.COBBLESTONE), level) == null,
                "a stonecutting pattern whose result the stonecutter no longer offers stays as it was");

        // The Pattern Editor's window
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        dev.ironvault.menu.PatternEditorMenu menu = new dev.ironvault.menu.PatternEditorMenu(1, player.getInventory());
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_MULTIPLY);
        h.assertValueEqual(menu.lastAction(), dev.ironvault.menu.PatternEditorMenu.NEEDS_PATTERNS, "no patterns yet");
        menu.patterns().setItem(0, encoded(smelt));
        menu.patterns().setItem(1, encoded(slabs));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_FACTOR_UP);
        h.assertValueEqual(menu.factor(), 3, "factor 3");
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_MULTIPLY);
        h.assertValueEqual(menu.lastAction(), dev.ironvault.menu.PatternEditorMenu.DID_MULTIPLY, "multiplied");
        h.assertValueEqual(menu.changed(), 1, "the processing pattern changed");
        h.assertValueEqual(menu.unchanged(), 1, "the crafting one didn't");
        h.assertTrue(!menu.leftUnchanged(0) && menu.leftUnchanged(1), "the crafting one is marked");
        h.assertValueEqual(dev.ironvault.crafting.PatternItem.data(menu.patterns().getItem(0)).inputs().getFirst().getCount(), 9, "9 cobblestone");
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_REPLACE);
        h.assertValueEqual(menu.lastAction(), dev.ironvault.menu.PatternEditorMenu.NEEDS_REPLACE_PAIR, "replace needs both slots");
        menu.setGhost(0, new ItemStack(Items.OAK_PLANKS));
        menu.setGhost(1, new ItemStack(Items.SPRUCE_PLANKS));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_REPLACE);
        h.assertValueEqual(menu.changed(), 1, "the slab pattern changed");
        h.assertTrue(dev.ironvault.crafting.PatternItem.data(menu.patterns().getItem(1)).output().is(Items.SPRUCE_SLAB), "spruce slabs now");
        menu.clickMenuButton(player, dev.ironvault.menu.PatternEditorMenu.BUTTON_SWAP);
        h.assertTrue(menu.from().is(Items.SPRUCE_PLANKS) && menu.to().is(Items.OAK_PLANKS), "swapped, to undo it");
        // Closing gives the patterns back (vanilla's clearContainer, which only does so for a real server player)
        h.succeed();
    }

    /**
     * Latched: with 5 iron (under 10) the signal comes on, stays on at 15, goes off at 20 (the second amount), stays off
     * back down at 15, and comes on again under 10.
     */
    private static void levelEmitterLatched(GameTestHelper h) {
        StorageNetwork net = IronvaultGameTests.diskNetwork(h);
        var emitter = (dev.ironvault.bus.LevelEmitterPart) IronvaultGameTests.part(h, new BlockPos(0, 1, 1), Direction.SOUTH,
                dev.ironvault.bus.PartType.LEVEL_EMITTER);
        BlockPos lamp = new BlockPos(0, 1, 2);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        emitter.getFilter().setItem(0, new ItemStack(Items.IRON_INGOT));
        emitter.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_LATCHED);
        emitter.setThreshold(10);
        emitter.setUntil(20);
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        net.insert(iron, 5, false);
        var LIT = BlockStateProperties.LIT;
        h.startSequence()
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, true))
                .thenExecute(() -> network(h, new BlockPos(0, 1, 0)).insert(iron, 10, false))
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertTrue(emitter.lit(), "still on at 15: latched until 20");
                    network(h, new BlockPos(0, 1, 0)).insert(iron, 5, false);
                })
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, false))
                .thenExecute(() -> network(h, new BlockPos(0, 1, 0)).extract(iron, 5, false))
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertTrue(!emitter.lit(), "still off at 15: it waits to drop under 10");
                    network(h, new BlockPos(0, 1, 0)).extract(iron, 6, false);
                })
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, true))
                .thenSucceed();
    }

    /**
     * To craft: an emitter watching cobblestone makes it craftable; a job for 4 turns it on (and a second emitter, set to
     * while crafting, too) until 4 cobblestone come into the network, as from a farm, then both go off and the
     * cobblestone is in storage. Set back to "at least", it no longer offers the pattern.
     */
    private static void levelEmitterCraftingModes(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        var toCraft = (dev.ironvault.bus.LevelEmitterPart) IronvaultGameTests.part(h, new BlockPos(1, 1, 1), Direction.WEST,
                dev.ironvault.bus.PartType.LEVEL_EMITTER);
        var whileCrafting = (dev.ironvault.bus.LevelEmitterPart) IronvaultGameTests.part(h, new BlockPos(1, 1, 1), Direction.EAST,
                dev.ironvault.bus.PartType.LEVEL_EMITTER);
        BlockPos lamp = new BlockPos(0, 1, 1);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        toCraft.getFilter().setItem(0, new ItemStack(Items.COBBLESTONE));
        toCraft.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_TO_CRAFT);
        whileCrafting.getFilter().setItem(0, new ItemStack(Items.COBBLESTONE));
        whileCrafting.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_WHILE_CRAFTING);

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(net.patterns().containsKey(cobble), "cobblestone is craftable through the emitter");
        var plan = net.plan(cobble, 4, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "4 cobblestone can be made");
        h.assertValueEqual(plan.crafted.get(cobble), 4L, "4 crafted, from nothing");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        var LIT = BlockStateProperties.LIT;
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertBlockProperty(lamp, LIT, true);
                    h.assertTrue(toCraft.lit(), "the job turned the to-craft emitter on");
                    h.assertTrue(whileCrafting.lit(), "and the while-crafting one");
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertTrue(toCraft.lit(), "still on: nothing has come in");
                    h.assertValueEqual(crafter.queueSize(), 1, "the job waits");
                    var status = dev.ironvault.crafting.MachineStatus.inspect(h.getLevel().getServer(),
                            GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 1, 1))), toCraft.craftPattern());
                    h.assertTrue(status.status().icon().equals(ItemResource.of(ModItems.LEVEL_EMITTER.get())), "Crafting Status shows the emitter");
                    // The farm the signal runs delivers
                    network(h, new BlockPos(0, 1, 0)).insert(cobble, 4, false);
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(crafter.queueSize(), 0, "the job finished");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(cobble), 4L, "4 cobblestone in storage");
                    h.assertBlockProperty(lamp, LIT, false);
                    h.assertTrue(!toCraft.lit() && !whileCrafting.lit(), "both off");
                })
                .thenExecute(() -> {
                    toCraft.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_AT_LEAST);
                    h.assertTrue(!network(h, new BlockPos(0, 1, 0)).patterns().containsKey(cobble), "no longer craftable");
                })
                .thenSucceed();
    }

    /**
     * Infinite Disks: endless cobblestone and water from a Disk Drive. Taking never runs out and comes from other storage
     * first (cobblestone stored before the disk went in is used up); what's put away of them goes into the disk and
     * fills no other; anything else goes where it did. A job for furnaces runs on the cobblestone, and with the disk
     * taken out the network has only what its other disks hold.
     */
    private static void infiniteDisks(GameTestHelper h) {
        BlockPos at = new BlockPos(0, 1, 0);
        h.setBlock(at, ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.AUTOCRAFTER.get());
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.TERMINAL.get());
        DiskDriveBlockEntity drive = h.getBlockEntity(at, DiskDriveBlockEntity.class);
        var disks = drive.getDisks();
        disks.setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        disks.setItem(1, new ItemStack(ModItems.IRON_FLUID_DISK.get()));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        ItemResource stone = ItemResource.of(Items.STONE);
        ItemResource furnace = ItemResource.of(Items.FURNACE);
        network(h, at).insert(cobble, 100, false);
        ItemStack infiniteCobble = new ItemStack(ModItems.INFINITE_COBBLESTONE_DISK.get());
        h.assertTrue(DiskDriveBlockEntity.isMedia(infiniteCobble), "an Infinite Disk goes in a Disk Drive");
        disks.setItem(2, infiniteCobble);
        disks.setItem(3, new ItemStack(ModItems.INFINITE_WATER_DISK.get()));
        h.assertValueEqual(drive.energyUpkeep(), 5, "1 FE/t for the drive and 1 for each disk");

        StorageNetwork net = network(h, at);
        h.assertTrue(InfiniteStorage.endless(net.count(cobble)), "the network's cobblestone is endless");
        h.assertTrue(InfiniteStorage.endless(net.itemTotals().get(cobble)), "and so is what a terminal shows");
        h.assertTrue(InfiniteStorage.endless(net.countFluid(water())), "and its water");
        h.assertValueEqual(net.extract(cobble, 1_000_000, false), 1_000_000L, "a million cobblestone taken");
        h.assertValueEqual(inDisks(drive, cobble), 0L, "the 100 stored before came out first");
        h.assertTrue(InfiniteStorage.endless(net.count(cobble)), "and there's still no end");
        h.assertValueEqual(net.insert(cobble, 5000, false), 5000L, "5,000 cobblestone put away");
        h.assertValueEqual(inDisks(drive, cobble), 0L, "into the Infinite Disk: the Storage Disk holds none");
        h.assertValueEqual(net.insert(stone, 10, false), 10L, "stone put away");
        h.assertValueEqual(inDisks(drive, stone), 10L, "goes on the Storage Disk");
        h.assertValueEqual(net.extractFluid(water(), 1_000_000_000L, false), 1_000_000_000L, "a million buckets of water taken");
        h.assertValueEqual(net.insertFluid(water(), 5000, false), 5000L, "5 B of water put away");
        h.assertValueEqual(net.insertFluid(lava(), 1000, false), 1000L, "and 1 B of lava");
        h.assertValueEqual(fluidInDisks(drive, water()), 0L, "the Fluid Disk holds no water");
        h.assertValueEqual(fluidInDisks(drive, lava()), 1000L, "but holds the lava");

        // Furnaces from endless cobblestone
        var crafter = h.getBlockEntity(new BlockPos(0, 1, 1), AutocrafterBlockEntity.class);
        ItemStack C = new ItemStack(Items.COBBLESTONE);
        crafter.getPatterns().setItem(0, encoded(new dev.ironvault.crafting.PatternData(
                List.of(C, C, C, C, ItemStack.EMPTY, C, C, C, C), new ItemStack(Items.FURNACE))));
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        TerminalBlockEntity terminal = h.getBlockEntity(new BlockPos(1, 1, 1), TerminalBlockEntity.class);
        GridMenu menu = (GridMenu) terminal.createShownMenu(1, player.getInventory(), List.of());
        GridMenu.CraftOutcome many = menu.request(player, furnace, 10_000, false);
        h.assertValueEqual(many.state(), CraftPlanPayload.OK, "10,000 furnaces can be made");
        h.assertValueEqual(many.plan().reserve.get(cobble), 80_000L, "from 80,000 cobblestone");
        h.assertValueEqual(menu.request(player, furnace, 3, true).state(), CraftPlanPayload.STARTED, "a job for 3 starts");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(network(h, at).count(furnace), 3L, "3 furnaces made"))
                .thenExecute(() -> {
                    h.assertValueEqual(inDisks(drive, cobble), 0L, "no cobblestone left over on the Storage Disk");
                    disks.setItem(2, ItemStack.EMPTY);
                    disks.setItem(3, ItemStack.EMPTY);
                    StorageNetwork after = network(h, at);
                    h.assertValueEqual(after.count(cobble), 0L, "with the Infinite Disk out, no cobblestone");
                    h.assertValueEqual(after.countFluid(water()), 0L, "and no water");
                    h.assertValueEqual(after.count(stone), 10L, "the rest as it was");
                })
                .thenSucceed();
    }

    /** How much of an item the drive's own disks hold, apart from what an Infinite Disk offers. */
    private static long inDisks(DiskDriveBlockEntity drive, ItemResource resource) {
        long[] sum = {0};
        drive.provideStorages(s -> {
            if (!(s instanceof InfiniteStorage<?>)) sum[0] += s.amount(resource);
        });
        return sum[0];
    }

    private static long fluidInDisks(DiskDriveBlockEntity drive, FluidResource resource) {
        long[] sum = {0};
        drive.provideFluidStorages(s -> {
            if (!(s instanceof InfiniteStorage<?>)) sum[0] += s.amount(resource);
        });
        return sum[0];
    }

    /**
     * A Storage Bus with a limit of 100 puts at most 100 of each item in its chest, ahead of the disks (it has the higher
     * priority); the rest goes to the disk. Taken down below the limit, the chest is topped up again; something already
     * over the limit stays as it is and gets no more.
     */
    private static void storageBusLimit(GameTestHelper h) {
        StorageNetwork net = IronvaultGameTests.diskNetwork(h);
        BlockPos chestPos = new BlockPos(0, 1, 2);
        h.setBlock(chestPos, Blocks.CHEST);
        var chest = h.getBlockEntity(chestPos, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 64));
        chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 64));
        chest.setItem(2, new ItemStack(Items.GOLD_INGOT, 64));
        var bus = (dev.ironvault.bus.StorageBusPart) IronvaultGameTests.part(h, new BlockPos(0, 1, 1), Direction.SOUTH,
                dev.ironvault.bus.PartType.STORAGE_BUS);
        bus.setPriority(20);
        bus.setLimit(100);
        h.assertValueEqual(bus.limit(), 100, "a limit of 100");
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        ItemResource gold = ItemResource.of(Items.GOLD_INGOT);
        net = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(net.insert(iron, 250, false), 250L, "250 iron put away");
        h.assertValueEqual(chest.countItem(Items.IRON_INGOT), 100, "100 of them in the chest");
        h.assertValueEqual(net.count(iron), 250L, "all 250 in the network");
        h.assertValueEqual(net.insert(iron, 50, false), 50L, "50 more");
        h.assertValueEqual(chest.countItem(Items.IRON_INGOT), 100, "none of them in the chest, at its limit");
        for (int i = 0, left = 30; i < chest.getContainerSize() && left > 0; i++) {
            if (chest.getItem(i).is(Items.IRON_INGOT)) left -= chest.removeItem(i, left).getCount();
        }
        h.assertValueEqual(net.insert(iron, 40, false), 40L, "with 30 taken out of the chest, 40 put away");
        h.assertValueEqual(chest.countItem(Items.IRON_INGOT), 100, "the chest topped up to 100 again");
        h.assertValueEqual(net.insert(gold, 10, false), 10L, "10 gold put away");
        h.assertValueEqual(chest.countItem(Items.GOLD_INGOT), 192, "the chest's 192 gold, over the limit, get no more");
        bus.setLimit(0);
        net = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(net.insert(iron, 20, false), 20L, "with no limit");
        h.assertValueEqual(chest.countItem(Items.IRON_INGOT), 120, "the chest takes them all");
        h.succeed();
    }

    /**
     * A Portable Vault opens a terminal over the disk inside it, with no network: items shift-clicked in go onto the disk,
     * which gets an id kept on the item, and its usage when the window closes. The vault can't be moved while its window
     * is open, the window closes if it's gone, and the disk comes out through the side slot.
     */
    private static void portableVault(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        var item = ModItems.PORTABLE_VAULT.get();
        ItemStack vault = new ItemStack(item);
        dev.ironvault.item.PortableVaultItem.setDisk(vault, new ItemStack(ModItems.IRON_DISK.get()));
        player.getInventory().setItem(0, vault);
        player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 32));
        var menu = item.createMenu(1, player, 0);
        int hotbar = 27;
        menu.quickMoveStack(player, hotbar + 1);
        h.assertTrue(player.getInventory().getItem(1).isEmpty(), "32 iron shift-clicked in");
        menu.clicked(hotbar, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        h.assertTrue(menu.getCarried().isEmpty() && player.getInventory().getItem(0).is(item), "the vault itself stays put");
        menu.removed(player);

        ItemStack disk = dev.ironvault.item.PortableVaultItem.disk(player.getInventory().getItem(0));
        java.util.UUID id = disk.get(dev.ironvault.setup.ModComponents.DISK_ID.get());
        h.assertTrue(id != null, "the disk got an id, kept on the vault");
        var inv = dev.ironvault.storage.DiskSavedData.get(h.getLevel().getServer()).getOrCreate(id);
        h.assertValueEqual(inv.amountOf(ItemResource.of(Items.IRON_INGOT)), 32L, "the iron is on the disk");
        var usage = disk.get(dev.ironvault.setup.ModComponents.DISK_USAGE.get());
        h.assertTrue(usage != null && usage.used() == 32, "and the disk shows 32 used");

        menu = item.createMenu(2, player, 0);
        h.assertTrue(menu.stillValid(player), "open again");
        menu.clicked(36, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        h.assertTrue(menu.getCarried().is(ModItems.IRON_DISK.get()), "the disk taken out of the side slot");
        h.assertTrue(dev.ironvault.item.PortableVaultItem.disk(player.getInventory().getItem(0)).isEmpty(), "the vault is empty");
        player.getInventory().setItem(0, ItemStack.EMPTY);
        h.assertTrue(!menu.stillValid(player), "with the vault gone, the window closes");
        h.succeed();
    }

    /**
     * Quantum and Singularity, the tiers past Cosmic: four times as much each (64M and 256M items, buckets for fluids,
     * FE disks 65.5G and 262G). A Singularity disk takes 200 million cobblestone, where a Cosmic one stops at 16.7 million.
     */
    private static void diskTiersPastCosmic(GameTestHelper h) {
        h.assertValueEqual(dev.ironvault.storage.DiskTier.QUANTUM.capacity(), 67_108_864L, "Quantum: 64M items");
        h.assertValueEqual(dev.ironvault.storage.DiskTier.SINGULARITY.capacity(), 268_435_456L, "Singularity: 256M items");
        h.assertValueEqual(dev.ironvault.storage.DiskTier.SINGULARITY.maxTypes(), 8_192, "of 8,192 types");
        h.assertValueEqual(dev.ironvault.storage.DiskTier.SINGULARITY.energyCapacity(), 262_144_000_000L, "a Singularity FE disk: 262G FE");
        h.assertValueEqual(ModItems.QUANTUM_DISK.get().capacity(), 67_108_864L, "the Quantum Storage Disk holds it");
        BlockPos at = new BlockPos(0, 1, 0);
        h.setBlock(at, ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(at, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(network(h, at).insert(cobble, 200_000_000L, false), 16_777_216L, "a Cosmic disk stops at 16.7 million");
        drive.getDisks().setItem(0, new ItemStack(ModItems.SINGULARITY_DISK.get()));
        h.assertValueEqual(network(h, at).insert(cobble, 200_000_000L, false), 200_000_000L, "a Singularity disk takes 200 million");
        drive.getDisks().setItem(1, new ItemStack(ModItems.SINGULARITY_FLUID_DISK.get()));
        h.assertValueEqual(network(h, at).insertFluid(water(), 250_000_000_000L, false), 250_000_000_000L,
                "and its Fluid Disk 250 million buckets");
        h.succeed();
    }

    /**
     * A broken Disk Drive drops with its disks inside and gets them back when placed, what's on them still there; crafted
     * into an Advanced Disk Drive, they go with it. A Pattern Provider keeps its patterns the same way, into an Advanced
     * one or its slim form (as a cable part, placed from the item) and back.
     */
    private static void devicesKeepContents(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(0, 1, 0);
        h.setBlock(at, ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(at, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        drive.getDisks().setItem(3, new ItemStack(ModItems.GOLD_DISK.get()));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(network(h, at).insert(cobble, 100, false), 100L, "100 cobblestone stored");

        List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(drive.getBlockState(), level, h.absolutePos(at), drive);
        h.assertValueEqual(drops.size(), 1, "a broken drive drops one thing");
        ItemStack driveItem = drops.get(0);
        h.assertTrue(driveItem.is(ModItems.DISK_DRIVE.get()), "the drive itself");
        var contents = driveItem.get(net.minecraft.core.component.DataComponents.CONTAINER);
        h.assertTrue(contents != null && contents.nonEmptyItemCopyStream().count() == 2, "with its two disks inside");

        h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(at, ModBlocks.DISK_DRIVE.get());
        DiskDriveBlockEntity placed = h.getBlockEntity(at, DiskDriveBlockEntity.class);
        placed.applyComponentsFromItemStack(driveItem);
        h.assertTrue(placed.getDisks().getItem(0).is(ModItems.IRON_DISK.get()) && placed.getDisks().getItem(3).is(ModItems.GOLD_DISK.get()),
                "placed again, the disks are back in their slots");
        h.assertValueEqual(network(h, at).count(cobble), 100L, "and the cobblestone on them");

        var recipes = level.getServer().getRecipeManager();
        ItemStack G = new ItemStack(Items.GOLD_INGOT), D = new ItemStack(Items.DIAMOND), A = new ItemStack(ModItems.ADVANCED_VAULT_CIRCUIT.get());
        var advanced = (net.minecraft.world.item.crafting.CraftingRecipe) recipes.byKey(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, Identifier.fromNamespaceAndPath("ironvault", "advanced_disk_drive"))).orElseThrow().value();
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(G, driveItem, G, A, new ItemStack(Items.COMPARATOR), A, D, G, D));
        h.assertTrue(advanced.matches(grid, level), "the Advanced Disk Drive recipe takes a drive with disks");
        ItemStack advancedDrive = advanced.assemble(grid);
        var moved = advancedDrive.get(net.minecraft.core.component.DataComponents.CONTAINER);
        h.assertTrue(moved != null && moved.nonEmptyItemCopyStream().count() == 2, "and the Advanced Disk Drive keeps its disks");

        // Pattern Providers
        BlockPos p = new BlockPos(2, 1, 0);
        h.setBlock(p, ModBlocks.PATTERN_PROVIDER.get());
        var provider = h.getBlockEntity(p, dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ItemStack pattern = encoded(PatternData.processing(List.of(new ItemStack(Items.IRON_ORE)), List.of(), List.of(new ItemStack(Items.IRON_INGOT)), List.of()));
        provider.logic().patterns().setItem(0, pattern);
        provider.logic().patterns().setItem(4, pattern.copy());
        ItemStack providerItem = net.minecraft.world.level.block.Block.getDrops(provider.getBlockState(), level, h.absolutePos(p), provider).get(0);
        var kept = providerItem.get(net.minecraft.core.component.DataComponents.CONTAINER);
        h.assertTrue(kept != null && kept.nonEmptyItemCopyStream().count() == 2, "a broken provider keeps its two patterns");

        var toAdvanced = (net.minecraft.world.item.crafting.CraftingRecipe) recipes.byKey(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, Identifier.fromNamespaceAndPath("ironvault", "advanced_pattern_provider"))).orElseThrow().value();
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        ItemStack advancedProvider = toAdvanced.assemble(net.minecraft.world.item.crafting.CraftingInput.of(3, 3,
                List.of(gold, D, gold, A, providerItem, A, gold, D, gold)));
        BlockPos q = new BlockPos(2, 1, 1);
        h.setBlock(q, ModBlocks.ADVANCED_PATTERN_PROVIDER.get());
        var advancedBe = h.getBlockEntity(q, dev.ironvault.crafting.PatternProviderBlockEntity.class);
        advancedBe.applyComponentsFromItemStack(advancedProvider);
        h.assertTrue(!advancedBe.logic().patterns().getItem(0).isEmpty() && !advancedBe.logic().patterns().getItem(4).isEmpty(),
                "crafted into an Advanced Pattern Provider and placed, the patterns are in the same slots");

        var toSlim = (net.minecraft.world.item.crafting.CraftingRecipe) recipes.byKey(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, Identifier.fromNamespaceAndPath("ironvault", "slim_pattern_provider"))).orElseThrow().value();
        ItemStack slimItem = toSlim.assemble(net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(providerItem)));
        var part = (dev.ironvault.bus.PatternProviderPart) IronvaultGameTests.part(h, new BlockPos(3, 1, 2), Direction.UP,
                dev.ironvault.bus.PartType.PATTERN_PROVIDER);
        part.applyItem(slimItem);
        h.assertTrue(part.hasContents(), "the slim provider placed from it has the patterns");
        ItemStack partDrop = part.drops().get(0);
        var back = partDrop.get(net.minecraft.core.component.DataComponents.CONTAINER);
        h.assertTrue(back != null && back.nonEmptyItemCopyStream().count() == 2, "and removed, its item keeps them too");

        // Settings: an Advanced Disk Drive's priority, filter and void excess; a provider's Blocking
        BlockPos adv = new BlockPos(4, 1, 0);
        h.setBlock(adv, ModBlocks.ADVANCED_DISK_DRIVE.get());
        DiskDriveBlockEntity advDrive = h.getBlockEntity(adv, DiskDriveBlockEntity.class);
        advDrive.setPriority(25);
        advDrive.filter().items().setItem(0, new ItemStack(Items.COBBLESTONE));
        advDrive.filter().toggleVoid();
        ItemStack emptyDrive = net.minecraft.world.level.block.Block.getDrops(advDrive.getBlockState(), level, h.absolutePos(adv), advDrive).get(0);
        h.assertTrue(emptyDrive.has(dev.ironvault.setup.ModComponents.DEVICE_SETTINGS.get()), "an empty Advanced Disk Drive keeps its settings");
        h.setBlock(adv, net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(adv, ModBlocks.ADVANCED_DISK_DRIVE.get());
        DiskDriveBlockEntity advPlaced = h.getBlockEntity(adv, DiskDriveBlockEntity.class);
        advPlaced.applyComponentsFromItemStack(emptyDrive);
        h.assertValueEqual(advPlaced.priority(), 25, "placed again: priority 25");
        h.assertTrue(advPlaced.filter().items().getItem(0).is(Items.COBBLESTONE), "its filter");
        h.assertTrue(advPlaced.filter().voidsExcess(), "and Void excess");
        BlockPos plain = new BlockPos(4, 1, 2);
        h.setBlock(plain, ModBlocks.ADVANCED_DISK_DRIVE.get());
        DiskDriveBlockEntity untouched = h.getBlockEntity(plain, DiskDriveBlockEntity.class);
        ItemStack plainDrop = net.minecraft.world.level.block.Block.getDrops(untouched.getBlockState(), level, h.absolutePos(plain), untouched).get(0);
        h.assertTrue(plainDrop.getComponentsPatch().isEmpty(), "one left as it came keeps nothing, so it stacks with new ones");

        provider.logic().setBlocking(true);
        ItemStack blockingItem = net.minecraft.world.level.block.Block.getDrops(provider.getBlockState(), level, h.absolutePos(p), provider).get(0);
        ItemStack blockingSlim = toSlim.assemble(net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(blockingItem)));
        var part2 = (dev.ironvault.bus.PatternProviderPart) IronvaultGameTests.part(h, new BlockPos(3, 1, 2), Direction.DOWN,
                dev.ironvault.bus.PartType.PATTERN_PROVIDER);
        part2.applyItem(blockingSlim);
        h.assertTrue(part2.logic().blocking(), "a provider's Blocking goes with it into its slim form");
        h.succeed();
    }

    /**
     * Accelerator Cards: a furnace beside a Pattern Provider with three runs at 8x (four irons smelted in the time one
     * would take a fifth of), a furnace on its own at 1x; the provider's upkeep pays for the seven extra ticks. A second
     * provider with cards on the same furnace doesn't add to it. The cards come out of the provider through the
     * sneak-use path too, and with none left the furnace is back to normal speed.
     */
    private static void acceleratorCard(GameTestHelper h) {
        BlockPos providerPos = new BlockPos(0, 1, 0);
        h.setBlock(providerPos, ModBlocks.PATTERN_PROVIDER.get());
        powered(h, new BlockPos(1, 1, 0));
        BlockPos fast = new BlockPos(0, 1, 1);
        BlockPos slow = new BlockPos(3, 1, 3);
        for (BlockPos f : List.of(fast, slow)) {
            h.setBlock(f, Blocks.FURNACE);
            var furnace = h.getBlockEntity(f, net.minecraft.world.level.block.entity.FurnaceBlockEntity.class);
            furnace.setItem(0, new ItemStack(Items.RAW_IRON, 16));
            furnace.setItem(1, new ItemStack(Items.COAL, 8));
        }
        var provider = h.getBlockEntity(providerPos, dev.ironvault.crafting.PatternProviderBlockEntity.class);
        var cards = provider.logic().accelerator().cards();
        for (int i = 0; i < 3; i++) {
            h.assertTrue(provider.quickInsert(new ItemStack(ModItems.ACCELERATOR_CARD.get()), null)
                    == dev.ironvault.block.QuickInsertTarget.Result.INSERTED, "a card sneak-used in");
        }
        h.assertValueEqual(provider.logic().accelerator().speed(), 8, "three cards: 8x");
        // A second provider on its own powered network, against the same furnace from the other side
        BlockPos secondPos = new BlockPos(0, 1, 2);
        h.setBlock(secondPos, ModBlocks.PATTERN_PROVIDER.get());
        powered(h, new BlockPos(1, 1, 2));
        var second = h.getBlockEntity(secondPos, dev.ironvault.crafting.PatternProviderBlockEntity.class);
        for (int i = 0; i < 3; i++) second.logic().accelerator().cards().setItem(i, new ItemStack(ModItems.ACCELERATOR_CARD.get()));
        // Iron Vault's own generators beside it are never sped up (an accelerated Solar Panel could make free power)
        h.setBlock(new BlockPos(0, 2, 0), ModBlocks.SOLAR_PANEL.get());
        h.setBlock(new BlockPos(0, 0, 0), ModBlocks.POTATO_BATTERY.get());
        h.assertFalse(dev.ironvault.power.Accelerator.accelerable(ModBlocks.COAL_GENERATOR.get().defaultBlockState()), "a Coal Generator isn't sped up");
        h.startSequence()
                .thenIdle(5)
                .thenExecute(() -> h.assertValueEqual(provider.energyUpkeep(), 1 + 7 * dev.ironvault.Config.acceleratorFePerTick(),
                        "its upkeep pays for seven extra ticks of one furnace"))
                .thenIdle(100)
                .thenExecute(() -> {
                    int smelted = h.getBlockEntity(fast, net.minecraft.world.level.block.entity.FurnaceBlockEntity.class).getItem(2).getCount();
                    int plain = h.getBlockEntity(slow, net.minecraft.world.level.block.entity.FurnaceBlockEntity.class).getItem(2).getCount();
                    h.assertTrue(smelted >= 3 && smelted <= 5, "8x: 3 to 5 irons in about 105 ticks, not more with two providers (got " + smelted + ")");
                    h.assertValueEqual(plain, 0, "the furnace on its own hasn't finished one");
                    for (int i = 0; i < 3; i++) cards.setItem(i, ItemStack.EMPTY);
                    for (int i = 0; i < 3; i++) second.logic().accelerator().cards().setItem(i, ItemStack.EMPTY);
                    h.assertValueEqual(provider.logic().accelerator().speed(), 1, "cards out: 1x");
                })
                .thenIdle(2)
                .thenExecute(() -> h.assertValueEqual(provider.energyUpkeep(), 1, "and its upkeep is back to 1 FE/t"))
                .thenSucceed();
    }

    /**
     * Monitors: a Storage Monitor shows how much iron the network holds and follows it; empty-handed it clears, locked it
     * keeps what it shows; a bucket shows its fluid. A Conversion Monitor puts the held stack in, takes a stack out
     * empty-handed, and a quick second use after putting some in puts in every one the player carries.
     */
    private static void storageMonitors(GameTestHelper h) {
        StorageNetwork net = IronvaultGameTests.diskNetwork(h);
        drive(h).getDisks().setItem(1, new ItemStack(ModItems.IRON_FLUID_DISK.get()));
        var monitor = (dev.ironvault.bus.StorageMonitorPart) IronvaultGameTests.part(h, new BlockPos(0, 1, 1), Direction.SOUTH,
                dev.ironvault.bus.PartType.STORAGE_MONITOR);
        var conversion = (dev.ironvault.bus.StorageMonitorPart) IronvaultGameTests.part(h, new BlockPos(0, 1, 1), Direction.UP,
                dev.ironvault.bus.PartType.CONVERSION_MONITOR);
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        net.insert(iron, 100, false);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT));
        monitor.onUse(player);
        h.assertTrue(monitor.watched().is(Items.IRON_INGOT), "used with iron, it shows iron");
        h.assertValueEqual(monitor.amount(), 100L, "and the network's 100 at once");
        h.assertValueEqual(player.getMainHandItem().getCount(), 1, "the Storage Monitor took nothing from the hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        monitor.onUse(player);
        player.setShiftKeyDown(false);
        h.assertTrue(monitor.locked(), "sneak-used empty-handed, it locks");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        monitor.onUse(player);
        h.assertTrue(monitor.watched().is(Items.IRON_INGOT), "locked, a diamond doesn't change it");
        monitor.setLocked(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        monitor.onUse(player);
        h.assertTrue(monitor.showsFluid(), "a water bucket shows water");
        h.assertValueEqual(net.insertFluid(water(), 3000, false), 3000L, "3 B of water stored");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        conversion.setWatched(new ItemStack(Items.IRON_INGOT));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 32));
        h.startSequence()
                .thenIdle(12)
                .thenExecute(() -> {
                    h.assertValueEqual(monitor.amount(), 3000L, "it follows the water: 3,000 mB");
                    conversion.onUse(player);
                    h.assertTrue(player.getMainHandItem().isEmpty(), "the Conversion Monitor took the 32 iron");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(iron), 132L, "into the network");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    conversion.onUse(player);
                    h.assertValueEqual(player.getMainHandItem().getCount(), 64, "empty-handed, a stack of 64 out");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(iron), 68L, "68 left");
                    h.assertValueEqual(conversion.amount(), 68L, "and the monitor says so");
                    player.getInventory().setItem(20, new ItemStack(Items.IRON_INGOT, 10));
                    conversion.onUse(player);
                    h.assertTrue(player.getMainHandItem().isEmpty(), "the 64 back in");
                    conversion.onUse(player);
                    h.assertTrue(player.getInventory().getItem(20).isEmpty(), "used again at once: the 10 elsewhere go in too");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(iron), 142L, "142 in the network");
                    monitor.onUse(player);
                    h.assertTrue(monitor.watched().isEmpty(), "unlocked, used empty-handed, the Storage Monitor clears");
                })
                .thenSucceed();
    }

    private static DiskDriveBlockEntity drive(GameTestHelper h) {
        return h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class);
    }

    /** An item lying still (no gravity, no motion) at the centre of a block, ready to be picked up. */
    private static net.minecraft.world.entity.item.ItemEntity drop(GameTestHelper h, BlockPos rel, ItemStack stack) {
        net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(rel));
        var item = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, stack);
        item.setNoGravity(true);
        item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        return item;
    }

    /**
     * The Vacuum takes items lying within its range of the block in front of it into the network; not ones still in
     * their pickup delay, ones another mod marked as not to be moved, or ones out of range (until the range grows). With
     * a list of copper in "only listed" mode it takes copper and leaves coal; in "all but listed" it takes the coal.
     */
    private static void vacuum(GameTestHelper h) {
        StorageNetwork net = IronvaultGameTests.diskNetwork(h);
        var vacuum = (dev.ironvault.bus.VacuumPart) IronvaultGameTests.part(h, new BlockPos(0, 1, 1), Direction.SOUTH,
                dev.ironvault.bus.PartType.VACUUM);
        h.assertValueEqual(vacuum.range(), dev.ironvault.bus.VacuumPart.DEFAULT_RANGE, "it starts with a range of 3");
        h.assertValueEqual(vacuum.energyUpkeep(), 3, "2 FE/t, and 1 for its 3 blocks of range");
        var iron = drop(h, new BlockPos(1, 2, 4), new ItemStack(Items.IRON_INGOT, 5));
        var waiting = drop(h, new BlockPos(0, 1, 3), new ItemStack(Items.GOLD_INGOT, 3));
        waiting.setPickUpDelay(600);
        var kept = drop(h, new BlockPos(-1, 1, 3), new ItemStack(Items.DIAMOND, 2));
        kept.getPersistentData().putBoolean("PreventRemoteMovement", true);
        var far = drop(h, new BlockPos(0, 1, 7), new ItemStack(Items.EMERALD, 4));
        ItemResource copper = ItemResource.of(Items.COPPER_INGOT);
        ItemResource coal = ItemResource.of(Items.COAL);
        net.minecraft.world.entity.item.ItemEntity[] coalDrop = {null};
        h.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.IRON_INGOT)), 5L, "the 5 iron in range went into the network");
                    h.assertFalse(iron.isAlive(), "and off the ground");
                    h.assertTrue(waiting.isAlive() && n.count(ItemResource.of(Items.GOLD_INGOT)) == 0, "gold still in its pickup delay stays");
                    h.assertTrue(kept.isAlive() && n.count(ItemResource.of(Items.DIAMOND)) == 0, "diamonds marked PreventRemoteMovement stay");
                    h.assertTrue(far.isAlive() && n.count(ItemResource.of(Items.EMERALD)) == 0, "emeralds 5 blocks past the front are out of range");
                    vacuum.setRange(5);
                    h.assertValueEqual(vacuum.energyUpkeep(), 4, "range 5: 2 FE/t more");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.EMERALD)), 4L, "range 5 reaches the emeralds");
                    vacuum.setFilter(0, new ItemStack(Items.COPPER_INGOT));
                    vacuum.setWhitelist(true);
                    drop(h, new BlockPos(0, 2, 3), new ItemStack(Items.COPPER_INGOT, 7));
                    coalDrop[0] = drop(h, new BlockPos(1, 1, 3), new ItemStack(Items.COAL, 6));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(copper), 7L, "only listed: the copper goes in");
                    h.assertTrue(coalDrop[0].isAlive() && n.count(coal) == 0, "and the coal stays");
                    vacuum.setWhitelist(false);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(coal), 6L, "all but listed: now the coal goes in");
                    h.assertFalse(coalDrop[0].isAlive(), "and off the ground");
                })
                .thenSucceed();
    }

    /**
     * The Auto-stock Card keeps set amounts anywhere in the inventory: torches topped up to 80 from the network, ender
     * pearls as far as it has them, none of what it lacks; extras left alone, or (switched on) sent back, all of an item
     * kept at 0. The Restock Card leaves listed items to it. The window writes the list onto the terminal.
     */
    private static void autoStock(GameTestHelper h) {
        var player = IronvaultGameTests.wirelessPlayer(h, ModItems.AUTO_STOCK_CARD.get(), ModItems.RESTOCK_CARD.get());
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemStack terminal = player.getInventory().getItem(4);
        ItemResource torch = ItemResource.of(Items.TORCH);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        net.insert(torch, 200, false);
        net.insert(cobble, 10, false);
        net.insert(ItemResource.of(Items.ENDER_PEARL), 5, false);
        var items = List.of(new ItemStack(Items.TORCH), new ItemStack(Items.COBBLESTONE), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.BREAD));
        terminal.set(dev.ironvault.setup.ModComponents.AUTO_STOCK.get(), dev.ironvault.item.AutoStockList.of(items, new int[]{80, 0, 16, 5}, false));
        var inv = player.getInventory();
        inv.setItem(20, new ItemStack(Items.TORCH, 10));
        inv.setItem(0, new ItemStack(Items.COBBLESTONE, 40));

        dev.ironvault.item.WirelessCards.autoStock(player, terminal);
        h.assertValueEqual(inv.countItem(Items.TORCH), 80, "torches topped up to 80, wherever they go in the inventory");
        h.assertValueEqual(net.count(torch), 130L, "70 came from the network");
        h.assertValueEqual(inv.countItem(Items.ENDER_PEARL), 5, "all 5 ender pearls the network had");
        h.assertValueEqual(inv.countItem(Items.BREAD), 0, "no bread: the network has none");
        h.assertValueEqual(inv.countItem(Items.COBBLESTONE), 40, "extras kept: the cobblestone over 0 stays");

        dev.ironvault.item.WirelessCards.restock(player, terminal);
        h.assertValueEqual(inv.getItem(0).getCount(), 40, "the Restock Card leaves a listed item's hotbar stack to Auto-stock");

        terminal.set(dev.ironvault.setup.ModComponents.AUTO_STOCK.get(), dev.ironvault.item.AutoStockList.of(items, new int[]{80, 0, 16, 5}, true));
        inv.setItem(30, new ItemStack(Items.TORCH, 30));
        dev.ironvault.item.WirelessCards.autoStock(player, terminal);
        h.assertValueEqual(inv.countItem(Items.COBBLESTONE), 0, "extras sent back: all the cobblestone (kept at 0) goes");
        h.assertValueEqual(net.count(cobble), 50L, "into the network");
        h.assertValueEqual(inv.countItem(Items.TORCH), 80, "and the 30 torches over 80");
        h.assertValueEqual(net.count(torch), 160L, "back in the network");
        h.assertTrue(inv.getItem(4) == terminal, "the terminal itself stays put");

        var menu = new dev.ironvault.menu.AutoStockMenu(1, inv, dev.ironvault.item.TerminalSlot.inventory(4),
                (dev.ironvault.item.WirelessTerminalItem) terminal.getItem());
        h.assertTrue(menu.entry(0).is(Items.TORCH) && menu.amount(0) == 80, "the window shows the list");
        ItemStack arrows = new ItemStack(Items.ARROW, 32);
        menu.setEntry(5, arrows, dev.ironvault.menu.AutoStockMenu.startingAmount(arrows));
        var list = terminal.get(dev.ironvault.setup.ModComponents.AUTO_STOCK.get());
        h.assertTrue(list != null && list.item(5).is(Items.ARROW) && list.amount(5) == 32, "an entry set in the window is kept on the terminal, 32 as held");
        menu.setText(player, 5, "100");
        menu.clickMenuButton(player, dev.ironvault.menu.AutoStockMenu.BUTTON_STEP + 5 * 4 + 1);
        h.assertValueEqual(terminal.get(dev.ironvault.setup.ModComponents.AUTO_STOCK.get()).amount(5), 101, "typed 100, then one more with the wheel");
        menu.clickMenuButton(player, dev.ironvault.menu.AutoStockMenu.BUTTON_EXTRAS);
        h.assertFalse(terminal.get(dev.ironvault.setup.ModComponents.AUTO_STOCK.get()).returnExtras(), "extras switched back to kept");

        player.setPos(player.position().add(500, 0, 0));
        inv.setItem(30, ItemStack.EMPTY);
        inv.setItem(20, new ItemStack(Items.TORCH, 10));
        int before = inv.countItem(Items.TORCH);
        dev.ironvault.item.WirelessCards.autoStock(player, terminal);
        h.assertValueEqual(inv.countItem(Items.TORCH), before, "nothing out of range");
        h.succeed();
    }
}