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
}
