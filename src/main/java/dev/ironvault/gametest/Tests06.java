package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.diskNetwork;
import static dev.ironvault.gametest.IronvaultGameTests.network;

import dev.ironvault.iface.InterfaceBlockEntity;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Game tests for what's new in 0.6. */
final class Tests06 {
    private Tests06() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("interface_pipes_in_and_out", () -> Tests06::interfacePipesInAndOut);
        tests.register("advanced_interface_filters", () -> Tests06::advancedInterfaceFilters);
        tests.register("advanced_interface_push_pull", () -> Tests06::advancedInterfacePushPull);
        tests.register("pattern_substitutes", () -> Tests06::patternSubstitutes);
        tests.register("crafted_substitutes", () -> Tests06::craftedSubstitutes);
        tests.register("family_substitutes", () -> Tests06::familySubstitutes);
        tests.register("facade_over_terminal", () -> Tests06::facadeOverTerminal);
        tests.register("ladder_on_facade", () -> Tests06::ladderOnFacade);
        tests.register("substitute_with_data", () -> Tests06::substituteWithData);
        tests.register("furnace_from_cobblestone", () -> Tests06::furnaceFromCobblestone);
        tests.register("furnace_from_mixed_stone", () -> Tests06::furnaceFromMixedStone);
        tests.register("nested_furnace_from_mixed_stone", () -> Tests06::nestedFurnaceFromMixedStone);
        tests.register("network_lock", () -> Tests06::networkLock);
        tests.register("wireless_terminal_key", () -> Tests06::wirelessTerminalKey);
        tests.register("planner_uses_byproducts", () -> Tests06::plannerUsesByproducts);
        tests.register("autocrafters_share_a_job", () -> Tests06::autocraftersShareAJob);
        tests.register("helpers_run_steps_side_by_side", () -> Tests06::helpersRunStepsSideBySide);
        tests.register("queued_job_moves_to_spare_autocrafter", () -> Tests06::queuedJobMovesToSpareAutocrafter);
        tests.register("disk_filters", () -> Tests06::diskFilters);
        tests.register("galactic_and_cosmic_disks", () -> Tests06::galacticAndCosmicDisks);
        tests.register("lone_part_joins_only_where_mounted", () -> Tests06::lonePartJoinsOnlyWhereMounted);
        StressTests.register(tests);
        LayoutTests.register(tests);
        ReuseTests.register(tests);
        WirelessKindsTests.register(tests);
        tests.register("disk_workbench_moves_contents", () -> Tests06::diskWorkbenchMovesContents);
        tests.register("disk_drive_settings", () -> Tests06::diskDriveSettings);
        // Applied Energistics 2 cells in drives: only with AE2 installed (./gradlew runGameTestServer -PwithAe2)
        if (dev.ironvault.compat.ForeignCells.ae2()) Ae2Tests.register(tests);
        // Mekanism chemicals: only with Mekanism installed (./gradlew runGameTestServer -PwithMekanism)
        if (dev.ironvault.storage.Chemicals.available()) MekanismTests.register(tests);
        // Wireless terminals in a Curios slot: only with Curios installed (./gradlew runGameTestServer -PwithCurios)
        if (dev.ironvault.compat.curios.CuriosTerminals.loaded()) CuriosTests.register(tests);
        tests.register("block_breaker_and_placer", () -> Tests06::blockBreakerAndPlacer);
        tests.register("slim_interfaces", () -> Tests06::slimInterfaces);
        tests.register("advanced_interface_crafts", () -> Tests06::advancedInterfaceCrafts);
        tests.register("basic_interface_crafts", () -> Tests06::basicInterfaceCrafts);
    }

    /**
     * An Advanced Interface with an Autocrafting Card has what it keeps crafted when the network runs out; without
     * the card it only waits.
     */
    private static void advancedInterfaceCrafts(GameTestHelper h) {
        IronvaultGameTests.craftingSetup(h, 4);
        BlockPos busPos = new BlockPos(0, 1, 1);
        h.setBlock(busPos, ModBlocks.CABLE.get());
        var basic = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.WEST, dev.ironvault.bus.PartType.INTERFACE);
        var advanced = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.SOUTH, dev.ironvault.bus.PartType.ADVANCED_INTERFACE);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        ItemStack card = new ItemStack(ModItems.AUTOCRAFTING_CARD.get());
        h.assertTrue(basic.quickInsert(new ItemStack(ModItems.STACK_UPGRADE.get()), null) == dev.ironvault.block.QuickInsertTarget.Result.REFUSED,
                "the basic Interface takes no Stack Upgrade");
        advanced.logic().setTarget(0, new ItemStack(Items.OAK_PLANKS));
        advanced.logic().edit(0, 8, 0, 0);
        h.runAfterDelay(50, () -> {
            h.assertValueEqual(advanced.logic().held(0), 0, "without the card it waits for planks");
            h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_LOG)), 4L, "nothing crafted");
            h.assertTrue(advanced.quickInsert(card.copy(), null) != dev.ironvault.block.QuickInsertTarget.Result.REFUSED, "the card goes in");
            h.assertTrue(advanced.logic().crafts(), "and turns crafting on");
            h.assertTrue(advanced.quickInsert(card.copy(), null) != dev.ironvault.block.QuickInsertTarget.Result.INSERTED, "only one card");
            h.succeedWhen(() -> {
                h.assertValueEqual(advanced.logic().held(0), 8, "8 planks crafted and ready");
                h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_LOG)), 2L, "two logs used");
            });
        });
    }

    /** A basic Interface takes an Autocrafting Card too: it has the stack it keeps ready crafted (64 planks from 16 logs). */
    private static void basicInterfaceCrafts(GameTestHelper h) {
        IronvaultGameTests.craftingSetup(h, 16);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.INTERFACE.get());
        var iface = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.iface.InterfaceBlockEntity.class);
        iface.logic().setTarget(0, new ItemStack(Items.OAK_PLANKS));
        ItemStack card = new ItemStack(ModItems.AUTOCRAFTING_CARD.get(), 2);
        h.assertTrue(iface.quickInsert(card, null) != dev.ironvault.block.QuickInsertTarget.Result.REFUSED, "the card goes in");
        h.assertValueEqual(card.getCount(), 1, "one card");
        h.assertTrue(iface.logic().crafts(), "and turns crafting on");
        h.succeedWhen(() -> {
            h.assertValueEqual(iface.logic().held(0), 64, "a stack of planks crafted and ready");
            h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_LOG)), 0L, "from the 16 logs");
        });
    }

    private static ResourceHandler<ItemResource> items(GameTestHelper h, BlockPos rel) {
        ResourceHandler<ItemResource> handler = h.getLevel().getCapability(Capabilities.Item.BLOCK, h.absolutePos(rel), Direction.UP);
        h.assertTrue(handler != null, "expected an item handler at " + rel);
        return handler;
    }

    private static int insert(ResourceHandler<ItemResource> handler, net.minecraft.world.item.Item item, int amount) {
        try (var tx = Transaction.openRoot()) {
            int n = handler.insert(ItemResource.of(item), amount, tx);
            tx.commit();
            return n;
        }
    }

    private static int extract(ResourceHandler<ItemResource> handler, ItemResource resource, int amount) {
        try (var tx = Transaction.openRoot()) {
            int n = handler.extract(resource, amount, tx);
            tx.commit();
            return n;
        }
    }

    /**
     * An Interface takes whatever a pipe (or a hopper) puts in into storage, and keeps a stack of its entry's item ready
     * for pipes to take out, topped up from the network.
     */
    private static void interfacePipesInAndOut(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        BlockPos at = new BlockPos(0, 1, 1);
        h.setBlock(at, ModBlocks.INTERFACE.get());
        InterfaceBlockEntity be = h.getBlockEntity(at, InterfaceBlockEntity.class);
        ResourceHandler<ItemResource> handler = items(h, at);
        h.assertValueEqual(insert(handler, Items.COBBLESTONE, 20), 20, "a pipe puts cobblestone in");
        // A hopper above feeds it too
        h.setBlock(new BlockPos(0, 2, 1), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        h.getBlockEntity(new BlockPos(0, 2, 1), HopperBlockEntity.class).setItem(0, new ItemStack(Items.DIRT, 3));
        net.insert(ItemResource.of(Items.IRON_INGOT), 100, false);
        be.logic().setTarget(0, new ItemStack(Items.IRON_INGOT));
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.COBBLESTONE)), 20L, "cobblestone stored");
                    h.assertValueEqual(net.count(ItemResource.of(Items.DIRT)), 3L, "the hopper's dirt stored");
                    h.assertValueEqual(be.logic().held(0), 64, "a stack of iron ready");
                    h.assertValueEqual(net.count(iron), 36L, "the rest left in storage");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(extract(handler, iron, 10), 10, "a pipe takes 10 iron out");
                    h.assertValueEqual(extract(handler, ItemResource.of(Items.COBBLESTONE), 10), 0, "only entries can be taken out");
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(be.logic().held(0), 64, "topped up again");
                    h.assertValueEqual(net.count(iron), 26L, "from storage");
                })
                .thenExecute(() -> be.logic().setTarget(0, ItemStack.EMPTY))
                .thenWaitUntil(() -> h.assertValueEqual(net.count(iron), 90L, "a cleared entry hands its stack back"))
                .thenSucceed();
    }

    /**
     * The Slim Interface and Slim Advanced Interface: cable parts that work like the blocks, reached by pipes only
     * through their own face, with the block's upkeep, upgrades and drops, and crafted from the blocks and back.
     */
    private static void slimInterfaces(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        BlockPos busPos = new BlockPos(0, 1, 1);
        var basic = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.SOUTH, dev.ironvault.bus.PartType.INTERFACE);
        var advanced = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.EAST, dev.ironvault.bus.PartType.ADVANCED_INTERFACE);
        var level = h.getLevel();
        BlockPos abs = h.absolutePos(busPos);
        ResourceHandler<ItemResource> south = level.getCapability(Capabilities.Item.BLOCK, abs, Direction.SOUTH);
        ResourceHandler<ItemResource> east = level.getCapability(Capabilities.Item.BLOCK, abs, Direction.EAST);
        h.assertTrue(south != null && east != null, "pipes reach each Interface through its face");
        h.assertTrue(level.getCapability(Capabilities.Item.BLOCK, abs, Direction.UP) == null, "...and not through the bare cable");
        h.assertTrue(level.getCapability(Capabilities.Fluid.BLOCK, abs, Direction.SOUTH) != null, "fluids too");
        h.assertValueEqual(basic.energyUpkeep(), 2, "Slim Interface upkeep");
        h.assertValueEqual(advanced.energyUpkeep(), 4, "Slim Advanced Interface upkeep");
        h.assertTrue(!basic.logic().advanced() && advanced.logic().advanced(), "each part has its own tier");

        h.assertValueEqual(insert(south, Items.COBBLESTONE, 20), 20, "a pipe puts cobblestone in");
        net.insert(ItemResource.of(Items.IRON_INGOT), 100, false);
        basic.logic().setTarget(0, new ItemStack(Items.IRON_INGOT));

        // The advanced part takes Stack Upgrades (sneak-use) and filters what comes in; the basic one has no upgrades.
        h.assertTrue(basic.quickInsert(new ItemStack(ModItems.STACK_UPGRADE.get()), null) == dev.ironvault.block.QuickInsertTarget.Result.REFUSED,
                "the Slim Interface takes no upgrades");
        advanced.quickInsert(new ItemStack(ModItems.STACK_UPGRADE.get()), null);
        h.assertValueEqual(advanced.logic().entries(), 18, "a Stack Upgrade adds a row to the Slim Advanced Interface");
        advanced.logic().setTarget(0, new ItemStack(Items.DIAMOND));
        advanced.logic().setAccept(InterfaceLogic.Accept.LISTED);
        h.assertValueEqual(insert(east, Items.DIRT, 5), 0, "listed only: dirt refused through the advanced face");
        h.assertValueEqual(insert(south, Items.DIRT, 5), 5, "the basic face still takes anything");

        // Crafting turns each block into its part and back, and the parts drop themselves
        for (var pair : java.util.List.of(
                java.util.List.of(ModItems.INTERFACE.get(), ModItems.SLIM_INTERFACE.get()),
                java.util.List.of(ModItems.SLIM_INTERFACE.get(), ModItems.INTERFACE.get()),
                java.util.List.of(ModItems.ADVANCED_INTERFACE.get(), ModItems.SLIM_ADVANCED_INTERFACE.get()),
                java.util.List.of(ModItems.SLIM_ADVANCED_INTERFACE.get(), ModItems.ADVANCED_INTERFACE.get()))) {
            var input = CraftingInput.of(1, 1, java.util.List.of(new ItemStack(pair.get(0))));
            var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            h.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(pair.get(1)),
                    pair.get(0) + " crafts into " + pair.get(1));
        }

        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.COBBLESTONE)), 20L, "cobblestone stored");
                    h.assertValueEqual(net.count(ItemResource.of(Items.DIRT)), 5L, "dirt stored");
                    h.assertValueEqual(basic.logic().held(0), 64, "a stack of iron ready");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(extract(south, iron, 10), 10, "a pipe takes 10 iron out of the face");
                    h.assertValueEqual(extract(east, iron, 10), 0, "the advanced face keeps no iron");
                    var drops = advanced.drops();
                    h.assertTrue(drops.stream().anyMatch(s -> s.is(ModItems.SLIM_ADVANCED_INTERFACE.get())), "drops itself");
                    h.assertTrue(drops.stream().anyMatch(s -> s.is(ModItems.STACK_UPGRADE.get())), "drops its Stack Upgrade");
                })
                .thenWaitUntil(() -> h.assertValueEqual(basic.logic().held(0), 64, "topped up again"))
                .thenSucceed();
    }

    /** An Advanced Interface's filter modes, exact matching, per-entry minimum and accept limit, and Stack Upgrade rows. */
    /**
     * Advanced Interface entries that push into and pull out of the chest beside it, with their amounts: push until the
     * chest has 10; push all but 50 of the network's; pull all but 2; pull only until the network has 10.
     */
    private static void advancedInterfacePushPull(GameTestHelper h) {
        StorageNetwork nw = diskNetwork(h);
        BlockPos at = new BlockPos(0, 1, 1);
        h.setBlock(at, ModBlocks.ADVANCED_INTERFACE.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        var chest = h.getBlockEntity(new BlockPos(0, 1, 2), net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.DIRT, 20));
        chest.setItem(1, new ItemStack(Items.IRON_INGOT, 20));
        nw.insert(ItemResource.of(Items.COBBLESTONE), 64, false);
        nw.insert(ItemResource.of(Items.STONE), 64, false);
        nw.insert(ItemResource.of(Items.IRON_INGOT), 5, false);
        InterfaceLogic logic = h.getBlockEntity(at, InterfaceBlockEntity.class).logic();
        logic.setTarget(0, new ItemStack(Items.COBBLESTONE));
        logic.cycleMode(0);
        h.assertTrue(logic.mode(0) == InterfaceLogic.Mode.PUSH, "Keep ready, then Push");
        logic.edit(0, 10, 0, 0);
        logic.setTarget(1, new ItemStack(Items.STONE));
        logic.cycleMode(1);
        logic.edit(1, 0, 50, 0);
        logic.setTarget(2, new ItemStack(Items.DIRT));
        logic.cycleMode(2);
        logic.cycleMode(2);
        h.assertTrue(logic.mode(2) == InterfaceLogic.Mode.PULL, "then Pull");
        logic.edit(2, 2, 0, 0);
        logic.setTarget(3, new ItemStack(Items.IRON_INGOT));
        logic.cycleMode(3);
        logic.cycleMode(3);
        logic.edit(3, 0, 0, 10);
        h.succeedWhen(() -> {
            h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 10, "pushed until the chest has 10");
            h.assertValueEqual(chest.countItem(Items.STONE), 14, "pushed all but the 50 left in the network");
            h.assertValueEqual(chest.countItem(Items.DIRT), 2, "pulled all but 2");
            h.assertValueEqual(chest.countItem(Items.IRON_INGOT), 15, "pulled until the network had 10");
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.COBBLESTONE)), 54L, "54 cobblestone left");
            h.assertValueEqual(n.count(ItemResource.of(Items.STONE)), 50L, "50 stone left");
            h.assertValueEqual(n.count(ItemResource.of(Items.DIRT)), 18L, "18 dirt pulled in");
            h.assertValueEqual(n.count(ItemResource.of(Items.IRON_INGOT)), 10L, "10 iron in the network");
            h.assertValueEqual(logic.held(0) + logic.held(2), 0, "entries that push or pull hold nothing themselves");
            h.assertValueEqual(logic.inMachines(2), 2L, "it sees what the chest holds");
        });
    }

    private static void advancedInterfaceFilters(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        BlockPos at = new BlockPos(0, 1, 1);
        h.setBlock(at, ModBlocks.ADVANCED_INTERFACE.get());
        InterfaceLogic logic = h.getBlockEntity(at, InterfaceBlockEntity.class).logic();
        ResourceHandler<ItemResource> handler = items(h, at);
        h.assertValueEqual(logic.entries(), 9, "one row to start");
        logic.upgrades().setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get()));
        logic.upgrades().setItem(1, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(logic.entries(), 27, "a row per Stack Upgrade");

        logic.setTarget(0, new ItemStack(Items.DIAMOND_SWORD));
        logic.setAccept(InterfaceLogic.Accept.LISTED);
        h.assertValueEqual(insert(handler, Items.COBBLESTONE, 5), 0, "listed only: cobblestone refused");
        ItemStack damaged = new ItemStack(Items.DIAMOND_SWORD);
        damaged.set(DataComponents.DAMAGE, 100);
        int taken;
        try (var tx = Transaction.openRoot()) {
            taken = handler.insert(ItemResource.of(damaged), 1, tx);
        }
        h.assertValueEqual(taken, 1, "any diamond sword matches while Exact is off");
        logic.toggleExact();
        try (var tx = Transaction.openRoot()) {
            taken = handler.insert(ItemResource.of(damaged), 1, tx);
        }
        h.assertValueEqual(taken, 0, "with Exact on, a damaged sword isn't the listed one");
        logic.toggleExact();

        logic.setAccept(InterfaceLogic.Accept.NOT_LISTED);
        h.assertValueEqual(insert(handler, Items.COBBLESTONE, 5), 5, "all but listed: cobblestone taken");
        logic.setAccept(InterfaceLogic.Accept.STORED);
        h.assertValueEqual(insert(handler, Items.DIRT, 5), 0, "already stored only: no dirt stored yet");
        net.insert(ItemResource.of(Items.DIRT), 1, false);
        h.assertValueEqual(insert(handler, Items.DIRT, 5), 5, "now there is dirt in the network");

        // Iron: pipes may add only while the network holds fewer than 50
        logic.setAccept(InterfaceLogic.Accept.ANYTHING);
        net.insert(ItemResource.of(Items.IRON_INGOT), 36, false);
        logic.setTarget(1, new ItemStack(Items.IRON_INGOT));
        logic.edit(1, 0, 0, 50);
        h.assertValueEqual(insert(handler, Items.IRON_INGOT, 100), 14, "capped at 50 in the network");
        // Gold: keep 64 ready but leave 10 in the network
        net.insert(ItemResource.of(Items.GOLD_INGOT), 30, false);
        logic.setTarget(2, new ItemStack(Items.GOLD_INGOT));
        logic.edit(2, 64, 10, 0);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertValueEqual(logic.held(2), 20, "20 gold ready");
                    h.assertValueEqual(net.count(ItemResource.of(Items.GOLD_INGOT)), 10L, "10 gold left in the network");
                    h.assertValueEqual(net.count(ItemResource.of(Items.IRON_INGOT)), 50L, "piped iron stored");
                    h.assertValueEqual(net.count(ItemResource.of(Items.COBBLESTONE)), 5L, "piped cobblestone stored");
                })
                .thenSucceed();
    }

    /**
     * A stick pattern encoded with oak planks and substitutes allowed: short of oak, the job makes up the
     * difference with birch. With plenty of oak it uses only oak; without substitutes the same request is short.
     */
    private static void patternSubstitutes(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack oak = new ItemStack(Items.OAK_PLANKS);
        java.util.List<ItemStack> grid = java.util.List.of(oak, ItemStack.EMPTY, ItemStack.EMPTY, oak, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        var sticks = new dev.ironvault.crafting.PatternData(grid, new ItemStack(Items.STICK, 4), true);
        h.assertTrue(sticks.substitutes(), "pattern allows substitutes");
        var slots = dev.ironvault.crafting.Substitutes.slots(sticks, h.getLevel());
        h.assertTrue(slots.get(0).contains(ItemResource.of(Items.BIRCH_PLANKS)), "birch planks work in the oak slot");
        h.assertTrue(!slots.get(0).contains(ItemResource.of(Items.OAK_LOG)), "logs don't");
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(sticks));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemResource stick = ItemResource.of(Items.STICK);
        ItemResource oakRes = ItemResource.of(Items.OAK_PLANKS);
        ItemResource birch = ItemResource.of(Items.BIRCH_PLANKS);

        net.insert(oakRes, 10, false);
        net.insert(birch, 10, false);
        var plenty = net.plan(stick, 8, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plenty.isPossible(), "plenty of oak");
        h.assertValueEqual(plenty.reserve.get(oakRes), 4L, "only oak used while there is oak");
        h.assertTrue(!plenty.reserve.containsKey(birch), "no birch used while there is oak");
        net.extract(oakRes, 8, false);

        var strict = dev.ironvault.crafting.CraftingPlan.plan(stick, 12, net.resourceSnapshot(), net.patterns());
        h.assertTrue(!strict.isPossible(), "without substitutes, 2 oak planks can't make 12 sticks");
        var plan = net.plan(stick, 12, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "with substitutes the plan works");
        h.assertValueEqual(plan.reserve.get(oakRes), 2L, "the oak is used first");
        h.assertValueEqual(plan.reserve.get(birch), 4L, "birch makes up the rest");
        var job = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(stick), 12L, "12 sticks made");
            h.assertValueEqual(n.count(oakRes), 0L, "oak used up");
            h.assertValueEqual(n.count(birch), 6L, "4 birch used");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * A stick pattern encoded with oak planks and substitutes allowed, with only 2 oak planks stored and no pattern for
     * them, but a pattern for birch planks and birch logs in storage: the plan crafts birch planks for the rest of the
     * sticks, and the job makes them. Without substitutes the request is short.
     */
    private static void craftedSubstitutes(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack oak = new ItemStack(Items.OAK_PLANKS);
        ItemStack e = ItemStack.EMPTY;
        var sticks = new dev.ironvault.crafting.PatternData(java.util.List.of(oak, e, e, oak, e, e, e, e, e), new ItemStack(Items.STICK, 4), true);
        var birchPlanks = new dev.ironvault.crafting.PatternData(java.util.List.of(new ItemStack(Items.BIRCH_LOG), e, e, e, e, e, e, e, e),
                new ItemStack(Items.BIRCH_PLANKS, 4), false);
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(sticks));
        crafter.getPatterns().setItem(1, IronvaultGameTests.encoded(birchPlanks));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemResource stick = ItemResource.of(Items.STICK);
        ItemResource oakRes = ItemResource.of(Items.OAK_PLANKS);
        ItemResource birch = ItemResource.of(Items.BIRCH_PLANKS);
        ItemResource birchLog = ItemResource.of(Items.BIRCH_LOG);
        net.insert(birchLog, 3, false);
        net.insert(oakRes, 2, false);

        var strict = dev.ironvault.crafting.CraftingPlan.plan(stick, 16, net.resourceSnapshot(), net.patterns());
        h.assertTrue(!strict.isPossible(), "without substitutes, 2 oak planks can't make 16 sticks");
        var plan = net.plan(stick, 16, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "with substitutes, birch planks are crafted for the rest: " + plan.missing);
        h.assertValueEqual(plan.reserve.get(oakRes), 2L, "the stored oak is used first");
        h.assertValueEqual(plan.crafted.get(birch), 8L, "two crafts of birch planks for the 6 still needed");
        h.assertValueEqual(plan.reserve.get(birchLog), 2L, "from 2 birch logs");
        h.assertTrue(plan.memoryItems() >= 6 && plan.memoryItems() <= 8, "the birch planks wait in crafting memory: " + plan.memoryItems());
        var job = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(stick), 16L, "16 sticks made");
            h.assertValueEqual(n.count(oakRes), 0L, "oak used up");
            h.assertValueEqual(n.count(birch), 2L, "the 2 spare birch planks stored");
            h.assertValueEqual(n.count(birchLog), 1L, "one birch log left");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * Three layers: a Crafter (encoded exactly) needs a Crafting Table, whose pattern (oak planks, substitutes on) takes
     * any planks; the only planks pattern is Oak Log -> Oak Planks, and storage has acacia logs. Acacia planks are
     * crafted with the Acacia Planks recipe (the oak pattern's family) for the table. But acacia logs never make oak
     * planks, and acacia planks aren't craftable on their own.
     */
    private static void familySubstitutes(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack e = ItemStack.EMPTY;
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        ItemStack oak = new ItemStack(Items.OAK_PLANKS);
        var crafterBlock = new dev.ironvault.crafting.PatternData(java.util.List.of(iron, iron, iron, iron, new ItemStack(Items.CRAFTING_TABLE), iron,
                redstone, new ItemStack(Items.DROPPER), redstone), new ItemStack(Items.CRAFTER), false);
        var table = new dev.ironvault.crafting.PatternData(java.util.List.of(oak, oak, e, oak, oak, e, e, e, e), new ItemStack(Items.CRAFTING_TABLE), true);
        var planks = new dev.ironvault.crafting.PatternData(java.util.List.of(new ItemStack(Items.OAK_LOG), e, e, e, e, e, e, e, e),
                new ItemStack(Items.OAK_PLANKS, 4), false);
        h.assertTrue(crafterBlock.findRecipe(h.getLevel()).isPresent() && table.findRecipe(h.getLevel()).isPresent(), "the recipes exist");
        var family = dev.ironvault.crafting.RecipeFamily.siblings(planks, h.getLevel());
        h.assertTrue(family.stream().anyMatch(p -> p.output().is(Items.ACACIA_PLANKS) && p.inputs().get(0).is(net.minecraft.tags.ItemTags.ACACIA_LOGS)),
                "the oak planks recipe's family has acacia planks from acacia logs");
        h.assertTrue(family.stream().noneMatch(p -> p.output().is(Items.OAK_PLANKS)), "...and nothing else making oak planks");
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(crafterBlock));
        crafter.getPatterns().setItem(1, IronvaultGameTests.encoded(table));
        crafter.getPatterns().setItem(2, IronvaultGameTests.encoded(planks));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.IRON_INGOT), 5, false);
        net.insert(ItemResource.of(Items.REDSTONE), 2, false);
        net.insert(ItemResource.of(Items.DROPPER), 1, false);
        net.insert(ItemResource.of(Items.ACACIA_LOG), 2, false);
        ItemResource acaciaPlanks = ItemResource.of(Items.ACACIA_PLANKS);

        h.assertTrue(!net.patterns().containsKey(acaciaPlanks), "acacia planks don't show as craftable");
        h.assertTrue(!net.plan(acaciaPlanks, 4, net.resourceSnapshot(), net.patterns()).isPossible(), "nor can they be asked for");
        h.assertTrue(!net.plan(ItemResource.of(Items.OAK_PLANKS), 4, net.resourceSnapshot(), net.patterns()).isPossible(),
                "acacia logs don't make oak planks");
        var strict = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CRAFTER), 1, net.resourceSnapshot(), net.patterns());
        h.assertTrue(!strict.isPossible(), "without substitutes the Crafter needs oak");
        var plan = net.plan(ItemResource.of(Items.CRAFTER), 1, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "the table takes any planks, so acacia planks are made for it: " + plan.missing);
        h.assertValueEqual(plan.crafted.get(acaciaPlanks), 4L, "4 acacia planks");
        h.assertValueEqual(plan.reserve.get(ItemResource.of(Items.ACACIA_LOG)), 1L, "from one acacia log");
        var job = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.CRAFTER)), 1L, "the Crafter made");
            h.assertValueEqual(n.count(ItemResource.of(Items.ACACIA_LOG)), 1L, "one acacia log left");
            h.assertValueEqual(n.count(acaciaPlanks), 0L, "every acacia plank went into the table");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * A facade on the same side as a terminal is a frame around it: a click in the middle (over the terminal's plate)
     * is the terminal's, so it opens; a click on the frame is the facade's.
     */
    private static void facadeOverTerminal(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1);
        IronvaultGameTests.part(h, rel, net.minecraft.core.Direction.NORTH, dev.ironvault.bus.PartType.TERMINAL);
        var bus = h.getBlockEntity(rel, dev.ironvault.bus.CableBusBlockEntity.class);
        bus.setFacade(net.minecraft.core.Direction.NORTH, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        BlockPos abs = h.absolutePos(rel);
        var state = h.getLevel().getBlockState(abs);
        // On the north face (z = 0): the middle, and a corner of the frame
        var middle = dev.ironvault.bus.CableBusBlock.pick(bus, state, new net.minecraft.world.phys.Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ()));
        h.assertTrue(middle != null && middle.kind() == dev.ironvault.bus.CableBusBlock.Component.Kind.PART
                && middle.side() == net.minecraft.core.Direction.NORTH, "the terminal through the facade's hole: " + middle);
        var corner = dev.ironvault.bus.CableBusBlock.pick(bus, state, new net.minecraft.world.phys.Vec3(abs.getX() + 0.03, abs.getY() + 0.03, abs.getZ()));
        h.assertTrue(corner != null && corner.kind() == dev.ironvault.bus.CableBusBlock.Component.Kind.FACADE, "the facade's frame: " + corner);
        bus.setFacade(net.minecraft.core.Direction.SOUTH, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var south = dev.ironvault.bus.CableBusBlock.pick(bus, state, new net.minecraft.world.phys.Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 1));
        h.assertTrue(south != null && south.kind() == dev.ironvault.bus.CableBusBlock.Component.Kind.FACADE, "a facade with no part behind it is whole");
        h.succeed();
    }

    /**
     * A copy of an ingredient carrying other data stands in for it when the pattern allows substitutes: a red shulker
     * box pattern encoded with an empty shulker box takes a filled one (as a gold jetpack takes a charged iron jetpack),
     * and the box it makes keeps the contents. Without substitutes the filled box doesn't count.
     */
    private static void substituteWithData(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack e = ItemStack.EMPTY;
        var dye = new dev.ironvault.crafting.PatternData(java.util.List.of(new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.RED_DYE), e, e, e, e, e, e, e),
                new ItemStack(Items.RED_SHULKER_BOX), true);
        h.assertTrue(dye.findRecipe(h.getLevel()).isPresent(), "the dyeing recipe exists");
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(dye));
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        ItemStack filled = new ItemStack(Items.SHULKER_BOX);
        filled.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(new ItemStack(Items.DIAMOND, 5))));
        ItemResource filledRes = ItemResource.of(filled);
        nw.insert(filledRes, 1, false);
        nw.insert(ItemResource.of(Items.RED_DYE), 1, false);
        ItemResource red = ItemResource.of(Items.RED_SHULKER_BOX);

        var strict = dev.ironvault.crafting.CraftingPlan.plan(red, 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(!strict.isPossible(), "without substitutes, a filled box isn't the empty one encoded");
        var plan = nw.plan(red, 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(plan.isPossible(), "with substitutes, the filled box stands in: " + plan.missing);
        h.assertValueEqual(plan.reserve.get(filledRes), 1L, "the filled box is taken");
        var job = dev.ironvault.crafting.CraftingJob.start(plan, nw, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        ItemStack madeRed = new ItemStack(Items.RED_SHULKER_BOX);
        madeRed.set(net.minecraft.core.component.DataComponents.CONTAINER, filled.get(net.minecraft.core.component.DataComponents.CONTAINER));
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(madeRed)), 1L, "a red box with the diamonds still in it");
            h.assertValueEqual(n.count(filledRes), 0L, "the filled box was used");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * A furnace pattern encoded with cobbled deepslate, substitutes on, and only cobblestone in storage: the furnace is
     * made from cobblestone, asked for directly and as part of a blast furnace.
     */
    private static void furnaceFromCobblestone(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack d = new ItemStack(Items.COBBLED_DEEPSLATE);
        ItemStack e = ItemStack.EMPTY;
        var furnace = new dev.ironvault.crafting.PatternData(java.util.List.of(d, d, d, d, e, d, d, d, d), new ItemStack(Items.FURNACE), true);
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        ItemStack s = new ItemStack(Items.SMOOTH_STONE);
        var blast = new dev.ironvault.crafting.PatternData(java.util.List.of(i, i, i, i, new ItemStack(Items.FURNACE), i, s, s, s),
                new ItemStack(Items.BLAST_FURNACE), false);
        h.assertTrue(furnace.findRecipe(h.getLevel()).isPresent() && blast.findRecipe(h.getLevel()).isPresent(), "the recipes exist");
        var slots = dev.ironvault.crafting.Substitutes.slots(furnace, h.getLevel());
        h.assertTrue(!slots.isEmpty() && slots.get(0).contains(ItemResource.of(Items.COBBLESTONE)), "cobblestone works in a deepslate slot: " + slots);
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(furnace));
        crafter.getPatterns().setItem(1, IronvaultGameTests.encoded(blast));
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        nw.insert(ItemResource.of(Items.COBBLESTONE), 16, false);
        nw.insert(ItemResource.of(Items.IRON_INGOT), 5, false);
        nw.insert(ItemResource.of(Items.SMOOTH_STONE), 3, false);
        var direct = nw.plan(ItemResource.of(Items.FURNACE), 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(direct.isPossible(), "a furnace from cobblestone: missing " + direct.missing);
        h.assertValueEqual(direct.reserve.get(ItemResource.of(Items.COBBLESTONE)), 8L, "8 cobblestone");
        var layered = nw.plan(ItemResource.of(Items.BLAST_FURNACE), 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(layered.isPossible(), "a blast furnace, its furnace from cobblestone: missing " + layered.missing);
        var job = dev.ironvault.crafting.CraftingJob.start(layered, nw, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.BLAST_FURNACE)), 1L, "the blast furnace made");
            h.assertValueEqual(n.count(ItemResource.of(Items.COBBLESTONE)), 8L, "8 cobblestone used");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * The same furnace pattern with some cobbled deepslate stored, but not enough for a furnace, and plenty of
     * cobblestone: the deepslate goes in first and cobblestone makes up the rest, in one grid.
     */
    private static void furnaceFromMixedStone(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack d = new ItemStack(Items.COBBLED_DEEPSLATE);
        ItemStack e = ItemStack.EMPTY;
        var furnace = new dev.ironvault.crafting.PatternData(java.util.List.of(d, d, d, d, e, d, d, d, d), new ItemStack(Items.FURNACE), true);
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(furnace));
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        ItemResource deepslate = ItemResource.of(Items.COBBLED_DEEPSLATE);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        nw.insert(deepslate, 3, false);
        nw.insert(cobble, 16, false);
        var plan = nw.plan(ItemResource.of(Items.FURNACE), 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(plan.isPossible(), "3 deepslate and plenty of cobblestone make a furnace: missing " + plan.missing);
        h.assertValueEqual(plan.reserve.get(deepslate), 3L, "the 3 deepslate first");
        h.assertValueEqual(plan.reserve.get(cobble), 5L, "5 cobblestone for the rest");
        var two = nw.plan(ItemResource.of(Items.FURNACE), 2, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(two.isPossible(), "and two furnaces: missing " + two.missing);
        var job = dev.ironvault.crafting.CraftingJob.start(plan, nw, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.FURNACE)), 1L, "the furnace made");
            h.assertValueEqual(n.count(deepslate), 0L, "the deepslate used");
            h.assertValueEqual(n.count(cobble), 11L, "5 cobblestone used");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /**
     * The furnace one layer down, with some cobbled deepslate and enough cobblestone: inside a blast furnace, and inside
     * a recipe that takes cobblestone itself as well (so both layers draw on the same stone).
     */
    private static void nestedFurnaceFromMixedStone(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack d = new ItemStack(Items.COBBLED_DEEPSLATE);
        ItemStack e = ItemStack.EMPTY;
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        ItemStack s = new ItemStack(Items.SMOOTH_STONE);
        ItemStack c = new ItemStack(Items.COBBLESTONE);
        var furnace = new dev.ironvault.crafting.PatternData(java.util.List.of(d, d, d, d, e, d, d, d, d), new ItemStack(Items.FURNACE), true);
        var blast = new dev.ironvault.crafting.PatternData(java.util.List.of(i, i, i, i, new ItemStack(Items.FURNACE), i, s, s, s),
                new ItemStack(Items.BLAST_FURNACE), false);
        // An outer step that takes a furnace and 4 cobblestone (a processing pattern: only planned here)
        var outer = new dev.ironvault.crafting.PatternData(java.util.List.of(new ItemStack(Items.FURNACE), new ItemStack(Items.COBBLESTONE, 4)),
                new ItemStack(Items.LODESTONE), java.util.List.of(), true);
        crafter.getPatterns().setItem(0, IronvaultGameTests.encoded(furnace));
        crafter.getPatterns().setItem(1, IronvaultGameTests.encoded(blast));
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns =
                new java.util.HashMap<>(nw.patterns());
        patterns.put(ItemResource.of(Items.LODESTONE), java.util.List.of(outer));
        ItemResource deepslate = ItemResource.of(Items.COBBLED_DEEPSLATE);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        nw.insert(deepslate, 3, false);
        nw.insert(cobble, 9, false);
        nw.insert(ItemResource.of(Items.IRON_INGOT), 5, false);
        nw.insert(ItemResource.of(Items.SMOOTH_STONE), 3, false);

        var shared = nw.plan(ItemResource.of(Items.LODESTONE), 1, nw.resourceSnapshot(), patterns);
        h.assertTrue(shared.isPossible(), "3 deepslate + 9 cobblestone cover a furnace (8) and 4 more: missing " + shared.missing);
        h.assertValueEqual(shared.reserve.get(cobble), 9L, "all 9 cobblestone");
        h.assertValueEqual(shared.reserve.get(deepslate), 3L, "and the 3 deepslate");

        var blastPlan = nw.plan(ItemResource.of(Items.BLAST_FURNACE), 1, nw.resourceSnapshot(), nw.patterns());
        h.assertTrue(blastPlan.isPossible(), "a blast furnace, its furnace from 3 deepslate and 5 cobblestone: missing " + blastPlan.missing);
        var job = dev.ironvault.crafting.CraftingJob.start(blastPlan, nw, null);
        h.assertTrue(job != null, "job started");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.BLAST_FURNACE)), 1L, "the blast furnace made");
            h.assertValueEqual(n.count(deepslate), 0L, "the deepslate used");
            h.assertValueEqual(n.count(cobble), 4L, "5 cobblestone used");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /** A facade is a sturdy face, as the block it looks like: a ladder holds on it, and drops when the facade comes off. */
    private static void ladderOnFacade(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1);
        h.setBlock(rel, ModBlocks.CABLE.get());
        var bus = h.getBlockEntity(rel, dev.ironvault.bus.CableBusBlockEntity.class);
        BlockPos abs = h.absolutePos(rel);
        BlockPos ladderRel = rel.north();
        // A ladder north of the cable, hanging on its north face
        var ladder = net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.NORTH);
        h.assertTrue(!h.getLevel().getBlockState(abs).isFaceSturdy(h.getLevel(), abs, net.minecraft.core.Direction.NORTH),
                "a bare cable has no face to hang on");
        h.assertTrue(!ladder.canSurvive(h.getLevel(), h.absolutePos(ladderRel)), "so no ladder");
        bus.setFacade(net.minecraft.core.Direction.NORTH, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(h.getLevel().getBlockState(abs).isFaceSturdy(h.getLevel(), abs, net.minecraft.core.Direction.NORTH), "a facade is sturdy");
        h.assertTrue(ladder.canSurvive(h.getLevel(), h.absolutePos(ladderRel)), "a ladder can hang on it");
        h.setBlock(ladderRel, ladder);
        bus.setFacade(net.minecraft.core.Direction.NORTH, null);
        h.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.LADDER, ladderRel);
        h.succeed();
    }

    /**
     * A Network Lock keeps its network to its owner and the players they trust; a stranger can't cable into
     * it, and the owner can't cable it into a stranger's devices (that would lock the stranger out of them).
     */
    private static void networkLock(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        java.util.UUID owner = java.util.UUID.randomUUID();
        java.util.UUID friend = java.util.UUID.randomUUID();
        java.util.UUID stranger = java.util.UUID.randomUUID();
        var trust = dev.ironvault.security.TrustData.get(server);
        StorageNetwork net = diskNetwork(h);
        h.assertTrue(dev.ironvault.security.NetworkAccess.lockOwners(net).isEmpty(), "no lock yet");
        h.assertTrue(dev.ironvault.security.NetworkAccess.allowed(server, stranger, dev.ironvault.security.NetworkAccess.lockOwners(net)),
                "an unlocked network is open to everyone");

        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.NETWORK_LOCK.get());
        var lock = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.security.NetworkLockBlockEntity.class);
        dev.ironvault.security.NetworkAccess.setOwner(lock, owner);
        net = network(h, new BlockPos(0, 1, 0));
        var owners = dev.ironvault.security.NetworkAccess.lockOwners(net);
        h.assertValueEqual(owners, java.util.Set.of(owner), "the lock's owner");
        h.assertTrue(dev.ironvault.security.NetworkAccess.allowed(server, owner, owners), "the owner may use it");
        h.assertTrue(!dev.ironvault.security.NetworkAccess.allowed(server, friend, owners), "others may not");
        trust.trust(owner, friend, dev.ironvault.security.TrustData.Role.USER);
        h.assertValueEqual(dev.ironvault.security.NetworkAccess.access(server, friend, owners), dev.ironvault.security.TrustData.Role.USER,
                "a user");
        h.assertTrue(!dev.ironvault.security.NetworkAccess.allowed(server, friend, owners), "a user may not change the network");
        h.assertTrue(dev.ironvault.security.NetworkAccess.access(server, stranger, owners) == null, "a stranger has no access at all");

        // A cable placed against the locked network
        BlockPos cable = new BlockPos(0, 1, 2);
        h.setBlock(cable, ModBlocks.CABLE.get());
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(cable), stranger) != null,
                "a stranger can't build onto it");
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(cable), friend) != null,
                "nor can a user");
        trust.trust(owner, friend, dev.ironvault.security.TrustData.Role.ADMIN);
        h.assertTrue(dev.ironvault.security.NetworkAccess.allowed(server, friend, owners), "an admin may change it");
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(cable), friend) == null,
                "and build onto it");

        // The stranger's own drive nearby; a cable joining it to the locked network would lock them out of it
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.DISK_DRIVE.get());
        dev.ironvault.security.NetworkAccess.setOwner(h.getBlockEntity(new BlockPos(3, 1, 0), net.minecraft.world.level.block.entity.BlockEntity.class), stranger);
        BlockPos joint = new BlockPos(2, 1, 0);
        h.setBlock(joint, ModBlocks.CABLE.get());
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(joint), owner) != null,
                "the owner can't take over the stranger's drive");
        trust.trust(owner, stranger, dev.ironvault.security.TrustData.Role.USER);
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(joint), owner) != null,
                "as a user the stranger would still lose control of their drive");
        trust.trust(owner, stranger, dev.ironvault.security.TrustData.Role.ADMIN);
        h.assertTrue(dev.ironvault.security.NetworkAccess.placementProblem(level, h.absolutePos(joint), owner) == null,
                "as an admin the stranger keeps full access, so the cable may join them");
        trust.untrust(owner, stranger);
        trust.untrust(owner, friend);
        h.assertTrue(!dev.ironvault.security.NetworkAccess.allowed(server, friend, owners), "untrusted again");
        h.succeed();
    }

    /** The Open Wireless Terminal key finds a linked terminal anywhere in the inventory and opens it where it is. */
    private static void wirelessTerminalKey(GameTestHelper h) {
        var player = IronvaultGameTests.wirelessPlayer(h, ModItems.UNIVERSAL_CARD.get());
        var inv = player.getInventory();
        int from = inv.getSelectedSlot();
        ItemStack terminal = inv.getItem(from);
        inv.setItem(from, ItemStack.EMPTY);
        inv.setItem(20, terminal);
        inv.setItem(2, new ItemStack(ModItems.WIRELESS_TERMINAL.get()));
        var found = dev.ironvault.item.WirelessTerminalItem.findTerminal(player);
        h.assertTrue(found != null && found.inventorySlot() == 20, "the linked one in the backpack, not the unlinked one");
        var host = dev.ironvault.item.WirelessTerminalItem.universalHost(player, found);
        h.assertTrue(host != null, "it opens where it is");
        var menu = (dev.ironvault.menu.CraftingTerminalMenu) host.createShownMenu(1, inv, java.util.List.of());
        menu.clicked(menu.playerSlotStart() + 11, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        h.assertTrue(menu.getCarried().isEmpty() && inv.getItem(20).is(ModItems.WIRELESS_TERMINAL.get()), "and can't be moved while open");
        host.setTab(dev.ironvault.menu.TerminalKind.PATTERN);
        h.assertValueEqual(inv.getItem(20).get(dev.ironvault.setup.ModComponents.TERMINAL_TAB.get()), dev.ironvault.menu.TerminalKind.PATTERN,
                "its settings are kept on the item in that slot");
        h.succeed();
    }

    /**
     * Smelting ore makes raw iron and (as encoded) a gravel byproduct; refining needs raw iron and gravel. With no
     * gravel stored, the plan counts on the byproduct, and the job keeps it when it comes back.
     */
    private static void plannerUsesByproducts(GameTestHelper h) {
        var ore = ItemResource.of(Items.IRON_ORE);
        var raw = ItemResource.of(Items.RAW_IRON);
        var gravel = ItemResource.of(Items.GRAVEL);
        var ingot = ItemResource.of(Items.IRON_INGOT);
        var crush = dev.ironvault.crafting.PatternData.processing(java.util.List.of(new ItemStack(Items.IRON_ORE)),
                java.util.List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.GRAVEL)));
        var refine = dev.ironvault.crafting.PatternData.processing(java.util.List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.GRAVEL)),
                java.util.List.of(new ItemStack(Items.IRON_INGOT)));
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns =
                java.util.Map.of(raw, java.util.List.of(crush), ingot, java.util.List.of(refine));
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ingot, 3, java.util.Map.of(ore, 5L), patterns);
        h.assertTrue(plan.isPossible(), "the byproduct covers the gravel");
        h.assertValueEqual(plan.fromByproducts.get(gravel), 3L, "3 gravel from the byproduct");
        h.assertTrue(!plan.reserve.containsKey(gravel) && !plan.missing.containsKey(gravel), "none from storage, none missing");
        h.assertValueEqual(plan.reserve.get(ore), 3L, "3 ore");
        h.assertTrue(plan.memoryItems() >= 6, "memory holds the raw iron and the gravel");

        // Some gravel in storage: byproducts are still used first, so storage keeps its gravel
        var withGravel = dev.ironvault.crafting.CraftingPlan.plan(ingot, 3, java.util.Map.of(ore, 5L, gravel, 10L), patterns);
        h.assertTrue(!withGravel.reserve.containsKey(gravel), "stored gravel is left alone");

        // A byproduct a step makes after the step that needs it can't help
        var late = dev.ironvault.crafting.PatternData.processing(java.util.List.of(new ItemStack(Items.IRON_INGOT)),
                java.util.List.of(new ItemStack(Items.IRON_NUGGET, 9), new ItemStack(Items.GRAVEL)));
        var nugget = ItemResource.of(Items.IRON_NUGGET);
        var lateSet = new java.util.HashMap<>(patterns);
        lateSet.put(nugget, java.util.List.of(late));
        lateSet.put(raw, java.util.List.of(dev.ironvault.crafting.PatternData.processing(java.util.List.of(new ItemStack(Items.IRON_ORE)),
                java.util.List.of(new ItemStack(Items.RAW_IRON)))));
        var noHelp = dev.ironvault.crafting.CraftingPlan.plan(nugget, 9, java.util.Map.of(ore, 5L), lateSet);
        h.assertTrue(!noHelp.isPossible() && noHelp.missing.containsKey(gravel), "gravel made last doesn't feed the earlier refining");

        // The job keeps byproducts it counts on when they enter the network, and no more
        StorageNetwork net = diskNetwork(h);
        net.insert(ore, 5, false);
        var job = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        h.assertTrue(job != null, "job started");
        var memory = dev.ironvault.crafting.CraftingMemory.NONE;
        h.assertValueEqual(job.credit(gravel, 5, true, memory, net), 3L, "it would keep 3 gravel");
        h.assertValueEqual(job.credit(gravel, 2, false, memory, net), 2L, "keeps 2");
        h.assertValueEqual(job.credit(gravel, 2, false, memory, net), 1L, "then 1 more");
        h.assertValueEqual(job.credit(gravel, 2, false, memory, net), 0L, "then none");
        h.succeed();
    }

    /** An idle Autocrafter works on a busy one's job on the same network, and says what it's making. */
    private static void autocraftersShareAJob(GameTestHelper h) {
        var busy = IronvaultGameTests.craftingSetup(h, 20);
        h.setBlock(new BlockPos(1, 2, 0), ModBlocks.AUTOCRAFTER.get());
        var idle = h.getBlockEntity(new BlockPos(1, 2, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        var plan = net.plan(ItemResource.of(Items.OAK_PLANKS), 64, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan is possible");
        busy.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        boolean[] helped = {false};
        boolean[] named = {false};
        h.onEachTick(() -> {
            helped[0] |= idle.isHelping();
            named[0] |= ItemResource.of(Items.OAK_PLANKS).equals(idle.helpStep()) && ItemResource.of(Items.OAK_PLANKS).equals(idle.helpTarget());
        });
        h.succeedWhen(() -> {
            h.assertTrue(helped[0], "the idle Autocrafter helped");
            h.assertTrue(named[0], "it said which step and job it was helping with");
            h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_PLANKS)), 64L, "64 planks");
            h.assertValueEqual(busy.queueSize(), 0, "job finished");
            h.assertTrue(!idle.isHelping() || busy.queueSize() == 0, "helping stops with the job");
        });
    }

    /**
     * A job's steps run side by side on several Autocrafters: while the current step waits (here a charcoal step with no
     * machine to run it), a lone regular Autocrafter does nothing more, but a spare one works on a later step whose
     * ingredients are in hand.
     */
    private static void helpersRunStepsSideBySide(GameTestHelper h) {
        IronvaultGameTests.craftingSetup(h, 0);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        var log = ItemResource.of(Items.OAK_LOG);
        var planks = ItemResource.of(Items.OAK_PLANKS);
        var charcoal = ItemResource.of(Items.CHARCOAL);
        var stick = ItemResource.of(Items.STICK);
        var torch = ItemResource.of(Items.TORCH);
        net.insert(log, 64, false);
        net.insert(planks, 64, false);
        var A = Items.AIR;
        var burn = dev.ironvault.crafting.PatternData.processing(java.util.List.of(new ItemStack(Items.OAK_LOG)),
                java.util.List.of(new ItemStack(Items.CHARCOAL)));
        var sticks = dev.ironvault.crafting.PatternItem.data(IronvaultGameTests.pattern(Items.STICK, 4, Items.OAK_PLANKS, A, A, Items.OAK_PLANKS, A, A, A, A, A));
        var torches = dev.ironvault.crafting.PatternItem.data(IronvaultGameTests.pattern(Items.TORCH, 4, Items.CHARCOAL, A, A, Items.STICK, A, A, A, A, A));
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns =
                java.util.Map.of(charcoal, java.util.List.of(burn), stick, java.util.List.of(sticks), torch, java.util.List.of(torches));
        var plan = dev.ironvault.crafting.CraftingPlan.plan(torch, 32, net.resourceSnapshot(), patterns);
        h.assertTrue(plan.isPossible(), "the torches can be planned");
        h.assertTrue(plan.steps.getFirst().pattern().processing(), "the charcoal step comes first");
        int stickStep = -1;
        for (int i = 0; i < plan.steps.size(); i++) if (plan.steps.get(i).pattern().mainOutput().equals(stick)) stickStep = i;
        h.assertTrue(stickStep > 0, "the sticks come after the charcoal");
        var memory = dev.ironvault.crafting.CraftingMemory.NONE;

        var alone = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        int[] worked = alone.tick(h.getLevel(), net, java.util.List.of(new dev.ironvault.crafting.CraftingJob.Worker(2, 1)), memory);
        h.assertValueEqual(alone.status(), dev.ironvault.crafting.CraftingJob.STATUS_NO_MACHINE, "the charcoal step has no machine");
        h.assertValueEqual(worked[0], -1, "the lone Autocrafter did nothing");
        h.assertValueEqual(alone.step(stickStep).done(), 0, "so the sticks wait");

        var shared = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        worked = shared.tick(h.getLevel(), net, java.util.List.of(new dev.ironvault.crafting.CraftingJob.Worker(2, 1),
                new dev.ironvault.crafting.CraftingJob.Worker(2, 1)), memory);
        h.assertValueEqual(worked[1], stickStep, "the helper took the stick step");
        h.assertValueEqual(shared.step(stickStep).done(), 2, "and made two batches of sticks");
        h.assertValueEqual(shared.helpers(), 0, "helpers are only counted by an Autocrafter's operation");

        // Two helpers on a long step add their crafts to it
        net.insert(log, 64, false);
        var planksPlan = dev.ironvault.crafting.CraftingPlan.plan(planks, 64, net.resourceSnapshot(),
                java.util.Map.of(planks, java.util.List.of(dev.ironvault.crafting.PatternItem.data(
                        IronvaultGameTests.pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG, A, A, A, A, A, A, A, A)))));
        var big = dev.ironvault.crafting.CraftingJob.start(planksPlan, net, null);
        big.tick(h.getLevel(), net, java.util.List.of(new dev.ironvault.crafting.CraftingJob.Worker(2, 1),
                new dev.ironvault.crafting.CraftingJob.Worker(2, 1), new dev.ironvault.crafting.CraftingJob.Worker(2, 1)), memory);
        h.assertValueEqual(big.step(0).done(), 6, "three Autocrafters craft three times as much");
        h.succeed();
    }

    /** A job waiting in a busy Autocrafter's queue moves to a spare one, so the two run side by side. */
    private static void queuedJobMovesToSpareAutocrafter(GameTestHelper h) {
        var busy = IronvaultGameTests.craftingSetup(h, 40);
        h.setBlock(new BlockPos(1, 2, 0), ModBlocks.AUTOCRAFTER.get());
        var spare = h.getBlockEntity(new BlockPos(1, 2, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        var planks = ItemResource.of(Items.OAK_PLANKS);
        for (int i = 0; i < 2; i++) {
            var plan = net.plan(planks, 64, net.resourceSnapshot(), net.patterns());
            h.assertTrue(plan.isPossible(), "plan " + i + " is possible");
            busy.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        }
        h.assertValueEqual(busy.queueSize(), 2, "both jobs start in one Autocrafter");
        boolean[] moved = {false};
        h.onEachTick(() -> moved[0] |= spare.queueSize() == 1 && busy.queueSize() == 1);
        h.succeedWhen(() -> {
            h.assertTrue(moved[0], "the queued job moved to the spare Autocrafter");
            h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(planks), 128L, "both jobs made their planks");
            h.assertValueEqual(busy.queueSize() + spare.queueSize(), 0, "both jobs finished");
        });
    }

    /**
     * The tiers past Stellar hold 4 and 16 times as much (a Cosmic Fluid Disk's millibuckets need a long), and the
     * circuit recipes and the chips that use them all load.
     */
    private static void galacticAndCosmicDisks(GameTestHelper h) {
        h.assertValueEqual(dev.ironvault.storage.DiskTier.GALACTIC.capacity(), 4_194_304L, "a Galactic disk holds 4M");
        h.assertValueEqual(dev.ironvault.storage.DiskTier.COSMIC.capacity(), 16_777_216L, "a Cosmic disk holds 16M");
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 0));
        var drive = h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
        drive.getDisks().setItem(1, new ItemStack(ModItems.COSMIC_FLUID_DISK.get()));
        StorageNetwork storage = network(h, new BlockPos(0, 1, 0));
        var cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(storage.insert(cobble, 16_000_000, false), 16_000_000L, "16 million items fit");
        h.assertValueEqual(storage.insert(cobble, 1_000_000, false), 777_216L, "and no more than the disk holds");
        var water = net.minecraft.world.level.material.Fluids.WATER;
        long buckets = 16_000_000L * 1000;
        h.assertValueEqual(storage.insertFluid(net.neoforged.neoforge.transfer.fluid.FluidResource.of(water), buckets, false), buckets,
                "16 million buckets fit");
        var recipes = h.getLevel().getServer().getRecipeManager();
        for (String id : java.util.List.of("advanced_vault_circuit", "stellar_vault_circuit", "gold_storage_chip", "diamond_storage_chip",
                "netherite_storage_chip", "stellar_storage_chip", "galactic_storage_chip", "cosmic_storage_chip", "galactic_storage_disk",
                "cosmic_fluid_disk", "advanced_disk_drive", "advanced_interface", "autocrafter_upgrade_kit", "dimensional_upgrade",
                "advanced_wireless_hub", "advanced_wireless_client")) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.RECIPE, dev.ironvault.Ironvault.id(id));
            h.assertTrue(recipes.byKey(key).isPresent(), "the " + id + " recipe loads");
        }
        // The advanced tier takes no end-game materials (0.8)
        for (String id : java.util.List.of("autocrafter_upgrade_kit", "advanced_wireless_hub", "advanced_wireless_client")) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.RECIPE, dev.ironvault.Ironvault.id(id));
            var recipe = recipes.byKey(key).orElseThrow().value();
            for (var ingredient : recipe.placementInfo().ingredients()) {
                for (var item : new net.minecraft.world.item.Item[]{Items.NETHER_STAR, Items.END_CRYSTAL, Items.NETHERITE_INGOT}) {
                    h.assertFalse(ingredient.test(new ItemStack(item)), "the " + id + " recipe takes no " + item);
                }
            }
        }
        h.succeed();
    }

    /**
     * A part with no cable in its space joins the network only through the block it's mounted on. A Crafting Terminal
     * on a cable above a Vault Chest joins it; take the cable out and the terminal, left on the side of an empty space,
     * doesn't. Mounted on the chest itself, a terminal joins it. A world saved before this rule gives such a part the
     * cable it was relying on, so nothing goes offline.
     */
    private static void lonePartJoinsOnlyWhereMounted(GameTestHelper h) {
        BlockPos vault = new BlockPos(1, 1, 1);
        BlockPos above = new BlockPos(1, 2, 1);
        h.setBlock(vault, ModBlocks.VAULT_CHEST.get());
        IronvaultGameTests.part(h, above, Direction.NORTH, dev.ironvault.bus.PartType.CRAFTING_TERMINAL);
        h.assertTrue(network(h, above) == network(h, vault), "on a cable, the terminal joins the chest below");
        var bus = h.getBlockEntity(above, dev.ironvault.bus.CableBusBlockEntity.class);
        bus.setCore(false);
        h.assertTrue(network(h, above) != network(h, vault), "with the cable taken out, it doesn't");

        BlockPos side = new BlockPos(2, 1, 1);
        IronvaultGameTests.lonePart(h, side, Direction.WEST, dev.ironvault.bus.PartType.TERMINAL);
        h.assertTrue(network(h, side) == network(h, vault), "mounted on the chest itself, a terminal joins it");

        // The terminal above, as a world from before the rule saved it, gets its cable back on its first tick
        var registries = h.getLevel().registryAccess();
        CompoundTag saved = bus.saveWithoutMetadata(registries);
        saved.remove("connections");
        bus.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        bus.serverTick();
        h.assertTrue(bus.hasCore(), "an older world's part next to the network gets a cable");
        h.assertTrue(network(h, above) == network(h, vault), "so it stays joined");
        h.succeed();
    }

    /** What is on a disk, by its id (empty if it was never used). */
    static java.util.Map<ItemResource, Long> onDisk(GameTestHelper h, ItemStack disk) {
        java.util.UUID id = disk.get(dev.ironvault.setup.ModComponents.DISK_ID.get());
        var inv = id == null ? null : dev.ironvault.storage.DiskSavedData.get(h.getLevel().getServer()).find(id);
        return inv == null ? java.util.Map.of() : inv.contents();
    }

    static dev.ironvault.workbench.DiskWorkbenchBlockEntity workbench(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, ModBlocks.DISK_WORKBENCH.get());
        return h.getBlockEntity(pos, dev.ironvault.workbench.DiskWorkbenchBlockEntity.class);
    }

    /**
     * A disk's own filter, set in a Disk Workbench: it only takes what the filter allows, an allow list makes it the first
     * place its items go, and in an Advanced Disk Drive the drive's filter applies as well (both must allow).
     */
    private static void diskFilters(GameTestHelper h) {
        var bench = workbench(h, new BlockPos(2, 1, 2));
        var cobble = ItemResource.of(Items.COBBLESTONE);
        var dirt = ItemResource.of(Items.DIRT);
        ItemStack cobbleDisk = new ItemStack(ModItems.COPPER_DISK.get());
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK, cobbleDisk);
        bench.setFilterSlot(0, new ItemStack(Items.COBBLESTONE));
        cobbleDisk = bench.slots().removeItemNoUpdate(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK);
        var filter = dev.ironvault.storage.DiskFilter.of(cobbleDisk);
        h.assertTrue(filter.whitelist() && filter.listed(cobble) && !filter.listed(dirt), "the disk allows cobblestone only");

        // In a drive after a plain disk, it still gets the cobblestone first, and nothing else
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 0));
        var drive = h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        ItemStack plain = new ItemStack(ModItems.COPPER_DISK.get());
        drive.getDisks().setItem(0, plain);
        drive.getDisks().setItem(1, cobbleDisk);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(net.insert(cobble, 100, false), 100L, "cobblestone goes in");
        h.assertValueEqual(net.insert(dirt, 50, false), 50L, "and dirt");
        h.assertValueEqual(onDisk(h, drive.getDisks().getItem(1)).getOrDefault(cobble, 0L), 100L, "the cobblestone went to its disk");
        h.assertTrue(!onDisk(h, drive.getDisks().getItem(1)).containsKey(dirt), "the dirt didn't");
        h.assertValueEqual(onDisk(h, drive.getDisks().getItem(0)).getOrDefault(dirt, 0L), 50L, "it went to the plain disk");

        // A block list keeps things out
        ItemStack noDirt = new ItemStack(ModItems.COPPER_DISK.get());
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK, noDirt);
        bench.setFilterSlot(3, new ItemStack(Items.DIRT));
        bench.toggleWhitelist();
        noDirt = bench.slots().removeItemNoUpdate(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK);
        h.assertTrue(!dev.ironvault.storage.DiskFilter.of(noDirt).accepts(dirt) && dev.ironvault.storage.DiskFilter.of(noDirt).accepts(cobble),
                "a block list refuses what it lists");

        // In an Advanced Disk Drive, both filters have to let a thing in
        h.setBlock(new BlockPos(0, 1, 3), ModBlocks.ADVANCED_DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 3));
        var advanced = h.getBlockEntity(new BlockPos(0, 1, 3), dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        ItemStack another = cobbleDisk.copy();
        another.remove(dev.ironvault.setup.ModComponents.DISK_ID.get());
        advanced.getDisks().setItem(0, another);
        advanced.filter().setItem(0, new ItemStack(Items.DIRT));
        StorageNetwork second = network(h, new BlockPos(0, 1, 3));
        h.assertValueEqual(second.insert(dirt, 5, false), 0L, "the drive lets dirt in, but the disk doesn't");
        h.assertValueEqual(second.insert(cobble, 5, false), 0L, "the disk lets cobblestone in, but the drive doesn't");
        advanced.filter().setItem(1, new ItemStack(Items.COBBLESTONE));
        h.assertValueEqual(second.insert(cobble, 5, false), 5L, "once both allow it, it goes in");

        // The filter shows on the disk's tooltip, and "from contents" lists what a disk holds
        java.util.List<Component> lines = new java.util.ArrayList<>();
        dev.ironvault.item.StorageDiskItem.filterLine(cobbleDisk, lines::add);
        h.assertTrue(lines.size() == 1, "the disk's tooltip mentions its filter");
        ItemStack full = drive.getDisks().removeItemNoUpdate(0);
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK, full);
        bench.filterFromContents();
        var fromContents = dev.ironvault.storage.DiskFilter.of(bench.disk());
        h.assertTrue(fromContents.whitelist() && fromContents.listed(dirt) && fromContents.count() == 1, "from contents lists the dirt it holds");
        bench.clearFilter();
        h.assertTrue(dev.ironvault.storage.DiskFilter.of(bench.disk()).isEmpty(), "clear empties the list");
        h.succeed();
    }

    /** A Disk Workbench moves a disk's contents to another, as much as fits, and says when it can't. */
    private static void diskWorkbenchMovesContents(GameTestHelper h) {
        var bench = workbench(h, new BlockPos(2, 1, 2));
        var cobble = ItemResource.of(Items.COBBLESTONE);
        var dirt = ItemResource.of(Items.DIRT);
        StorageNetwork net = diskNetwork(h);
        var drive = h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        net.insert(cobble, 2000, false);
        net.insert(dirt, 30, false);
        ItemStack iron = drive.getDisks().removeItemNoUpdate(0);
        int DISK = dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK;
        int TARGET = dev.ironvault.workbench.DiskWorkbenchBlockEntity.TARGET;

        bench.slots().setItem(DISK, iron);
        var none = bench.moveContents();
        h.assertTrue(none.outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.NO_DISK, "no target, no move");

        // A copper disk takes 1,024 of the 2,030
        bench.slots().setItem(TARGET, new ItemStack(ModItems.COPPER_DISK.get()));
        var partly = bench.moveContents();
        h.assertTrue(partly.outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.PARTLY, "only part fits");
        h.assertValueEqual(partly.items(), 1024L, "1,024 moved");
        h.assertValueEqual(partly.itemsLeft(), 1006L, "1,006 left behind");
        long onIron = onDisk(h, bench.disk()).values().stream().mapToLong(Long::longValue).sum();
        long onCopper = onDisk(h, bench.slots().getItem(TARGET)).values().stream().mapToLong(Long::longValue).sum();
        h.assertValueEqual(onIron + onCopper, 2030L, "nothing lost or made");
        h.assertValueEqual(bench.slots().getItem(TARGET).get(dev.ironvault.setup.ModComponents.DISK_USAGE.get()).used(), 1024L,
                "the target's tooltip count is up to date");

        // Into a disk that refuses cobblestone, only the dirt moves
        ItemStack picky = new ItemStack(ModItems.IRON_DISK.get());
        dev.ironvault.storage.DiskFilter.set(picky, dev.ironvault.storage.DiskFilter.NONE.withSlot(0, new ItemStack(Items.DIRT)));
        bench.slots().setItem(TARGET, picky);
        var filtered = bench.moveContents();
        h.assertValueEqual(onDisk(h, picky).getOrDefault(dirt, 0L), onDisk(h, picky).values().stream().mapToLong(Long::longValue).sum(),
                "the filtered disk took only dirt");
        h.assertTrue(!onDisk(h, picky).containsKey(cobble), "no cobblestone");
        h.assertTrue(filtered.items() >= 0, "moved what it could");
        var again = bench.moveContents();
        h.assertTrue(again.outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.NOTHING_FIT, "then nothing more fits");

        // Kinds, the same disk, and an empty disk
        bench.slots().setItem(TARGET, new ItemStack(ModItems.COPPER_FLUID_DISK.get()));
        h.assertTrue(bench.moveContents().outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.KINDS_DIFFER,
                "items don't go to a fluid disk");
        bench.slots().setItem(TARGET, bench.disk().copy());
        h.assertTrue(bench.moveContents().outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.SAME_DISK,
                "a copy is the same disk");
        bench.slots().setItem(DISK, new ItemStack(ModItems.COPPER_DISK.get()));
        bench.slots().setItem(TARGET, new ItemStack(ModItems.COPPER_DISK.get()));
        h.assertTrue(bench.moveContents().outcome() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.EMPTY, "an empty disk has nothing to move");
        h.succeed();
    }

    /** How much of {@code resource} sits on a drive's own disks. */
    private static long stored(dev.ironvault.block.entity.DiskDriveBlockEntity drive, ItemResource resource) {
        java.util.Map<ItemResource, Long> out = new java.util.HashMap<>();
        drive.provideStorages(s -> s.collect(out));
        return out.getOrDefault(resource, 0L);
    }

    /**
     * Disk Drive settings: priority picks the drive that fills first, an allow list keeps a drive to listed items and
     * a block list keeps them out, Exact tells a named diamond from a plain one, and void excess destroys listed
     * overflow once the drive is full instead of letting it spill into the other drive. The settings survive a reload.
     */
    private static void diskDriveSettings(GameTestHelper h) {
        BlockPos aPos = new BlockPos(0, 1, 0);
        BlockPos bPos = new BlockPos(1, 1, 0);
        h.setBlock(aPos, ModBlocks.ADVANCED_DISK_DRIVE.get());
        h.setBlock(bPos, ModBlocks.ADVANCED_DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        var a = h.getBlockEntity(aPos, dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        var b = h.getBlockEntity(bPos, dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        a.getDisks().setItem(0, new ItemStack(ModItems.COPPER_DISK.get())); // 1,024 items
        b.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        StorageNetwork net = network(h, aPos);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        ItemResource dirt = ItemResource.of(Items.DIRT);
        ItemResource sand = ItemResource.of(Items.SAND);
        ItemResource gravel = ItemResource.of(Items.GRAVEL);
        ItemResource diamond = ItemResource.of(Items.DIAMOND);

        h.assertValueEqual(a.priority(), 10, "drives start at priority 10");
        b.setPriority(20);
        net.insert(dirt, 10, false);
        h.assertValueEqual(stored(b, dirt), 10L, "the higher priority drive fills first");

        a.setPriority(30);
        a.filter().setItem(0, new ItemStack(Items.COBBLESTONE));
        net.insert(cobble, 10, false);
        net.insert(sand, 10, false);
        h.assertValueEqual(stored(a, cobble), 10L, "a listed item goes to the allow-list drive");
        h.assertValueEqual(stored(a, sand), 0L, "an unlisted item is kept out");
        h.assertValueEqual(stored(b, sand), 10L, "and goes to the other drive");

        a.filter().toggleWhitelist();
        net.insert(gravel, 10, false);
        net.insert(cobble, 5, false);
        h.assertValueEqual(stored(a, gravel), 10L, "a block list lets other items in");
        h.assertValueEqual(stored(b, cobble), 5L, "and keeps listed ones out, even ones it already holds");
        a.filter().toggleVoid();
        h.assertTrue(!a.filter().voids(), "a block list never voids");
        a.filter().toggleVoid();
        a.filter().toggleWhitelist();

        ItemStack named = new ItemStack(Items.DIAMOND);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Shiny"));
        a.filter().setItem(1, named);
        net.insert(diamond, 2, false);
        h.assertValueEqual(stored(a, diamond), 2L, "without Exact, a named diamond lists every diamond");
        a.filter().toggleExact();
        net.insert(diamond, 3, false);
        net.insert(ItemResource.of(named), 1, false);
        h.assertValueEqual(stored(b, diamond), 3L, "with Exact, a plain diamond is not listed");
        h.assertValueEqual(stored(a, ItemResource.of(named)), 1L, "the named diamond still is");

        // A holds 10 cobblestone, 10 gravel, 2 diamonds and 1 named diamond: 1,001 more fit.
        a.filter().toggleVoid();
        h.assertTrue(a.filter().voids(), "void excess on");
        h.assertValueEqual(net.insert(cobble, 1100, false), 1100L, "overflow is accepted");
        h.assertValueEqual(stored(a, cobble), 1011L, "the drive fills up first");
        h.assertValueEqual(stored(b, cobble), 5L, "the rest is destroyed, not sent to the other drive");
        net.insert(sand, 5, false);
        h.assertValueEqual(stored(b, sand), 15L, "unlisted items are never voided");
        a.filter().toggleVoid();
        net.insert(cobble, 10, false);
        h.assertValueEqual(stored(b, cobble), 15L, "with void off, overflow goes to the other drive");

        var registries = h.getLevel().registryAccess();
        CompoundTag saved = a.saveWithoutMetadata(registries);
        var restored = new dev.ironvault.block.entity.DiskDriveBlockEntity(h.absolutePos(aPos), a.getBlockState());
        restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        h.assertValueEqual(restored.priority(), 30, "priority saved");
        h.assertTrue(restored.filter().isWhitelist() && restored.filter().isExact() && !restored.filter().voidsExcess(), "modes saved");
        h.assertTrue(restored.filter().items().getItem(0).is(Items.COBBLESTONE), "filter saved");

        // A plain Disk Drive holds 10 disks and has no settings; the advanced one holds 20, two to a front bay
        BlockPos cPos = new BlockPos(0, 1, 1);
        h.setBlock(cPos, ModBlocks.DISK_DRIVE.get());
        var c = h.getBlockEntity(cPos, dev.ironvault.block.entity.DiskDriveBlockEntity.class);
        ItemStack disk = new ItemStack(ModItems.IRON_DISK.get());
        h.assertValueEqual(c.slots(), 10, "a Disk Drive holds 10 disks");
        h.assertTrue(c.getDisks().canPlaceItem(9, disk) && !c.getDisks().canPlaceItem(10, disk), "but not an 11th");
        h.assertValueEqual(a.slots(), 20, "an Advanced Disk Drive holds 20");
        h.assertTrue(a.getDisks().canPlaceItem(19, disk), "a 20th fits");
        c.getDisks().setItem(0, disk.copy());
        c.setPriority(100);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        StorageNetwork withPlain = network(h, aPos);
        long dirtInB = stored(b, dirt);
        withPlain.insert(dirt, 4, false);
        h.assertValueEqual(stored(b, dirt), dirtInB + 4, "a plain drive's priority is ignored (it stays below the advanced one)");
        h.assertValueEqual(stored(c, dirt), 0L, "so nothing went to it");
        a.getDisks().setItem(18, new ItemStack(ModItems.GOLD_DISK.get()));
        var front = a.getModelData().get(dev.ironvault.block.entity.DiskDriveBlockEntity.RENDER_STATE);
        h.assertTrue(front != null && "copper".equals(front.disks()[0]) && "gold".equals(front.disks()[9]) && front.disks()[1] == null,
                "slots 0-1 show in bay 0 and 18-19 in bay 9");
        h.succeed();
    }

    /**
     * A Block Breaker needs a tool and only breaks what it is made for (a shovel dirt, a pickaxe stone), wearing it
     * out; Silk Touch applies; it leaves chests and bedrock. With an Autocrafting Card and a tool pattern it takes an
     * unused tool from storage when its own breaks, and otherwise has one crafted. A Block Placer places the first listed block the
     * network holds, lined up with the part, and waits while the space is taken. A Redstone Card holds it back.
     */
    private static void blockBreakerAndPlacer(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.getBlockEntity(new BlockPos(0, 1, 0), dev.ironvault.block.entity.DiskDriveBlockEntity.class).getDisks()
                .setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        IronvaultGameTests.powered(h, new BlockPos(0, 2, 0));
        var breaker = (dev.ironvault.bus.BlockBreakerPart) IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.EAST,
                dev.ironvault.bus.PartType.BLOCK_BREAKER);
        var placer = (dev.ironvault.bus.BlockPlacerPart) IronvaultGameTests.part(h, new BlockPos(1, 2, 0), Direction.EAST,
                dev.ironvault.bus.PartType.BLOCK_PLACER);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(net.isPowered(), "network powered");
        var level = h.getLevel();
        BlockPos front = new BlockPos(2, 1, 0);

        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NO_TOOL, "no tool");
        breaker.getTool().setItem(0, new ItemStack(Items.IRON_SHOVEL));
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_IDLE, "nothing to break");
        h.setBlock(front, Blocks.STONE);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NEEDS_TOOL, "a shovel doesn't break stone");
        h.assertBlockPresent(Blocks.STONE, front);
        h.setBlock(front, Blocks.DIRT);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_OK, "a shovel breaks dirt");
        h.assertValueEqual(breaker.getTool().getItem(0).getDamageValue(), 1, "and wears");
        breaker.getTool().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        h.setBlock(front, Blocks.DIRT);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NEEDS_TOOL, "a pickaxe doesn't break dirt");
        h.setBlock(front, Blocks.STONE);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_OK, "mined with a pickaxe");
        h.assertBlockPresent(Blocks.AIR, front);
        h.assertValueEqual(net.count(ItemResource.of(Items.COBBLESTONE)), 1L, "cobblestone stored");
        h.assertValueEqual(breaker.getTool().getItem(0).getDamageValue(), 1, "the pickaxe wears");
        ItemStack worn = new ItemStack(Items.WOODEN_PICKAXE);
        worn.setDamageValue(worn.getMaxDamage() - 1);
        breaker.getTool().setItem(0, worn);
        h.setBlock(front, Blocks.STONE);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_OK, "its last block");
        h.assertTrue(breaker.getTool().getItem(0).isEmpty(), "a worn-out tool breaks");

        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        breaker.getTool().setItem(0, silk);
        h.setBlock(front, Blocks.STONE);
        breaker.work(net, level);
        h.assertValueEqual(net.count(ItemResource.of(Items.STONE)), 1L, "Silk Touch applies");

        // A Redstone Card holds it back (and keeps it from working on its own while the rest is checked)
        breaker.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_CARD.get()));
        breaker.setRedstone(dev.ironvault.bus.TransferPart.Redstone.HIGH);
        h.assertValueEqual(breaker.status(), dev.ironvault.bus.WorldPart.STATUS_REDSTONE, "a Redstone Card holds it back");

        // Autocrafting Card: restock from storage, else craft from the pattern
        h.assertTrue(!dev.ironvault.bus.BlockBreakerPart.isToolPattern(IronvaultGameTests.pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG)),
                "a pattern that doesn't make a tool is refused");
        ItemStack pickPattern = IronvaultGameTests.pattern(Items.WOODEN_PICKAXE, 1, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS,
                Items.AIR, Items.STICK, Items.AIR, Items.AIR, Items.STICK, Items.AIR);
        h.assertTrue(dev.ironvault.bus.BlockBreakerPart.isToolPattern(pickPattern), "a pickaxe pattern is taken");
        breaker.getTool().setItem(dev.ironvault.bus.BlockBreakerPart.TOOL_SLOT, ItemStack.EMPTY);
        breaker.getTool().setItem(dev.ironvault.bus.BlockBreakerPart.PATTERN_SLOT, pickPattern);
        h.setBlock(front, Blocks.STONE);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NO_TOOL, "the pattern needs the card");
        breaker.getUpgrades().setItem(1, new ItemStack(ModItems.AUTOCRAFTING_CARD.get()));
        ItemStack used = new ItemStack(Items.WOODEN_PICKAXE);
        used.setDamageValue(5);
        net.insert(ItemResource.of(used), 1, false);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_CANT_CRAFT, "a used pickaxe isn't taken; no Autocrafter");
        net.insert(ItemResource.of(Items.WOODEN_PICKAXE), 1, false);
        h.assertValueEqual(breaker.work(net, level), dev.ironvault.bus.WorldPart.STATUS_OK, "an unused one from storage");
        h.assertValueEqual(net.count(ItemResource.of(Items.WOODEN_PICKAXE)), 0L, "taken out of storage");
        h.assertBlockPresent(Blocks.AIR, front);
        breaker.getTool().setItem(dev.ironvault.bus.BlockBreakerPart.TOOL_SLOT, ItemStack.EMPTY);
        net.insert(ItemResource.of(Items.OAK_PLANKS), 3, false);
        net.insert(ItemResource.of(Items.STICK), 2, false);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.AUTOCRAFTER.get());
        dev.ironvault.network.NetworkManager.invalidate(level);
        // After the failed attempt it waits a moment before asking again
        h.runAfterDelay(41, () -> {
            StorageNetwork withCrafter = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(breaker.work(withCrafter, level), dev.ironvault.bus.WorldPart.STATUS_CRAFTING_TOOL, "has one crafted");
            h.assertValueEqual(withCrafter.count(ItemResource.of(Items.OAK_PLANKS)), 0L, "the job took the planks");
            h.assertValueEqual(breaker.work(withCrafter, level), dev.ironvault.bus.WorldPart.STATUS_CRAFTING_TOOL, "one job at a time");
            blockPlacer(h, withCrafter, placer);
            h.succeedWhen(() -> h.assertValueEqual(withCrafter.count(ItemResource.of(Items.WOODEN_PICKAXE)), 1L,
                    "the new pickaxe reaches storage"));
        });
    }

    private static void blockPlacer(GameTestHelper h, StorageNetwork net, dev.ironvault.bus.BlockPlacerPart placer) {
        var level = h.getLevel();
        BlockPos placeAt = new BlockPos(2, 2, 0);
        h.assertValueEqual(placer.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NOTHING_LISTED, "nothing listed");
        placer.setFilter(0, new ItemStack(Items.OAK_LOG));
        placer.setFilter(1, new ItemStack(Items.COBBLESTONE));
        net.extract(ItemResource.of(Items.COBBLESTONE), net.count(ItemResource.of(Items.COBBLESTONE)), false);
        h.assertValueEqual(placer.work(net, level), dev.ironvault.bus.WorldPart.STATUS_NONE_STORED, "none stored");
        net.insert(ItemResource.of(Items.OAK_LOG), 2, false);
        h.assertValueEqual(placer.work(net, level), dev.ironvault.bus.WorldPart.STATUS_OK, "placed");
        h.assertBlockProperty(placeAt, RotatedPillarBlock.AXIS, Direction.Axis.X);
        h.assertValueEqual(net.count(ItemResource.of(Items.OAK_LOG)), 1L, "one log used");
        h.assertValueEqual(placer.work(net, level), dev.ironvault.bus.WorldPart.STATUS_IDLE, "waits while the space is taken");
    }
}
