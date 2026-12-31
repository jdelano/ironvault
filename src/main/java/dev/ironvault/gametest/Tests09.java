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
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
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
}
