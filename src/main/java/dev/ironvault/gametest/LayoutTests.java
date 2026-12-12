package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.count;
import static dev.ironvault.gametest.IronvaultGameTests.network;
import static dev.ironvault.gametest.IronvaultGameTests.part;
import static dev.ironvault.gametest.IronvaultGameTests.powered;

import dev.ironvault.bus.PartType;
import dev.ironvault.bus.PatternProviderPart;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.CraftingPlan;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.crafting.PatternProviderLogic;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Pattern Providers and machines with a crafting grid (such as Eternal Blade's Eternal Forge): blocks in the
 * {@code ironvault:keeps_pattern_layout} tag get pattern input {@code i} in slot {@code i}, and the redstone pulse
 * option gives one pulse per delivery. A barrel stands in for such a machine: tags can't be changed while the game
 * runs, so the tests treat barrels as tagged ({@link PatternProviderLogic#testLayoutBlock}).
 */
final class LayoutTests {
    private LayoutTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("pattern_layout_kept_for_tagged_blocks", () -> LayoutTests::layoutKept);
        tests.register("pattern_provider_redstone_pulse", () -> LayoutTests::redstonePulse);
        tests.register("grid_machine_job_end_to_end", () -> LayoutTests::gridMachineJob);
    }

    /** Glowstone dust in input 1 over two iron ingots in input 4, making a gold ingot: a layout that only works in place. */
    private static PatternData gridPattern() {
        List<ItemStack> in = new ArrayList<>();
        for (int i = 0; i < PatternData.INPUTS; i++) in.add(ItemStack.EMPTY);
        in.set(1, new ItemStack(Items.GLOWSTONE_DUST));
        in.set(4, new ItemStack(Items.IRON_INGOT, 2));
        return PatternData.processing(in, List.of(new ItemStack(Items.GOLD_INGOT)));
    }

    private static ItemStack encoded(PatternData data) {
        ItemStack stack = new ItemStack(ModItems.ENCODED_PATTERN.get());
        stack.set(ModComponents.PATTERN.get(), data);
        return stack;
    }

    /** Counts rising edges of the redstone signal a block receives, sampled once a tick. */
    private static final class Edges {
        private final GameTestHelper h;
        private final BlockPos abs;
        private boolean was;
        int rising;
        /** Whether any sample saw strong power into the block (a pulse should be weak power only). */
        boolean strong;

        Edges(GameTestHelper h, BlockPos rel) {
            this.h = h;
            this.abs = h.absolutePos(rel);
        }

        /** Samples the signal; returns true on a rising edge. */
        boolean sample() {
            boolean on = h.getLevel().hasNeighborSignal(abs);
            if (h.getLevel().getDirectSignalTo(abs) > 0) strong = true;
            boolean edge = on && !was;
            if (edge) rising++;
            was = on;
            return edge;
        }
    }

    /**
     * A tagged block gets input i in slot i and its other slots are left alone; a slot holding something else blocks the
     * whole delivery; an untagged block gets the usual delivery.
     */
    private static void layoutKept(GameTestHelper h) {
        PatternProviderLogic.testLayoutBlock = Blocks.BARREL;
        PatternData pattern = gridPattern();

        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 0), Blocks.BARREL);
        PatternProviderLogic tagged = h.getBlockEntity(new BlockPos(0, 1, 0), PatternProviderBlockEntity.class).logic();
        BarrelBlockEntity barrel = h.getBlockEntity(new BlockPos(1, 1, 0), BarrelBlockEntity.class);
        barrel.setItem(7, new ItemStack(Items.STICK, 5));
        h.assertTrue(tagged.push(pattern) != null, "the tagged block took the batch");
        h.assertTrue(barrel.getItem(1).is(Items.GLOWSTONE_DUST) && barrel.getItem(1).getCount() == 1, "input 1 went into slot 1");
        h.assertTrue(barrel.getItem(4).is(Items.IRON_INGOT) && barrel.getItem(4).getCount() == 2, "input 4, both ingots, went into slot 4");
        h.assertTrue(barrel.getItem(7).is(Items.STICK) && barrel.getItem(7).getCount() == 5, "slot 7 was left alone");
        for (int i : new int[]{0, 2, 3, 5, 6, 8, 9}) h.assertTrue(barrel.getItem(i).isEmpty(), "slot " + i + " stays empty");
        h.assertTrue(tagged.push(pattern) != null, "a second batch");
        h.assertValueEqual(barrel.getItem(1).getCount(), 2, "the second batch stacked in slot 1");
        h.assertValueEqual(barrel.getItem(4).getCount(), 4, "and in slot 4");

        // A slot holding something else: nothing goes in at all, and nothing goes anywhere else
        h.setBlock(new BlockPos(0, 1, 2), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 2), Blocks.BARREL);
        PatternProviderLogic blocked = h.getBlockEntity(new BlockPos(0, 1, 2), PatternProviderBlockEntity.class).logic();
        BarrelBlockEntity full = h.getBlockEntity(new BlockPos(1, 1, 2), BarrelBlockEntity.class);
        full.setItem(1, new ItemStack(Items.DIRT));
        h.assertTrue(blocked.push(pattern) == null, "a slot holding dirt blocks the delivery");
        h.assertValueEqual(count(full, Items.GLOWSTONE_DUST) + count(full, Items.IRON_INGOT), 0, "nothing went in");
        h.assertValueEqual(count(full, Items.DIRT), 1, "the dirt is still there");

        // An untagged block: the usual delivery, from the first slot
        h.setBlock(new BlockPos(0, 1, 4), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 4), Blocks.CHEST);
        PatternProviderLogic plain = h.getBlockEntity(new BlockPos(0, 1, 4), PatternProviderBlockEntity.class).logic();
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(1, 1, 4), ChestBlockEntity.class);
        h.assertTrue(plain.push(pattern) != null, "the chest took the batch");
        h.assertTrue(chest.getItem(0).is(Items.GLOWSTONE_DUST) && chest.getItem(1).is(Items.IRON_INGOT),
                "an untagged block gets the items from its first slot on");
        h.assertTrue(chest.getItem(4).isEmpty(), "not by position");
        h.succeed();
    }

    /**
     * With the option on, each delivery gives the block it went to exactly one rising edge (three quick deliveries give
     * three), only on that side and as weak power; with it off, none. The slim provider does the same on its side.
     */
    private static void redstonePulse(GameTestHelper h) {
        PatternProviderLogic.testLayoutBlock = Blocks.BARREL;
        PatternData pattern = gridPattern();
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(2, 1, 0), Blocks.BARREL);
        PatternProviderLogic block = h.getBlockEntity(new BlockPos(1, 1, 0), PatternProviderBlockEntity.class).logic();
        Edges barrel = new Edges(h, new BlockPos(2, 1, 0));
        Edges otherSide = new Edges(h, new BlockPos(0, 1, 0));

        var part = (PatternProviderPart) part(h, new BlockPos(1, 1, 3), Direction.EAST, PartType.PATTERN_PROVIDER);
        h.setBlock(new BlockPos(2, 1, 3), Blocks.BARREL);
        Edges partBarrel = new Edges(h, new BlockPos(2, 1, 3));
        Runnable sample = () -> {
            barrel.sample();
            otherSide.sample();
            partBarrel.sample();
        };

        h.startSequence()
                .thenExecute(() -> {
                    block.setRedstonePulse(true);
                    part.logic().setRedstonePulse(true);
                    for (int i = 0; i < 3; i++) h.assertTrue(block.push(pattern) != null, "delivery " + (i + 1));
                    h.assertTrue(part.logic().push(pattern) != null, "the slim provider's delivery");
                    sample.run();
                })
                .thenExecuteFor(30, sample)
                .thenExecute(() -> {
                    h.assertValueEqual(barrel.rising, 3, "three deliveries, three rising edges");
                    h.assertValueEqual(otherSide.rising, 0, "no signal on the provider's other sides");
                    h.assertTrue(!barrel.strong, "the pulse is weak power, so it doesn't reach through the machine");
                    h.assertValueEqual(partBarrel.rising, 1, "the slim provider pulses the machine it faces");
                    h.assertTrue(!partBarrel.strong, "...with weak power too");
                    block.setRedstonePulse(false);
                    h.assertTrue(block.push(pattern) != null, "a delivery with the option off");
                })
                .thenExecuteFor(20, sample)
                .thenExecute(() -> h.assertValueEqual(barrel.rising, 3, "no pulse with the option off"))
                .thenSucceed();
    }

    /**
     * End to end, as with the Eternal Forge: a job asks for three gold ingots; the provider (blocking mode, pulse on) lays
     * each batch in the grid by position and pulses; the "machine" crafts once per rising edge, using up one of each item
     * in the grid and putting the result in slot 9; the provider takes it back and sends the next batch.
     */
    private static void gridMachineJob(GameTestHelper h) {
        PatternProviderLogic.testLayoutBlock = Blocks.BARREL;
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.BARREL);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        AutocrafterBlockEntity crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        PatternProviderLogic provider = h.getBlockEntity(new BlockPos(0, 1, 1), PatternProviderBlockEntity.class).logic();
        BarrelBlockEntity grid = h.getBlockEntity(new BlockPos(0, 1, 2), BarrelBlockEntity.class);
        provider.patterns().setItem(0, encoded(gridPattern()));
        provider.setBlocking(true);
        provider.setRedstonePulse(true);

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.GLOWSTONE_DUST), 3, false);
        net.insert(ItemResource.of(Items.IRON_INGOT), 6, false);
        CraftingPlan plan = CraftingPlan.plan(ItemResource.of(Items.GOLD_INGOT), 3, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan for three gold ingots");
        crafter.addJob(CraftingJob.start(plan, net, null));

        Edges edges = new Edges(h, new BlockPos(0, 1, 2));
        int[] crafts = {0};
        Runnable machine = () -> {
            if (!edges.sample()) return;
            // A press: craft only if the grid holds the recipe, laid out as the pattern has it
            if (!grid.getItem(1).is(Items.GLOWSTONE_DUST) || !grid.getItem(4).is(Items.IRON_INGOT) || grid.getItem(4).getCount() < 2) return;
            for (int i = 0; i < PatternData.INPUTS; i++) h.assertTrue(i == 1 || i == 4 || grid.getItem(i).isEmpty(), "only slots 1 and 4 hold anything");
            grid.removeItem(1, 1);
            grid.removeItem(4, 2);
            ItemStack out = grid.getItem(9);
            if (out.isEmpty()) grid.setItem(9, new ItemStack(Items.GOLD_INGOT));
            else out.grow(1);
            crafts[0]++;
        };
        h.startSequence()
                .thenWaitUntil(() -> {
                    machine.run();
                    h.assertValueEqual(crafter.queueSize(), 0, "the job finished");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(crafts[0], 3, "three crafts");
                    h.assertValueEqual(edges.rising, 3, "one pulse per batch");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.GOLD_INGOT)), 3L, "three gold ingots came back");
                    h.assertValueEqual(count(grid, Items.GLOWSTONE_DUST) + count(grid, Items.IRON_INGOT) + count(grid, Items.GOLD_INGOT), 0,
                            "the grid and output are empty");
                })
                .thenSucceed();
    }
}
