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
        tests.register("pattern_substitutes", () -> Tests06::patternSubstitutes);
        tests.register("network_lock", () -> Tests06::networkLock);
        tests.register("wireless_terminal_key", () -> Tests06::wirelessTerminalKey);
        tests.register("planner_uses_byproducts", () -> Tests06::plannerUsesByproducts);
        tests.register("autocrafters_share_a_job", () -> Tests06::autocraftersShareAJob);
        tests.register("disk_drive_settings", () -> Tests06::diskDriveSettings);
        // Applied Energistics 2 cells in drives: only with AE2 installed (./gradlew runGameTestServer -PwithAe2)
        if (dev.ironvault.compat.ForeignCells.ae2()) Ae2Tests.register(tests);
        tests.register("block_breaker_and_placer", () -> Tests06::blockBreakerAndPlacer);
        tests.register("slim_interfaces", () -> Tests06::slimInterfaces);
        tests.register("advanced_interface_crafts", () -> Tests06::advancedInterfaceCrafts);
    }

    /**
     * An Advanced Interface with an Autocrafting Card has what it keeps crafted when the network runs out; without
     * the card it only waits. The basic Interface takes no card.
     */
    private static void advancedInterfaceCrafts(GameTestHelper h) {
        IronvaultGameTests.craftingSetup(h, 4);
        BlockPos busPos = new BlockPos(0, 1, 1);
        h.setBlock(busPos, ModBlocks.CABLE.get());
        var basic = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.WEST, dev.ironvault.bus.PartType.INTERFACE);
        var advanced = (dev.ironvault.bus.InterfacePart) IronvaultGameTests.part(h, busPos, Direction.SOUTH, dev.ironvault.bus.PartType.ADVANCED_INTERFACE);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        ItemStack card = new ItemStack(ModItems.AUTOCRAFTING_CARD.get());
        h.assertTrue(basic.quickInsert(card.copy(), null) == dev.ironvault.block.QuickInsertTarget.Result.REFUSED, "the basic Interface takes no card");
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
    private static void advancedInterfaceFilters(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        BlockPos at = new BlockPos(0, 1, 1);
        h.setBlock(at, ModBlocks.ADVANCED_INTERFACE.get());
        InterfaceLogic logic = h.getBlockEntity(at, InterfaceBlockEntity.class).logic();
        ResourceHandler<ItemResource> handler = items(h, at);
        h.assertValueEqual(logic.entries(), 9, "one row to start");
        logic.upgrades().setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get(), 2));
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
        h.assertValueEqual(dev.ironvault.item.WirelessTerminalItem.findTerminal(player), 20, "the linked one in the backpack, not the unlinked one");
        var host = dev.ironvault.item.WirelessTerminalItem.universalHost(player, 20);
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

    /** An idle Autocrafter lends its speed to a busy one on the same network. */
    private static void autocraftersShareAJob(GameTestHelper h) {
        var busy = IronvaultGameTests.craftingSetup(h, 20);
        h.setBlock(new BlockPos(1, 2, 0), ModBlocks.AUTOCRAFTER.get());
        var idle = h.getBlockEntity(new BlockPos(1, 2, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        var plan = net.plan(ItemResource.of(Items.OAK_PLANKS), 64, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan is possible");
        busy.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        boolean[] helped = {false};
        h.onEachTick(() -> helped[0] |= idle.isHelping());
        h.succeedWhen(() -> {
            h.assertTrue(helped[0], "the idle Autocrafter helped");
            h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_PLANKS)), 64L, "64 planks");
            h.assertValueEqual(busy.queueSize(), 0, "job finished");
            h.assertTrue(!idle.isHelping() || busy.queueSize() == 0, "helping stops with the job");
        });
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
