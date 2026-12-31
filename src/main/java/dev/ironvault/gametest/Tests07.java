package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.network;
import static dev.ironvault.gametest.IronvaultGameTests.powered;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.CraftingPlan;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.crafting.PatternProviderLogic;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.EnergyDiskSavedData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * Game tests for stonecutting and smithing patterns, patterns that make more of an item they take in (a smithing
 * template copied), the Advanced Pattern Provider's faces, and the Charging Card.
 */
final class Tests07 {
    private Tests07() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("stonecutting_and_smithing_patterns", () -> Tests07::stonecuttingAndSmithing);
        CacheTests.register(tests);
        BenchTests.register(tests);
        Tests09.register(tests);
        tests.register("chemical_disk_storage", () -> Tests07::chemicalDisks);
        tests.register("encode_and_upload", () -> Tests07::encodeAndUpload);
        tests.register("network_visualizer_map", () -> Tests07::networkVisualizer);
        tests.register("encoder_stonecutting_smithing_faces", () -> Tests07::encoderModes);
        tests.register("self_copying_pattern_planned_with_a_seed", () -> Tests07::selfCopyingPlan);
        tests.register("self_copying_pattern_job", () -> Tests07::selfCopyingJob);
        tests.register("advanced_provider_follows_faces", () -> Tests07::advancedProviderFaces);
        tests.register("charging_card_charges_inventory", () -> Tests07::chargingCard);
        tests.register("standalone_autocrafter", () -> Tests07::standaloneAutocrafter);
        tests.register("pattern_tree_rules", () -> Tests07::patternTreeRules);
        tests.register("standalone_reserved_slots_and_keep", () -> Tests07::standaloneReservedAndKeep);
        tests.register("standalone_on_a_network", () -> Tests07::standaloneOnANetwork);
        tests.register("standalone_interface_junction", () -> Tests07::standaloneJunction);
        tests.register("standalone_shared_interface", () -> Tests07::standaloneSharedInterface);
        tests.register("standalone_row", () -> Tests07::standaloneRow);
        tests.register("standalone_loop_pattern", () -> Tests07::standaloneLoopPattern);
        tests.register("ferrite_bead_separates", () -> Tests07::ferriteBeadSeparates);
        tests.register("ferrite_bead_shares_power", () -> Tests07::ferriteBeadSharesPower);
        tests.register("instant_advanced_autocrafter", () -> Tests07::instantAdvancedAutocrafter);
        tests.register("workbench_io_port", () -> Tests07::workbenchIoPort);
        tests.register("plan_tree", () -> Tests07::planTree);
        if (net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("mysticalagriculture")) {
            tests.register("standalone_autocrafter_keeps_crystals", () -> Tests07::standaloneKeepsCrystals);
        }
    }

    private static final Item T = Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE;

    private static ItemStack encoded(PatternData data) {
        ItemStack p = new ItemStack(ModItems.ENCODED_PATTERN.get());
        p.set(ModComponents.PATTERN.get(), data);
        return p;
    }

    private static List<ItemStack> stacks(Item... items) {
        List<ItemStack> list = new ArrayList<>();
        for (Item item : items) list.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        return list;
    }

    /** The vanilla recipe that copies a netherite upgrade template: seven diamonds, the template and netherrack make two. */
    private static PatternData templateCopy() {
        Item D = Items.DIAMOND;
        return new PatternData(stacks(D, T, D, D, Items.NETHERRACK, D, D, D, D), new ItemStack(T, 2));
    }

    private static PatternData netheriteSword() {
        return PatternData.of(PatternData.Kind.SMITHING, stacks(T, Items.DIAMOND_SWORD, Items.NETHERITE_INGOT), new ItemStack(Items.NETHERITE_SWORD));
    }

    /** A Disk Drive, an Autocrafter and power: the network the crafting tests run on. */
    private static AutocrafterBlockEntity crafterNetwork(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        return h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
    }

    private static void request(GameTestHelper h, AutocrafterBlockEntity crafter, Item item, int amount) {
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        CraftingPlan plan = CraftingPlan.plan(ItemResource.of(item), amount, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan for " + amount + " " + item + ": missing " + plan.missing);
        crafter.addJob(CraftingJob.start(plan, net, null));
    }

    /** An Autocrafter runs a stonecutter pattern (stone into two slabs) and a smithing pattern (a netherite sword). */
    private static void stonecuttingAndSmithing(GameTestHelper h) {
        AutocrafterBlockEntity crafter = crafterNetwork(h);
        crafter.getPatterns().setItem(0, encoded(PatternData.of(PatternData.Kind.STONECUTTING, stacks(Items.STONE), new ItemStack(Items.STONE_SLAB, 2))));
        crafter.getPatterns().setItem(1, encoded(netheriteSword()));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.STONE), 3, false);
        net.insert(ItemResource.of(T), 1, false);
        net.insert(ItemResource.of(Items.DIAMOND_SWORD), 1, false);
        net.insert(ItemResource.of(Items.NETHERITE_INGOT), 1, false);
        request(h, crafter, Items.STONE_SLAB, 5);
        request(h, crafter, Items.NETHERITE_SWORD, 1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(crafter.queueSize(), 0, "both jobs done"))
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE_SLAB)), 6L, "three cuts, two slabs each");
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE)), 0L, "three stone used");
                    h.assertValueEqual(n.count(ItemResource.of(Items.NETHERITE_SWORD)), 1L, "the sword upgraded");
                    h.assertValueEqual(n.count(ItemResource.of(T)) + n.count(ItemResource.of(Items.DIAMOND_SWORD))
                            + n.count(ItemResource.of(Items.NETHERITE_INGOT)), 0L, "template, sword and ingot used");
                })
                .thenSucceed();
    }

    /**
     * The encoder's new modes: stonecutting lists what the stonecutter makes and picks one, smithing works out its
     * result, and a processing input's face is saved with the pattern.
     */
    private static void encoderModes(GameTestHelper h) {
        var level = h.getLevel();
        PatternEncoder encoder = new PatternEncoder(() -> { });
        encoder.setMode(PatternEncoder.Mode.STONECUTTING);
        encoder.inputs.setItem(0, new ItemStack(Items.STONE));
        encoder.refresh(level);
        h.assertTrue(encoder.stoneOptions() > 3, "stone cuts into several things: " + encoder.stoneOptions());
        ItemStack first = encoder.outputs.getItem(0).copy();
        h.assertFalse(first.isEmpty(), "a result is picked");
        encoder.cycleStone(false);
        encoder.refresh(level);
        h.assertFalse(ItemStack.isSameItem(first, encoder.outputs.getItem(0)), "the next result");
        encoder.wantStoneResult(new ItemStack(Items.STONE_BRICK_STAIRS));
        encoder.refresh(level);
        h.assertTrue(encoder.outputs.getItem(0).is(Items.STONE_BRICK_STAIRS), "a recipe viewer's result is picked");
        PatternData cut = encoder.pattern();
        h.assertTrue(cut != null && cut.kind() == PatternData.Kind.STONECUTTING && cut.inputs().get(0).is(Items.STONE),
                "a stonecutting pattern: " + cut);

        // Loading it back picks the same result
        PatternEncoder again = new PatternEncoder(() -> { });
        again.load(cut);
        again.refresh(level);
        h.assertTrue(again.mode() == PatternEncoder.Mode.STONECUTTING && again.outputs.getItem(0).is(Items.STONE_BRICK_STAIRS),
                "loaded back with its result");

        encoder.setMode(PatternEncoder.Mode.SMITHING);
        encoder.clear();
        encoder.inputs.setItem(0, new ItemStack(T));
        encoder.inputs.setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
        encoder.inputs.setItem(2, new ItemStack(Items.NETHERITE_INGOT));
        encoder.refresh(level);
        h.assertTrue(encoder.outputs.getItem(0).is(Items.NETHERITE_PICKAXE), "smithing works out the netherite pickaxe");
        PatternData smith = encoder.pattern();
        h.assertTrue(smith != null && smith.kind() == PatternData.Kind.SMITHING, "a smithing pattern");

        encoder.setMode(PatternEncoder.Mode.PROCESSING);
        encoder.clear();
        encoder.inputs.setItem(0, new ItemStack(Items.RAW_IRON));
        encoder.inputs.setItem(1, new ItemStack(Items.COAL));
        encoder.outputs.setItem(0, new ItemStack(Items.IRON_INGOT));
        encoder.cycleFace(1, false);  // any -> down
        encoder.cycleFace(1, false);  // -> up
        encoder.cycleFace(1, false);  // -> north
        PatternData proc = encoder.pattern();
        h.assertTrue(proc != null && proc.hasFaces() && proc.face(1) == Direction.NORTH && proc.face(0) == null,
                "coal goes into the north face, the ore anywhere: " + proc);
        var saved = PatternData.CODEC.encodeStart(NbtOps.INSTANCE, proc).getOrThrow();
        PatternData read = PatternData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        h.assertTrue(read.equals(proc), "faces survive saving");
        var savedCut = PatternData.CODEC.encodeStart(NbtOps.INSTANCE, cut).getOrThrow();
        h.assertTrue(PatternData.CODEC.parse(NbtOps.INSTANCE, savedCut).getOrThrow().equals(cut), "the kind survives saving");
        h.succeed();
    }

    /**
     * A pattern that copies its own output (one template in, two out) needs one template to start from, from storage,
     * however many copies it makes; with none in storage it can't run. Used further down a chain it makes only what the
     * chain still needs.
     */
    private static void selfCopyingPlan(GameTestHelper h) {
        PatternData copy = templateCopy();
        h.assertTrue(copy.findRecipe(h.getLevel()).isPresent(), "the copy pattern matches the vanilla recipe");
        h.assertValueEqual(copy.seed(), 1L, "it needs one template to make two");
        Map<Resource, List<PatternData>> patterns = new HashMap<>();
        patterns.computeIfAbsent(copy.mainOutput(), k -> new ArrayList<>()).add(copy);
        PatternData sword = netheriteSword();
        patterns.computeIfAbsent(sword.mainOutput(), k -> new ArrayList<>()).add(sword);
        Resource template = ItemResource.of(T);
        Map<Resource, Long> stock = new HashMap<>(Map.of(ItemResource.of(Items.DIAMOND), 100L, ItemResource.of(Items.NETHERRACK), 10L,
                template, 1L, ItemResource.of(Items.DIAMOND_SWORD), 5L, ItemResource.of(Items.NETHERITE_INGOT), 5L));

        CraftingPlan three = CraftingPlan.plan(template, 3, stock, patterns);
        h.assertTrue(three.isPossible(), "three copies from one template: missing " + three.missing);
        h.assertValueEqual(three.steps.size(), 1, "one step");
        h.assertValueEqual(three.steps.getFirst().crafts(), 3, "three crafts, each one template more");
        h.assertValueEqual(three.reserve.get(template), 1L, "one template to start from");
        h.assertValueEqual(three.reserve.get(ItemResource.of(Items.DIAMOND)), 21L, "seven diamonds a copy");

        CraftingPlan swords = CraftingPlan.plan(ItemResource.of(Items.NETHERITE_SWORD), 3, stock, patterns);
        h.assertTrue(swords.isPossible(), "three swords: missing " + swords.missing);
        int copies = 0;
        for (CraftingPlan.Step s : swords.steps) if (s.pattern().equals(copy)) copies = s.crafts();
        h.assertValueEqual(copies, 2, "the stored template and two copies make the three templates");

        stock.put(template, 0L);
        CraftingPlan none = CraftingPlan.plan(template, 3, stock, patterns);
        h.assertFalse(none.isPossible(), "no template to copy");
        h.assertValueEqual(none.missing.get(template), 1L, "one template missing");
        h.succeed();
    }

    /** The copy pattern runs for real: one template and the diamonds and netherrack for three copies end as four templates. */
    private static void selfCopyingJob(GameTestHelper h) {
        AutocrafterBlockEntity crafter = crafterNetwork(h);
        crafter.getPatterns().setItem(0, encoded(templateCopy()));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(T), 1, false);
        net.insert(ItemResource.of(Items.DIAMOND), 21, false);
        net.insert(ItemResource.of(Items.NETHERRACK), 3, false);
        request(h, crafter, T, 3);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(crafter.queueSize(), 0, "the job is done"))
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(T)), 4L, "the template and three more");
                    h.assertValueEqual(n.count(ItemResource.of(Items.DIAMOND)), 0L, "all diamonds used");
                    h.assertValueEqual(n.count(ItemResource.of(Items.NETHERRACK)), 0L, "all netherrack used");
                })
                .thenSucceed();
    }

    /**
     * An Advanced Pattern Provider holds 36 patterns and puts each input into the face its pattern names: a log that a
     * regular provider would put in the furnace's top (logs cook) goes into the side, as fuel, so the cobblestone
     * cooks with it.
     */
    private static void advancedProviderFaces(GameTestHelper h) {
        crafterNetwork(h);
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.ADVANCED_PATTERN_PROVIDER.get());
        BlockPos furnacePos = new BlockPos(1, 2, 1);
        h.setBlock(furnacePos, Blocks.FURNACE);
        PatternProviderBlockEntity provider = h.getBlockEntity(new BlockPos(1, 1, 1), PatternProviderBlockEntity.class);
        h.assertTrue(provider.isAdvanced(), "advanced");
        h.assertValueEqual(provider.logic().patterns().getContainerSize(), PatternProviderLogic.ADVANCED_PATTERN_SLOTS, "45 slots");
        h.assertValueEqual(provider.logic().unlockedPatterns(), 9, "a row of nine open without Stack Upgrades");
        for (int i = 0; i < 3; i++) provider.logic().upgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(provider.logic().unlockedPatterns(), 36, "three Stack Upgrades open three more rows");
        List<Integer> faces = new ArrayList<>(List.of(PatternData.AUTO, Direction.NORTH.get3DDataValue()));
        PatternData smelt = PatternData.processing(stacks(Items.COBBLESTONE, Items.OAK_LOG), stacks(Items.STONE)).withFaces(faces);
        h.assertTrue(smelt.face(1) == Direction.NORTH, "the log goes in the north face");
        provider.logic().patterns().setItem(40, encoded(smelt));
        h.assertFalse(provider.logic().hasPattern(smelt), "a pattern in the locked fifth row isn't used");
        provider.logic().upgrades().setItem(3, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(provider.logic().unlockedPatterns(), 45, "four open all five rows");
        h.assertTrue(provider.logic().hasPattern(smelt), "now it is");
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 1, false);
        net.insert(ItemResource.of(Items.OAK_LOG), 1, false);
        AutocrafterBlockEntity crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        request(h, crafter, Items.STONE, 1);
        h.startSequence()
                .thenWaitUntil(() -> {
                    AbstractFurnaceBlockEntity furnace = h.getBlockEntity(furnacePos, AbstractFurnaceBlockEntity.class);
                    h.assertTrue(furnace.getItem(0).is(Items.COBBLESTONE) || network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)) > 0,
                            "the cobblestone went in the top");
                    h.assertTrue(furnace.getBlockState().getValue(AbstractFurnaceBlock.LIT),
                            "the log went in the side and burns");
                })
                .thenWaitUntil(() -> h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 1L,
                        "stone back in storage"))
                .thenExecute(() -> {
                    AbstractFurnaceBlockEntity furnace = h.getBlockEntity(furnacePos, AbstractFurnaceBlockEntity.class);
                    h.assertTrue(furnace.getItem(2).isEmpty() && furnace.getItem(0).isEmpty(), "nothing left in the furnace");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.CHARCOAL)), 0L, "the log burned, not cooked");
                })
                .thenSucceed();
    }

    private static net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> pipes(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, h.absolutePos(rel), Direction.UP);
    }

    private static int pipeIn(net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> handler, Item item, int amount) {
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int n = handler.insert(ItemResource.of(item), amount, tx);
            tx.commit();
            return n;
        }
    }

    private static int pipeOut(net.neoforged.neoforge.transfer.ResourceHandler<ItemResource> handler, Item item, int amount) {
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int n = handler.extract(ItemResource.of(item), amount, tx);
            tx.commit();
            return n;
        }
    }

    private static int feIn(GameTestHelper h, BlockPos rel, int amount) {
        var handler = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, h.absolutePos(rel), Direction.UP);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int n = handler.insert(amount, tx);
            tx.commit();
            return n;
        }
    }

    /**
     * A Ferrite Bead on a cable's side keeps it off what's next to it: a Disk Drive beside the cable stays out of its
     * network, and so does the next cable along. Without the bead they join.
     */
    private static void ferriteBeadSeparates(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.assertTrue(network(h, new BlockPos(1, 1, 0)).contains(level, h.absolutePos(new BlockPos(0, 1, 0))), "without a bead the drive joins");
        IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.WEST, dev.ironvault.bus.PartType.FERRITE_BEAD);
        IronvaultGameTests.part(h, new BlockPos(2, 1, 0), Direction.WEST, dev.ironvault.bus.PartType.FERRITE_BEAD);
        StorageNetwork middle = network(h, new BlockPos(1, 1, 0));
        h.assertFalse(middle.contains(level, h.absolutePos(new BlockPos(0, 1, 0))), "with a bead facing it, the drive stays out");
        h.assertFalse(middle.contains(level, h.absolutePos(new BlockPos(2, 1, 0))), "and a bead on the next cable keeps it out too");
        h.assertValueEqual(middle.size(), 1, "the middle cable is a network of its own");
        h.succeed();
    }

    /**
     * Power crosses a Ferrite Bead: a cable with an Importer (2 FE/t) and no Power Cell runs on the cell across the bead,
     * which stays on its own network.
     */
    private static void ferriteBeadSharesPower(GameTestHelper h) {
        var cell = IronvaultGameTests.powerCell(h, new BlockPos(0, 1, 0), dev.ironvault.power.PowerCellBlockEntity.CAPACITY);
        IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.WEST, dev.ironvault.bus.PartType.FERRITE_BEAD);
        IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.NORTH, dev.ironvault.bus.PartType.IMPORTER);
        var level = h.getLevel();
        h.succeedWhen(() -> {
            StorageNetwork bus = network(h, new BlockPos(1, 1, 0));
            h.assertFalse(bus.contains(level, h.absolutePos(new BlockPos(0, 1, 0))), "the Power Cell isn't on the Importer's network");
            h.assertTrue(bus.upkeep() > 0, "the Importer costs FE");
            h.assertTrue(bus.isPowered(), "its network runs");
            h.assertTrue(cell.getEnergy() < dev.ironvault.power.PowerCellBlockEntity.CAPACITY, "on the cell across the bead");
        });
    }

    /**
     * An Advanced Autocrafter with four Speed Upgrades does a 1,000-craft job (4,000 planks from logs) at once: crafts of a
     * plain pattern are done in bulk, not one by one.
     */
    private static void instantAdvancedAutocrafter(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.ADVANCED_AUTOCRAFTER.get());
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CREATIVE_POWER_CELL.get());
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.DIAMOND_DISK.get()));
        AutocrafterBlockEntity crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        for (int i = 0; i < 4; i++) crafter.getUpgrades().setItem(i, new ItemStack(ModItems.SPEED_UPGRADE.get()));
        Item A = Items.AIR;
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(Items.OAK_LOG, A, A, A, A, A, A, A, A), new ItemStack(Items.OAK_PLANKS, 4))));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(net.insert(ItemResource.of(Items.OAK_LOG), 1000, false), 1000L, "1,000 logs stored");
        request(h, crafter, Items.OAK_PLANKS, 4000);
        h.startSequence()
                .thenExecuteAfter(9, () -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.OAK_PLANKS)), 4000L, "4,000 planks within two operations");
                    h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 0L, "every log used");
                    h.assertValueEqual(crafter.queueSize(), 0, "the job is done");
                })
                .thenSucceed();
    }

    /**
     * Encode and upload. A crafting pattern goes into the Autocrafter; a processing pattern whose recipe names the furnace
     * goes into the provider beside the furnace, not the one beside a chest; one naming no machine is put where the player
     * picks. The tree uploads what fits and sends the rest to the inventory, saying beforehand how many won't fit; a single
     * pattern with nowhere to go stays in the terminal.
     */
    @SuppressWarnings("removal")
    /**
     * The Network Visualizer's map: each cable with the sides it joins (not across a Ferrite Bead), devices and parts by
     * kind, a basic hub's reach, and its link to a client.
     */
    private static void networkVisualizer(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.CABLE.get());
        IronvaultGameTests.part(h, new BlockPos(0, 1, 2), Direction.EAST, dev.ironvault.bus.PartType.IMPORTER);
        IronvaultGameTests.part(h, new BlockPos(0, 1, 2), Direction.SOUTH, dev.ironvault.bus.PartType.FERRITE_BEAD);
        h.setBlock(new BlockPos(0, 1, 3), ModBlocks.CABLE.get()); // past the bead: another network
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.WIRELESS_HUB.get());
        var hub = h.getBlockEntity(new BlockPos(2, 1, 0), dev.ironvault.wireless.WirelessHubBlockEntity.class);
        h.setBlock(new BlockPos(5, 1, 3), ModBlocks.WIRELESS_CLIENT.get());
        var client = h.getBlockEntity(new BlockPos(5, 1, 3), dev.ironvault.wireless.WirelessClientBlockEntity.class);
        client.setHub(hub.globalPos());

        BlockPos drive = h.absolutePos(new BlockPos(0, 1, 0));
        var view = dev.ironvault.network.NetworkView.build(network(h, new BlockPos(0, 1, 0)), drive, h.getLevel(),
                net.minecraft.world.phys.Vec3.atCenterOf(drive));
        Map<BlockPos, Byte> devices = new HashMap<>();
        view.devices().forEach(d -> devices.put(d.pos(), d.kind()));
        h.assertValueEqual(devices.get(drive), dev.ironvault.network.NetworkView.STORAGE, "the Disk Drive is storage");
        h.assertValueEqual(devices.get(h.absolutePos(new BlockPos(1, 1, 0))), dev.ironvault.network.NetworkView.POWER, "the Power Cell is power");
        h.assertValueEqual(devices.get(h.absolutePos(new BlockPos(2, 1, 0))), dev.ironvault.network.NetworkView.WIRELESS, "the hub is wireless");
        h.assertValueEqual(devices.get(h.absolutePos(new BlockPos(5, 1, 3))), dev.ironvault.network.NetworkView.WIRELESS, "so is the client");
        h.assertValueEqual(view.deviceCount(), 4, "devices on the network");

        Map<BlockPos, Byte> cables = new HashMap<>();
        view.cables().forEach(c -> cables.put(c.pos(), c.joins()));
        int north = 1 << Direction.NORTH.get3DDataValue();
        int south = 1 << Direction.SOUTH.get3DDataValue();
        h.assertValueEqual((int) cables.get(h.absolutePos(new BlockPos(0, 1, 1))), north | south, "the first cable joins the drive and the next cable");
        h.assertValueEqual((int) cables.get(h.absolutePos(new BlockPos(0, 1, 2))), north, "the second joins back only: the bead stops it");
        h.assertValueEqual(view.cableCount(), 2, "the cable past the bead isn't this network's");

        Map<Byte, Byte> parts = new HashMap<>();
        view.parts().forEach(m -> parts.put(m.face(), m.kind()));
        h.assertValueEqual(parts.get((byte) Direction.EAST.get3DDataValue()), dev.ironvault.network.NetworkView.IO, "the Importer");
        h.assertValueEqual(parts.get((byte) Direction.SOUTH.get3DDataValue()), dev.ironvault.network.NetworkView.BEAD, "the bead");
        h.assertValueEqual(view.partCount(), 2, "parts on the network");

        h.assertValueEqual(view.rings().size(), 1, "the basic hub's reach");
        h.assertValueEqual(view.rings().getFirst().range(), hub.range(), "drawn at its range");
        h.assertValueEqual(view.links().size(), 1, "one wireless link");
        var link = view.links().getFirst();
        h.assertValueEqual(link.state(), dev.ironvault.network.NetworkView.CONNECTED, "the client is connected");
        h.assertValueEqual(link.client(), h.absolutePos(new BlockPos(5, 1, 3)), "to that client");
        h.assertValueEqual(link.elsewhere(), "", "in this dimension");
        h.assertValueEqual(view.target(), drive, "the picked block is marked");
        h.succeed();
    }

    private static void encodeAndUpload(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_TERMINAL.get());
        // Two providers: one beside a furnace, one beside a chest
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 2), net.minecraft.world.level.block.Blocks.FURNACE);
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(3, 1, 1), net.minecraft.world.level.block.Blocks.CHEST);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        var byFurnace = h.getBlockEntity(new BlockPos(1, 1, 1), PatternProviderBlockEntity.class).logic();
        var byChest = h.getBlockEntity(new BlockPos(2, 1, 1), PatternProviderBlockEntity.class).logic();
        var terminal = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.block.entity.TerminalBlockEntity.class);
        PatternEncoder encoder = terminal.encoder();
        var player = h.makeMockServerPlayerInLevel();
        var menu = new dev.ironvault.menu.PatternTerminalMenu(1, player.getInventory(), terminal, encoder);
        encoder.patterns.setItem(PatternEncoder.BLANK, new ItemStack(ModItems.BLANK_PATTERN.get(), 16));
        int ENCODE = dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE;
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_UPLOAD);
        h.assertTrue(encoder.upload(), "upload is on");

        // A crafting pattern (sticks) into the Autocrafter
        encoder.inputs.setItem(0, new ItemStack(Items.OAK_PLANKS));
        encoder.inputs.setItem(3, new ItemStack(Items.OAK_PLANKS));
        menu.clickMenuButton(player, ENCODE);
        h.assertTrue(encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty(), "the stick pattern left the terminal");
        var sticks = dev.ironvault.crafting.PatternItem.data(crafter.getPatterns().getItem(0));
        h.assertTrue(sticks != null && sticks.output().is(Items.STICK), "it's in the Autocrafter");

        // Smelting, named for the furnace (as JEI's "+" does): into the provider by the furnace
        encoder.setMode(PatternEncoder.Mode.PROCESSING);
        encoder.clear();
        encoder.inputs.setItem(0, new ItemStack(Items.RAW_IRON));
        encoder.outputs.setItem(0, new ItemStack(Items.IRON_INGOT));
        encoder.setMachines(java.util.Set.of(Items.FURNACE));
        menu.clickMenuButton(player, ENCODE);
        h.assertTrue(encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty(), "the smelting pattern left the terminal");
        h.assertTrue(!byFurnace.patterns().getItem(0).isEmpty(), "into the provider by the furnace");
        h.assertTrue(byChest.patterns().getItem(0).isEmpty(), "not the one by the chest");

        // No machine named: encoded with upload off, then put where the player picks
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_UPLOAD);
        encoder.clear();
        encoder.inputs.setItem(0, new ItemStack(Items.COBBLESTONE));
        encoder.outputs.setItem(0, new ItemStack(Items.STONE));
        menu.clickMenuButton(player, ENCODE);
        h.assertTrue(!encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty(), "with upload off it stays in the terminal");
        var targets = dev.ironvault.crafting.PatternUpload.targets(network(h, new BlockPos(0, 1, 0)), true, java.util.Set.of());
        h.assertTrue(dev.ironvault.crafting.PatternUpload.auto(targets, true) == null, "no machine named: no provider chosen by itself");
        h.assertValueEqual(targets.size(), 2, "both providers are choices");
        menu.uploadTo(player, h.absolutePos(new BlockPos(2, 1, 1)), -1);
        h.assertTrue(encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty() && !byChest.patterns().getItem(0).isEmpty(), "uploaded where picked");

        // The tree, with one Autocrafter slot left: the piston and its planks need two
        for (int i = 1; i < 8; i++) crafter.getPatterns().setItem(i, IronvaultGameTests.pattern(Items.STICK, 4, Items.OAK_PLANKS, Items.AIR,
                Items.AIR, Items.OAK_PLANKS, Items.AIR, Items.AIR, Items.AIR, Items.AIR, Items.AIR));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_UPLOAD);
        encoder.setMode(PatternEncoder.Mode.CRAFTING);
        encoder.clear();
        Item P = Items.OAK_PLANKS, C = Items.COBBLESTONE;
        Item[] piston = {P, P, P, C, Items.IRON_INGOT, C, C, Items.REDSTONE, C};
        for (int i = 0; i < 9; i++) encoder.inputs.setItem(i, new ItemStack(piston[i]));
        var preview = menu.tree((net.minecraft.server.level.ServerPlayer) player, Map.of(), false);
        h.assertValueEqual(preview.blanksNeeded(), 2, "the piston and the planks");
        h.assertTrue(preview.upload(), "the tree knows upload is on");
        h.assertValueEqual(preview.uploadFits(), 1, "one fits");
        h.assertValueEqual(preview.craftingShort(), 1, "one Autocrafter slot short");
        var done = menu.tree((net.minecraft.server.level.ServerPlayer) player, Map.of(), true);
        h.assertTrue(done.done(), "encoded");
        h.assertTrue(!crafter.getPatterns().getItem(8).isEmpty(), "the last Autocrafter slot took one");
        int inInventory = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(ModItems.ENCODED_PATTERN.get())) inInventory++;
        h.assertValueEqual(inInventory, 1, "the other went to the inventory");

        // A single pattern with no free Autocrafter slot stays in the terminal
        encoder.clear();
        encoder.inputs.setItem(0, new ItemStack(Items.OAK_LOG));
        menu.clickMenuButton(player, ENCODE);
        h.assertTrue(!encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty(), "no room: it stays in the terminal");
        h.succeed();
    }

    /**
     * Chemical disks store Mekanism chemicals by id (no Mekanism needed for that): a disk's capacity in millibuckets,
     * no items or fluids, contents kept when the disk moves, a Vault Chest takes one, and the Disk Workbench moves
     * chemicals from one chemical disk to another.
     */
    private static void chemicalDisks(GameTestHelper h) {
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 1));
        var drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_CHEMICAL_DISK.get()));
        var hydrogen = dev.ironvault.storage.ChemicalResource.of(net.minecraft.resources.Identifier.fromNamespaceAndPath("mekanism", "hydrogen"));
        var oxygen = dev.ironvault.storage.ChemicalResource.of(net.minecraft.resources.Identifier.fromNamespaceAndPath("mekanism", "oxygen"));
        StorageNetwork storage = network(h, new BlockPos(1, 1, 0));
        h.assertValueEqual(storage.insert(ItemResource.of(Items.COBBLESTONE), 10, false), 0L, "a chemical disk takes no items");
        h.assertValueEqual(storage.insertFluid(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER),
                1000, false), 0L, "nor fluids");
        h.assertValueEqual(storage.insertChemical(hydrogen, 5_000_000, false), 4_096_000L, "an iron chemical disk holds 4,096 buckets");
        h.assertValueEqual(storage.extractChemical(hydrogen, 96_000, false), 96_000L, "taken out");
        h.assertValueEqual(storage.countChemical(hydrogen), 4_000_000L, "what's left");
        h.assertValueEqual(storage.countAny(hydrogen), 4_000_000L, "counted as any resource too");
        h.assertTrue(storage.resourceSnapshot().containsKey(hydrogen), "in the snapshot crafting plans from");
        // A Job Requester (or an Interface) set to a chemical's marker keeps that chemical, not the marker item
        h.assertValueEqual(dev.ironvault.crafting.JobRequesterBlockEntity.resource(dev.ironvault.crafting.GhostChemical.stack(hydrogen, 1000)),
                (net.neoforged.neoforge.transfer.resource.Resource) hydrogen, "a Job Requester's chemical target");
        ItemStack disk = drive.getDisks().removeItemNoUpdate(0);
        h.assertValueEqual(storage.countChemical(hydrogen), 0L, "a removed disk is offline");
        drive.getDisks().setItem(3, disk);
        h.assertValueEqual(storage.countChemical(hydrogen), 4_000_000L, "contents survive moving the disk");
        // The codec keeps chemicals apart from items and fluids
        var json = dev.ironvault.crafting.Resources.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, hydrogen).getOrThrow();
        h.assertValueEqual(dev.ironvault.crafting.Resources.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow(),
                (net.neoforged.neoforge.transfer.resource.Resource) hydrogen, "a chemical saves and loads as itself");
        // A Vault Chest with a chemical disk
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.VAULT_CHEST.get());
        var chest = h.getBlockEntity(new BlockPos(2, 1, 0), dev.ironvault.block.entity.VaultChestBlockEntity.class);
        chest.getDisk().setItem(0, new ItemStack(ModItems.COPPER_CHEMICAL_DISK.get()));
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        storage = network(h, new BlockPos(1, 1, 0));
        h.assertValueEqual(storage.chemicalStorages().size(), 2, "the chest's chemical disk joins the drive's");
        h.assertValueEqual(storage.insertChemical(oxygen, 1000, false), 1000L, "oxygen goes in");
        // Disk Workbench: chemicals move from one chemical disk to another, not onto a fluid disk
        var bench = Tests06.workbench(h, new BlockPos(0, 1, 3));
        ItemStack from = drive.getDisks().removeItemNoUpdate(3);
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK, from);
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.TARGET, new ItemStack(ModItems.IRON_FLUID_DISK.get()));
        h.assertValueEqual(bench.moveContents().outcome(), dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.KINDS_DIFFER, "not onto a fluid disk");
        bench.slots().setItem(dev.ironvault.workbench.DiskWorkbenchBlockEntity.TARGET, new ItemStack(ModItems.DIAMOND_CHEMICAL_DISK.get()));
        var moved = bench.moveContents();
        h.assertValueEqual(moved.outcome(), dev.ironvault.workbench.DiskWorkbenchBlockEntity.Outcome.MOVED, "moved to the other chemical disk");
        // (the oxygen may have gone onto this disk or the chest's: which comes first isn't fixed)
        h.assertTrue(moved.fluid() >= 4_000_000L && moved.fluidLeft() == 0, "all of it, 4,000 buckets or more (chemicals count with fluids)");
        h.succeed();
    }

    /**
     * The Disk Workbench as an IO Port, on a cable beside a disk network: emptying a disk into the network, then moving it
     * to the second slot; filling a disk from the network as its filter allows. Pipes put disks in and take them out only
     * in an IO mode.
     */
    private static void workbenchIoPort(GameTestHelper h) {
        StorageNetwork storage = IronvaultGameTests.diskNetwork(h);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.CABLE.get());
        BlockPos at = new BlockPos(0, 1, 2);
        var bench = Tests06.workbench(h, at);
        int DISK = dev.ironvault.workbench.DiskWorkbenchBlockEntity.DISK, TARGET = dev.ironvault.workbench.DiskWorkbenchBlockEntity.TARGET;
        // A disk holding 2,000 cobblestone, made by moving it off the network's own disk
        storage.insert(ItemResource.of(Items.COBBLESTONE), 2000, false);
        var drive = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class);
        ItemStack full = drive.getDisks().removeItemNoUpdate(0);
        drive.getDisks().setItem(0, new ItemStack(ModItems.GOLD_DISK.get()));
        var pipes = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, h.absolutePos(at), Direction.UP);
        h.assertValueEqual(pipeIn(pipes, ModItems.IRON_DISK.get(), 1), 0, "moving disk to disk, pipes can't put disks in");
        bench.setIoMode(dev.ironvault.workbench.DiskWorkbenchBlockEntity.IoMode.EMPTY);
        h.assertTrue(network(h, new BlockPos(0, 1, 0)).contains(h.getLevel(), h.absolutePos(at)), "the workbench is on the network");
        bench.slots().setItem(DISK, full);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(bench.slots().getItem(DISK).isEmpty() && !bench.slots().getItem(TARGET).isEmpty(), "emptied and moved on"))
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.COBBLESTONE)), 2000L, "all 2,000 are in the network");
                    h.assertTrue(Tests06.onDisk(h, bench.slots().getItem(TARGET)).isEmpty(), "the disk is empty");
                    // (pipes ask for the disk as it is, its id and all)
                    ItemResource finished = pipes.getResource(TARGET);
                    int took;
                    try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                        took = pipes.extract(finished, 1, tx);
                        tx.commit();
                    }
                    h.assertValueEqual(took, 1, "pipes take the finished disk");
                    h.assertTrue(bench.slots().getItem(TARGET).isEmpty(), "out of the second slot");
                    // Fill a disk that only takes dirt: the cobblestone stays
                    network(h, new BlockPos(0, 1, 0)).insert(ItemResource.of(Items.DIRT), 300, false);
                    bench.setIoMode(dev.ironvault.workbench.DiskWorkbenchBlockEntity.IoMode.FILL);
                    ItemStack picky = new ItemStack(ModItems.IRON_DISK.get());
                    dev.ironvault.storage.DiskFilter.set(picky, dev.ironvault.storage.DiskFilter.NONE.withSlot(0, new ItemStack(Items.DIRT)));
                    try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                        h.assertValueEqual(pipes.insert(ItemResource.of(picky), 1, tx), 1, "pipes put a disk in the top slot");
                        tx.commit();
                    }
                })
                .thenWaitUntil(() -> h.assertTrue(!bench.slots().getItem(TARGET).isEmpty(), "filled and moved on"))
                .thenExecute(() -> {
                    var onPicky = Tests06.onDisk(h, bench.slots().getItem(TARGET));
                    h.assertValueEqual(onPicky.getOrDefault(ItemResource.of(Items.DIRT), 0L), 300L,
                            "it took all the dirt (disk " + bench.slots().getItem(TARGET) + " holds " + onPicky + ", status " + bench.ioStatus() + ")");
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.DIRT)), 0L, "none left in the network");
                    h.assertValueEqual(n.count(ItemResource.of(Items.COBBLESTONE)), 2000L, "and no cobblestone taken");
                })
                .thenSucceed();
    }

    /**
     * The crafting preview's tree: a wooden pickaxe from logs. Planks are crafted (from a log in storage) under the
     * pickaxe, and again under the sticks, where they're shown only as a reference to the branch above.
     */
    private static void planTree(GameTestHelper h) {
        AutocrafterBlockEntity crafter = crafterNetwork(h);
        Item P = Items.OAK_PLANKS, S = Items.STICK, A = Items.AIR;
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(Items.OAK_LOG, A, A, A, A, A, A, A, A), new ItemStack(P, 4))));
        crafter.getPatterns().setItem(1, encoded(new PatternData(stacks(P, A, A, P, A, A, A, A, A), new ItemStack(S, 4))));
        crafter.getPatterns().setItem(2, encoded(new PatternData(stacks(P, P, P, A, S, A, A, S, A), new ItemStack(Items.WOODEN_PICKAXE))));
        StorageNetwork storage = network(h, new BlockPos(0, 1, 0));
        storage.insert(ItemResource.of(Items.OAK_LOG), 4, false);
        var plan = storage.plan(ItemResource.of(Items.WOODEN_PICKAXE), 1, storage.resourceSnapshot(), storage.patterns());
        var tree = dev.ironvault.crafting.PlanTree.build(plan, ItemResource.of(Items.WOODEN_PICKAXE), 1);
        h.assertValueEqual(tree.getFirst().resource(), (Resource) ItemResource.of(Items.WOODEN_PICKAXE), "the request is at the top");
        h.assertValueEqual(tree.getFirst().kind(), dev.ironvault.crafting.PlanTree.CRAFTED, "crafted");
        java.util.function.Function<Item, java.util.List<dev.ironvault.crafting.PlanTree.Node>> of = item -> tree.stream()
                .filter(n -> n.resource().equals(ItemResource.of(item))).toList();
        var planks = of.apply(P);
        h.assertValueEqual(planks.size(), 2, "planks show twice: under the pickaxe and under the sticks");
        h.assertTrue(planks.stream().anyMatch(n -> n.kind() == dev.ironvault.crafting.PlanTree.CRAFTED && n.depth() == 1 && n.amount() == 3),
                "3 planks crafted for the pickaxe, with their branch: " + tree);
        h.assertTrue(planks.stream().anyMatch(n -> n.kind() == dev.ironvault.crafting.PlanTree.SHOWN_ABOVE && n.depth() == 2 && n.amount() == 2),
                "2 more for the sticks, shown as the branch above: " + tree);
        var sticks = of.apply(S);
        h.assertTrue(sticks.size() == 1 && sticks.getFirst().kind() == dev.ironvault.crafting.PlanTree.CRAFTED && sticks.getFirst().amount() == 2,
                "2 sticks crafted: " + tree);
        var logs = of.apply(Items.OAK_LOG);
        h.assertTrue(logs.size() == 1 && logs.getFirst().kind() == dev.ironvault.crafting.PlanTree.STORAGE && logs.getFirst().depth() == 2,
                "the log comes from storage, under the planks: " + tree);
        h.succeed();
    }

    /** Items lying around a position (what an Autocrafter hands out with no player to give it to). */
    private static int dropped(GameTestHelper h, BlockPos rel, Item item) {
        int n = 0;
        var box = new net.minecraft.world.phys.AABB(h.absolutePos(rel)).inflate(3);
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
            if (e.getItem().is(item)) n += e.getItem().getCount();
        }
        return n;
    }

    /**
     * An Autocrafter switched to work on its own: its memory disk comes out; pipes put planks in (one slot's worth: an
     * ingredient never takes every slot), it crafts chests into its output, and pipes take them out. Items no pattern uses
     * stay out, and the input can't be emptied by pipes. It needs FE: with none it waits; FE for three crafts makes three
     * chests; a Creative Power Cell beside it runs it at full speed. Switched back, what it holds comes out and it takes no
     * more pipe input.
     */
    private static void standaloneAutocrafter(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
        AutocrafterBlockEntity crafter = h.getBlockEntity(at, AutocrafterBlockEntity.class);
        Item P = Items.OAK_PLANKS;
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, P, P, Items.AIR, P, P, P, P), new ItemStack(Items.CHEST))));
        h.assertFalse(crafter.isStandalone(), "a new Autocrafter works for the network's jobs");
        var handler = pipes(h, at);
        h.assertValueEqual(pipeIn(handler, P, 10), 0, "and takes no pipe input");
        crafter.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        h.assertTrue(crafter.setStandalone(true, null), "switched to work on its own");
        h.assertTrue(crafter.getDisks().isEmpty(), "its memory disk came out");
        h.assertValueEqual(dropped(h, at, ModItems.IRON_DISK.get()), 1, "(onto the ground, with no player to give it to)");
        h.assertValueEqual(pipeIn(handler, Items.DIRT, 10), 0, "no pattern uses dirt");
        h.assertValueEqual(pipeIn(handler, P, 64), 64, "planks go in");
        h.startSequence()
                .thenExecuteAfter(30, () -> {
                    h.assertValueEqual(crafter.standalone().output().countItem(Items.CHEST), 0, "no power, no crafts");
                    h.assertTrue(crafter.starved(), "it says it needs power");
                    h.assertValueEqual(feIn(h, at, 3 * AutocrafterBlockEntity.STANDALONE_CRAFT_FE), 3 * AutocrafterBlockEntity.STANDALONE_CRAFT_FE,
                            "it takes FE");
                })
                .thenExecuteAfter(30, () -> {
                    h.assertValueEqual(crafter.standalone().output().countItem(Items.CHEST), 3, "FE for three crafts makes three chests");
                    h.setBlock(new BlockPos(1, 1, 2), ModBlocks.CREATIVE_POWER_CELL.get());
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(Items.CHEST), 8, "eight chests made"))
                .thenExecute(() -> {
                    h.assertValueEqual(crafter.standalone().count(P), 0, "all planks used");
                    h.assertValueEqual(pipeOut(handler, Items.CHEST, 64), 8, "pipes take the chests");
                    h.assertValueEqual(pipeIn(handler, P, 16), 16, "more planks");
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(Items.CHEST), 2, "two more chests"))
                .thenExecute(() -> {
                    h.assertValueEqual(pipeIn(handler, P, 3), 3, "three planks wait in the input");
                    h.assertValueEqual(pipeOut(handler, P, 3), 0, "pipes can't take from the input");
                    crafter.standalone().keep().setItem(0, new ItemStack(Items.SHEARS));
                    h.assertTrue(crafter.setStandalone(false, null), "switched back to work for jobs");
                    h.assertTrue(crafter.standalone().isEmpty(), "nothing left inside");
                    h.assertValueEqual(dropped(h, at, Items.CHEST), 2, "its chests came out");
                    h.assertValueEqual(dropped(h, at, P), 3, "and the planks waiting in its input");
                    h.assertValueEqual(dropped(h, at, Items.SHEARS), 1, "and what it kept");
                    h.assertValueEqual(pipeIn(handler, P, 5), 0, "it takes no pipe input now");
                })
                .thenSucceed();
    }

    /**
     * An Autocrafter with a job can't be switched to work on its own. Once switched, on a network with storage, it takes no
     * jobs and its patterns don't make anything craftable there. Planks coming into the network go to it before the disk;
     * the chests it makes go into storage, with the network's power.
     */
    private static void standaloneOnANetwork(GameTestHelper h) {
        AutocrafterBlockEntity crafter = crafterNetwork(h);
        Item P = Items.OAK_PLANKS;
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, P, P, Items.AIR, P, P, P, P), new ItemStack(Items.CHEST))));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(P), 24, false);
        request(h, crafter, Items.CHEST, 2);
        h.assertFalse(crafter.setStandalone(true, null), "not while it has a job");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(crafter.queueSize(), 0, "the job is done"))
                .thenExecute(() -> {
                    h.assertTrue(crafter.setStandalone(true, null), "now it switches");
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertTrue(n.autocrafters().isEmpty(), "the network has no Autocrafter for jobs now");
                    h.assertFalse(n.patterns().containsKey(ItemResource.of(Items.CHEST)), "and chests aren't craftable there");
                    h.assertValueEqual(n.insert(ItemResource.of(P), 16, false), 16L, "planks come into the network");
                    h.assertValueEqual(crafter.standalone().count(P), 16, "and go to the Autocrafter first");
                    h.assertValueEqual(n.insert(ItemResource.of(Items.DIRT), 4, false), 4L, "dirt goes to the disk");
                })
                .thenWaitUntil(() -> h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.CHEST)), 4L,
                        "its chests go into storage"))
                .thenExecute(() -> {
                    h.assertTrue(crafter.standalone().output().isEmpty(), "none left in its output");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(P)), 8L, "the stored planks weren't touched");
                })
                .thenSucceed();
    }

    /**
     * The layout from the request: an Importer on a cable feeds an Autocrafter working on its own; an Interface on its
     * other side is where its network ends. With no power the Importer's network is down; an FE Card in the Interface
     * powers the Autocrafter from the storage network, and the Autocrafter keeps its own network running. Planks go in,
     * the chests go through the Interface into storage, and so do the seeds (no pattern uses them, so they pass on).
     */
    private static void standaloneJunction(GameTestHelper h) {
        Item P = Items.OAK_PLANKS;
        BlockPos chestAt = new BlockPos(0, 1, 0);
        h.setBlock(chestAt, Blocks.CHEST);
        var chest = h.getBlockEntity(chestAt, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 5));
        chest.setItem(1, new ItemStack(P, 16));
        IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.WEST, dev.ironvault.bus.PartType.IMPORTER);
        BlockPos at = new BlockPos(2, 1, 0);
        h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
        AutocrafterBlockEntity crafter = h.getBlockEntity(at, AutocrafterBlockEntity.class);
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, P, P, Items.AIR, P, P, P, P), new ItemStack(Items.CHEST))));
        crafter.setStandalone(true, null);
        BlockPos ifaceAt = new BlockPos(3, 1, 0);
        h.setBlock(ifaceAt, ModBlocks.INTERFACE.get());
        h.setBlock(new BlockPos(4, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.getBlockEntity(new BlockPos(4, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var cell = IronvaultGameTests.powerCell(h, new BlockPos(4, 1, 1), dev.ironvault.power.PowerCellBlockEntity.CAPACITY);
        var level = h.getLevel();
        StorageNetwork sub = network(h, new BlockPos(1, 1, 0));
        h.assertTrue(sub.contains(level, h.absolutePos(at)), "the Autocrafter is on the Importer's network");
        h.assertFalse(sub.contains(level, h.absolutePos(ifaceAt)), "the Interface isn't: that network ends there");
        h.assertFalse(network(h, ifaceAt).contains(level, h.absolutePos(at)), "and the Autocrafter isn't on the storage network");
        h.startSequence()
                .thenExecuteAfter(40, () -> {
                    h.assertValueEqual(IronvaultGameTests.count(chest, P), 16, "no power came in: the Importer's network is down");
                    h.getBlockEntity(ifaceAt, dev.ironvault.iface.InterfaceBlockEntity.class).logic().energy().card()
                            .setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(network(h, ifaceAt).count(ItemResource.of(Items.CHEST)), 2L, "both chests went through the Interface into storage");
                    h.assertValueEqual(network(h, ifaceAt).count(ItemResource.of(Items.WHEAT_SEEDS)), 5L, "and the seeds, which no pattern uses, passed on too");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(IronvaultGameTests.count(chest, P), 0, "the Importer took the planks");
                    h.assertValueEqual(IronvaultGameTests.count(chest, Items.WHEAT_SEEDS), 0, "and the seeds");
                    h.assertTrue(crafter.standalone().output().isEmpty(), "nothing left in its output");
                    h.assertTrue(cell.getEnergy() < dev.ironvault.power.PowerCellBlockEntity.CAPACITY, "the power came from the storage network");
                    // An ingredient never passes on: with the input full, it waits where it is
                    for (int i = 0; i < 9; i++) crafter.standalone().input().setItem(i, new ItemStack(P, 64));
                    StorageNetwork importers = network(h, new BlockPos(1, 1, 0));
                    h.assertValueEqual(importers.insert(ItemResource.of(P), 10, true), 0L, "with the input full, planks aren't taken");
                    h.assertValueEqual(importers.insert(ItemResource.of(Items.WHEAT_SEEDS), 3, true), 3L, "while seeds still pass on");
                })
                .thenSucceed();
    }

    /** Two Autocrafters working on their own share one Interface: each pushes its results into it and takes power through it. */
    private static void standaloneSharedInterface(GameTestHelper h) {
        Item P = Items.OAK_PLANKS, A = Items.AIR;
        BlockPos ifaceAt = new BlockPos(1, 1, 1);
        h.setBlock(ifaceAt, ModBlocks.INTERFACE.get());
        h.getBlockEntity(ifaceAt, dev.ironvault.iface.InterfaceBlockEntity.class).logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
        h.setBlock(new BlockPos(1, 1, 2), ModBlocks.DISK_DRIVE.get());
        h.getBlockEntity(new BlockPos(1, 1, 2), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        powered(h, new BlockPos(1, 1, 3));
        BlockPos left = new BlockPos(0, 1, 1), right = new BlockPos(2, 1, 1);
        h.setBlock(left, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(right, ModBlocks.AUTOCRAFTER.get());
        AutocrafterBlockEntity chests = h.getBlockEntity(left, AutocrafterBlockEntity.class);
        AutocrafterBlockEntity tables = h.getBlockEntity(right, AutocrafterBlockEntity.class);
        chests.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, P, P, A, P, P, P, P), new ItemStack(Items.CHEST))));
        tables.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, A, P, P, A, A, A, A), new ItemStack(Items.CRAFTING_TABLE))));
        chests.setStandalone(true, null);
        tables.setStandalone(true, null);
        h.assertValueEqual(pipeIn(pipes(h, left), P, 16), 16, "planks for two chests");
        h.assertValueEqual(pipeIn(pipes(h, right), P, 8), 8, "planks for two crafting tables");
        h.succeedWhen(() -> {
            StorageNetwork main = network(h, ifaceAt);
            h.assertValueEqual(main.count(ItemResource.of(Items.CHEST)), 2L, "the chests went in");
            h.assertValueEqual(main.count(ItemResource.of(Items.CRAFTING_TABLE)), 2L, "and the crafting tables");
        });
    }

    /**
     * Two Autocrafters side by side, working on their own, share a network: the ingots the first makes go to the second
     * (a pattern there uses them), not into storage, and the FE the second takes through its Interface reaches the first.
     */
    private static void standaloneRow(GameTestHelper h) {
        Item N = Items.IRON_NUGGET, I = Items.IRON_INGOT, A = Items.AIR;
        BlockPos first = new BlockPos(0, 1, 1), second = new BlockPos(1, 1, 1), ifaceAt = new BlockPos(2, 1, 1);
        h.setBlock(first, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(second, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(ifaceAt, ModBlocks.INTERFACE.get());
        h.getBlockEntity(ifaceAt, dev.ironvault.iface.InterfaceBlockEntity.class).logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
        h.setBlock(new BlockPos(2, 1, 2), ModBlocks.DISK_DRIVE.get());
        h.getBlockEntity(new BlockPos(2, 1, 2), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        powered(h, new BlockPos(2, 1, 3));
        AutocrafterBlockEntity ingots = h.getBlockEntity(first, AutocrafterBlockEntity.class);
        AutocrafterBlockEntity shears = h.getBlockEntity(second, AutocrafterBlockEntity.class);
        ingots.getPatterns().setItem(0, encoded(new PatternData(stacks(N, N, N, N, N, N, N, N, N), new ItemStack(I))));
        shears.getPatterns().setItem(0, encoded(new PatternData(stacks(A, I, A, I, A, A, A, A, A), new ItemStack(Items.SHEARS))));
        ingots.setStandalone(true, null);
        shears.setStandalone(true, null);
        h.assertValueEqual(pipeIn(pipes(h, first), N, 18), 18, "nuggets for two ingots");
        h.succeedWhen(() -> {
            StorageNetwork main = network(h, ifaceAt);
            h.assertValueEqual(main.count(ItemResource.of(Items.SHEARS)), 1L, "shears made from the first one's ingots");
            h.assertValueEqual(main.count(ItemResource.of(I)), 0L, "the ingots didn't go into storage");
            h.assertTrue(ingots.standalone().output().isEmpty(), "nothing left in the first one's output");
        });
    }

    /**
     * A pattern set to send its result back: the ingots go into the input, where the shears pattern uses them. Set back to
     * the output, the next ingot goes there. A result no pattern uses (shears) goes to the output even when sent back.
     */
    private static void standaloneLoopPattern(GameTestHelper h) {
        Item N = Items.IRON_NUGGET, I = Items.IRON_INGOT, A = Items.AIR;
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(new BlockPos(1, 1, 2), ModBlocks.CREATIVE_POWER_CELL.get());
        AutocrafterBlockEntity crafter = h.getBlockEntity(at, AutocrafterBlockEntity.class);
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(N, N, N, N, N, N, N, N, N), new ItemStack(I))));
        crafter.getPatterns().setItem(1, encoded(new PatternData(stacks(A, I, A, I, A, A, A, A, A), new ItemStack(Items.SHEARS))));
        crafter.setStandalone(true, null);
        crafter.toggleLoop(0);
        h.assertTrue(crafter.loops(0), "the ingot pattern sends its result back");
        h.assertValueEqual(pipeIn(pipes(h, at), N, 18), 18, "nuggets for two ingots");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(Items.SHEARS), 1, "shears from the ingots"))
                .thenExecute(() -> {
                    h.assertValueEqual(crafter.standalone().output().countItem(I), 0, "no ingot went to the output");
                    h.assertValueEqual(crafter.standalone().count(I), 0, "both were used");
                    crafter.toggleLoop(0);
                    h.assertValueEqual(pipeIn(pipes(h, at), N, 9), 9, "nuggets for one more");
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(I), 1, "now the ingot goes to the output"))
                .thenExecute(() -> {
                    // Shears sent back too: no pattern here uses them, so they still go to the output
                    crafter.toggleLoop(0);
                    crafter.toggleLoop(1);
                    h.assertValueEqual(pipeIn(pipes(h, at), N, 18), 18, "nuggets for two more ingots");
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(Items.SHEARS), 2,
                        "shears nothing uses still come out"))
                .thenSucceed();
    }

    /**
     * Reserved input slots take only their item, on top of the free slot each item gets, so a flood of planks can't leave
     * coal without room; the Keep slots are never used for an ingredient that doesn't come back, and pipes can't reach
     * them.
     */
    private static void standaloneReservedAndKeep(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(new BlockPos(1, 1, 2), ModBlocks.CREATIVE_POWER_CELL.get());
        AutocrafterBlockEntity crafter = h.getBlockEntity(at, AutocrafterBlockEntity.class);
        crafter.setStandalone(true, null);
        Item P = Items.OAK_PLANKS, A = Items.AIR;
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(P, P, P, P, A, P, P, P, P), new ItemStack(Items.CHEST))));
        crafter.getPatterns().setItem(1, encoded(new PatternData(stacks(Items.COAL, A, A, Items.STICK, A, A, A, A, A), new ItemStack(Items.TORCH, 4))));
        var sc = crafter.standalone();
        sc.reserve(0, new ItemStack(P));
        sc.reserve(1, new ItemStack(P));
        sc.reserve(2, new ItemStack(Items.COAL));
        sc.reserve(3, new ItemStack(Items.STICK));
        sc.keep().setItem(0, new ItemStack(P, 64));
        var handler = pipes(h, at);
        h.assertValueEqual(pipeIn(handler, P, 1000), 448, "planks fill their two reserved slots and every free one");
        h.assertFalse(sc.input().getItem(2).is(P) || sc.input().getItem(3).is(P), "the slots reserved for coal and sticks took no planks");
        h.assertFalse(sc.input().canPlaceItem(2, new ItemStack(Items.STICK)), "nor would coal's take sticks");
        h.assertFalse(sc.input().canPlaceItem(8, new ItemStack(Items.DIRT)), "and nothing no pattern uses goes in");
        h.assertValueEqual(pipeIn(handler, Items.STICK, 64), 64, "sticks get their reserved slot");
        h.assertValueEqual(pipeIn(handler, Items.COAL, 64), 64, "coal gets its reserved slot");
        h.assertTrue(sc.input().getItem(2).is(Items.COAL), "in the reserved slot");
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertValueEqual(sc.count(P), 0, "all piped planks used");
                    h.assertValueEqual(sc.count(Items.COAL), 0, "all coal used");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(sc.output().countItem(Items.CHEST), 56, "56 chests");
                    h.assertValueEqual(sc.output().countItem(Items.TORCH), 256, "256 torches");
                    h.assertValueEqual(sc.kept(P), 64, "the planks in Keep weren't used: they don't come back");
                    h.assertValueEqual(pipeOut(handler, P, 64), 0, "pipes can't take from Keep");
                    h.assertTrue(sc.reserved(0).is(P) && sc.reserved(2).is(Items.COAL), "the reservations stay when the slots empty");
                })
                .thenSucceed();
    }

    /**
     * Working on its own with Mystical Agriculture's recipes: the Master Infusion Crystal comes back unchanged and stays in
     * the input for every craft; a regular Infusion Crystal comes back worn and is used until it breaks.
     */
    private static void standaloneKeepsCrystals(GameTestHelper h) {
        java.util.function.Function<String, Item> ma = id -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("mysticalagriculture", id));
        Item inferium = ma.apply("inferium_essence"), prudentium = ma.apply("prudentium_essence");
        Item master = ma.apply("master_infusion_crystal"), crystal = ma.apply("infusion_crystal");
        Item A = Items.AIR, I = inferium;
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
        h.setBlock(new BlockPos(1, 1, 2), ModBlocks.CREATIVE_POWER_CELL.get());
        AutocrafterBlockEntity crafter = h.getBlockEntity(at, AutocrafterBlockEntity.class);
        crafter.setStandalone(true, null);
        crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(A, I, A, I, master, I, A, I, A), new ItemStack(prudentium))));
        var handler = pipes(h, at);
        h.assertValueEqual(pipeIn(handler, master, 20), 9, "Master Infusion Crystals (they don't stack) fill every free slot");
        // Taken back out of the input and put in Keep, where the player keeps it
        crafter.standalone().input().clearContent();
        crafter.standalone().keep().setItem(0, new ItemStack(master));
        h.assertValueEqual(pipeIn(handler, inferium, 32), 32, "essence in");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(prudentium), 8, "eight crafts"))
                .thenExecute(() -> {
                    h.assertValueEqual(crafter.standalone().kept(master), 1, "the crystal stays in Keep");
                    h.assertValueEqual(crafter.standalone().output().countItem(master), 0, "and never reaches the output");
                    // Now a regular crystal, which wears
                    crafter.standalone().input().clearContent();
                    crafter.standalone().output().clearContent();
                    crafter.getPatterns().setItem(0, encoded(new PatternData(stacks(A, I, A, I, crystal, I, A, I, A), new ItemStack(prudentium), true)));
                    crafter.standalone().keep().clearContent();
                    h.assertValueEqual(pipeIn(handler, crystal, 1), 1, "an Infusion Crystal, piped into the input this time");
                    h.assertValueEqual(pipeIn(handler, inferium, 16), 16, "essence for four crafts");
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.standalone().output().countItem(prudentium), 4, "four crafts with one crystal"))
                .thenExecute(() -> {
                    ItemStack worn = ItemStack.EMPTY;
                    for (int i = 0; i < crafter.standalone().input().getContainerSize(); i++) {
                        if (crafter.standalone().input().getItem(i).is(crystal)) worn = crafter.standalone().input().getItem(i);
                    }
                    h.assertFalse(worn.isEmpty(), "the worn crystal stays in the input");
                    h.assertValueEqual(worn.getDamageValue(), 4, "worn by four crafts");
                })
                .thenSucceed();
    }

    private static dev.ironvault.crafting.PatternTree.Row row(dev.ironvault.crafting.PatternTree.Result result, Item item) {
        for (var r : result.rows()) if (r.item().getItem() == item) return r;
        return null;
    }

    /**
     * The pattern tree, with vanilla's recipes: a piston needs planks (a new pattern, from logs, which are raw), iron and
     * redstone (raw); planks the network can craft already stop there; ticking a raw material gives it a pattern (iron
     * from nuggets, never from unpacking a block); glass only comes from a furnace, so it waits for a tick; and a
     * netherite sword's tree copies its template and makes its diamond sword, sticks included.
     */
    private static void patternTreeRules(GameTestHelper h) {
        var level = h.getLevel();
        Item P = Items.OAK_PLANKS, C = Items.COBBLESTONE;
        PatternData piston = new PatternData(stacks(P, P, P, C, Items.IRON_INGOT, C, C, Items.REDSTONE, C), new ItemStack(Items.PISTON));
        h.assertTrue(piston.findRecipe(level).isPresent(), "the piston pattern is vanilla's");
        var S = dev.ironvault.crafting.PatternTree.Status.class;
        java.util.function.ToLongFunction<ItemResource> none = r -> 0;
        var tree = dev.ironvault.crafting.PatternTree.build(piston, level, java.util.Set.of(), none, Map.of(), true);
        h.assertTrue(tree.rows().getFirst().item().getItem() == Items.PISTON && tree.rows().getFirst().depth() == 0, "the piston is the top row");
        h.assertTrue(row(tree, P).status() == dev.ironvault.crafting.PatternTree.Status.ENCODE, "planks get a pattern");
        h.assertTrue(row(tree, Items.OAK_LOG).status() == dev.ironvault.crafting.PatternTree.Status.RAW, "logs are raw");
        h.assertTrue(row(tree, Items.IRON_INGOT).status() == dev.ironvault.crafting.PatternTree.Status.RAW, "iron is raw");
        h.assertTrue(row(tree, Items.REDSTONE).status() == dev.ironvault.crafting.PatternTree.Status.RAW, "redstone is raw");
        h.assertValueEqual(tree.patterns().size(), 2, "the piston and the planks: " + tree.rows().stream()
                .map(r -> r.item().getItem() + "=" + r.status() + (r.pattern() == null ? "" : " " + r.pattern().ingredients().keySet())).toList());
        h.assertTrue(row(tree, P).depth() == 1 && row(tree, Items.OAK_LOG).depth() == 2, "logs sit under the planks");

        var crafted = dev.ironvault.crafting.PatternTree.build(piston, level, java.util.Set.of(ItemResource.of(P)), none, Map.of(), true);
        h.assertTrue(row(crafted, P).status() == dev.ironvault.crafting.PatternTree.Status.HAS_PATTERN, "planks with a pattern stop there");
        h.assertTrue(row(crafted, Items.OAK_LOG) == null, "and nothing under them");
        h.assertValueEqual(crafted.patterns().size(), 1, "only the piston");

        var iron = dev.ironvault.crafting.PatternTree.build(piston, level, java.util.Set.of(), none,
                Map.of(ItemResource.of(Items.IRON_INGOT), new dev.ironvault.crafting.PatternTree.Choice(1, -1)), true);
        var ironRow = row(iron, Items.IRON_INGOT);
        h.assertTrue(ironRow.status() == dev.ironvault.crafting.PatternTree.Status.ENCODE, "ticked iron gets a pattern");
        h.assertTrue(ironRow.pattern() != null && ironRow.pattern().inputs().stream().anyMatch(st -> st.is(Items.IRON_NUGGET)),
                "from nuggets: " + ironRow.pattern());
        h.assertTrue(ironRow.pattern().inputs().stream().noneMatch(st -> st.is(Items.IRON_BLOCK)), "never from unpacking a block");
        var unticked = dev.ironvault.crafting.PatternTree.build(piston, level, java.util.Set.of(), none,
                Map.of(ItemResource.of(P), new dev.ironvault.crafting.PatternTree.Choice(2, -1)), true);
        h.assertTrue(row(unticked, P).status() == dev.ironvault.crafting.PatternTree.Status.EXCLUDED && row(unticked, Items.OAK_LOG) == null,
                "unticked planks: no pattern, nothing under them");

        Item G = Items.GLASS;
        PatternData panes = new PatternData(stacks(G, G, G, G, G, G, Items.AIR, Items.AIR, Items.AIR), new ItemStack(Items.GLASS_PANE, 16));
        h.assertTrue(panes.findRecipe(level).isPresent(), "the glass pane pattern is vanilla's");
        var glass = dev.ironvault.crafting.PatternTree.build(panes, level, java.util.Set.of(), none, Map.of(), true);
        h.assertTrue(row(glass, G).status() == dev.ironvault.crafting.PatternTree.Status.FURNACE, "glass only comes from a furnace");
        var glassTicked = dev.ironvault.crafting.PatternTree.build(panes, level, java.util.Set.of(), none,
                Map.of(ItemResource.of(G), new dev.ironvault.crafting.PatternTree.Choice(1, -1)), true);
        h.assertTrue(row(glassTicked, G).pattern() != null && row(glassTicked, G).pattern().processing(), "ticked, it's a processing pattern");

        var sword = dev.ironvault.crafting.PatternTree.build(netheriteSword(), level, java.util.Set.of(), none, Map.of(), true);
        var template = row(sword, T);
        h.assertTrue(template.status() == dev.ironvault.crafting.PatternTree.Status.ENCODE && template.pattern().seed() == 1,
                "the template is copied from one in storage: " + template.pattern());
        h.assertTrue(row(sword, Items.DIAMOND_SWORD).status() == dev.ironvault.crafting.PatternTree.Status.ENCODE, "the diamond sword gets a pattern");
        h.assertTrue(row(sword, Items.STICK).status() == dev.ironvault.crafting.PatternTree.Status.ENCODE, "and its sticks");
        h.assertTrue(row(sword, Items.DIAMOND).status() == dev.ironvault.crafting.PatternTree.Status.RAW, "diamonds are raw");
        h.assertTrue(row(sword, Items.NETHERITE_INGOT).status() == dev.ironvault.crafting.PatternTree.Status.RAW, "netherite is raw");
        h.succeed();
    }

    /**
     * The Charging Card tops up what the player carries from the network's FE disks, as fast as each item takes it, and
     * only while the terminal reaches the network.
     */
    private static void chargingCard(GameTestHelper h) {
        var player = IronvaultGameTests.wirelessPlayer(h, ModItems.CHARGING_CARD.get());
        ItemStack disk = new ItemStack(ModItems.COPPER_ENERGY_DISK.get());
        UUID id = UUID.randomUUID();
        disk.set(ModComponents.DISK_ID.get(), id);
        EnergyDiskSavedData.get(h.getLevel().getServer()).set(id, 1_000_000);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(1, disk);
        SimpleEnergyHandler battery = new SimpleEnergyHandler(50_000, 20_000, 0);
        ItemStack compass = new ItemStack(Items.COMPASS);
        player.getInventory().setItem(0, compass);
        WirelessCards.testItemEnergy = s -> s == player.getInventory().getItem(0) ? battery : null;
        ItemStack terminal = player.getInventory().getItem(4);
        h.startSequence()
                .thenExecuteAfter(2, () -> {
                    try {
                        WirelessCards.charge(player, terminal);
                        h.assertValueEqual(battery.getAmountAsInt(), 20_000, "charged as fast as it takes FE");
                        h.assertValueEqual(EnergyDiskSavedData.get(h.getLevel().getServer()).get(id), 980_000L, "from the FE disk");
                        WirelessCards.charge(player, terminal);
                        WirelessCards.charge(player, terminal);
                        WirelessCards.charge(player, terminal);
                        h.assertValueEqual(battery.getAmountAsInt(), 50_000, "until full");
                        h.assertValueEqual(EnergyDiskSavedData.get(h.getLevel().getServer()).get(id), 950_000L, "and no more");
                        // Out of range: nothing more
                        battery.set(0);
                        player.setPos(player.getX() + 500, player.getY(), player.getZ());
                        WirelessCards.charge(player, terminal);
                        h.assertValueEqual(battery.getAmountAsInt(), 0, "out of range, no charge");
                    } finally {
                        WirelessCards.testItemEnergy = null;
                    }
                })
                .thenSucceed();
    }
}
