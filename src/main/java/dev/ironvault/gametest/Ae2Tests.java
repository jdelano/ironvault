package dev.ironvault.gametest;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Applied Energistics 2 storage cells in Disk Drives. Only registered when AE2 is installed (-PwithAe2). */
final class Ae2Tests {
    private static boolean infiniteRegistered;

    private Ae2Tests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("ae2_cells_in_drive", () -> Ae2Tests::cellsInDrive);
        tests.register("ae2_infinite_cell", () -> Ae2Tests::infiniteCell);
    }

    private static ItemStack ae2(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("ae2", id)));
    }

    /** Items and fluids go into AE2 cells in a drive, stay on the cell when it's taken out, and come back with it. */
    static void cellsInDrive(GameTestHelper h) {
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        ItemStack itemCell = ae2("item_storage_cell_1k");
        ItemStack fluidCell = ae2("fluid_storage_cell_1k");
        h.assertTrue(DiskDriveBlockEntity.isMedia(itemCell), "the drive takes an AE2 item cell");
        h.assertTrue(DiskDriveBlockEntity.isMedia(fluidCell), "and a fluid cell");
        h.assertTrue(!DiskDriveBlockEntity.isMedia(new ItemStack(Items.STONE)), "but not any item");
        drive.getDisks().setItem(0, itemCell);
        drive.getDisks().setItem(1, fluidCell);
        StorageNetwork net = IronvaultGameTests.network(h, drivePos);
        h.assertTrue(drive.energyUpkeep() == 3, "each cell costs power like a disk");

        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        FluidResource water = FluidResource.of(Fluids.WATER);
        h.assertValueEqual(net.insert(cobble, 100, false), 100L, "items go into the item cell");
        h.assertValueEqual(net.count(cobble), 100L, "and the network sees them");
        h.assertValueEqual(net.insertFluid(water, 3000, false), 3000L, "fluids go into the fluid cell");
        h.assertValueEqual(net.countFluid(water), 3000L, "and the network sees them");
        h.assertValueEqual(net.extract(cobble, 40, false), 40L, "items come back out");
        h.assertValueEqual(net.count(cobble), 60L, "leaving the rest");

        // Taking the cell out writes its contents onto it
        ItemStack out = drive.getDisks().removeItem(0, 1);
        h.assertValueEqual(net.count(cobble), 0L, "a cell taken out leaves the network");
        StorageCell onItem = StorageCells.getCellInventory(out, null);
        h.assertTrue(onItem != null, "the cell item is still a cell");
        h.assertValueEqual(onItem.getAvailableStacks().get(AEItemKey.of(Items.COBBLESTONE)), 60L, "its contents went with it");

        // Back in another drive (an advanced one, with a filter), it brings them along
        BlockPos advancedPos = new BlockPos(0, 1, 1);
        h.setBlock(advancedPos, ModBlocks.ADVANCED_DISK_DRIVE.get());
        DiskDriveBlockEntity advanced = h.getBlockEntity(advancedPos, DiskDriveBlockEntity.class);
        advanced.getDisks().setItem(5, out);
        net = IronvaultGameTests.network(h, advancedPos);
        h.assertValueEqual(net.count(cobble), 60L, "the cell's items are back");
        advanced.filter().setItem(0, new ItemStack(Items.DIRT));
        h.assertValueEqual(net.insert(cobble, 5, false), 0L, "an Advanced Disk Drive's filter applies to its cells");
        h.assertValueEqual(net.insert(ItemResource.of(Items.DIRT), 5, false), 5L, "and lets in what it lists");

        // A Disk Drive and an AE2 cell side by side: both hold what goes in
        drive.getDisks().setItem(2, new ItemStack(ModItems.COPPER_DISK.get()));
        h.assertValueEqual(net.insert(ItemResource.of(Items.SAND), 10, false), 10L, "disks still work next to cells");

        // Saving writes pending changes onto the item as well
        h.assertValueEqual(net.insertFluid(water, 1000, false), 1000L, "more water");
        drive.saveWithoutMetadata(h.getLevel().registryAccess());
        StorageCell savedFluid = StorageCells.getCellInventory(drive.getDisks().getItem(1), null);
        h.assertValueEqual(savedFluid.getAvailableStacks().get(appeng.api.stacks.AEFluidKey.of(Fluids.WATER)), 4000L,
                "a save writes the cell's contents onto it");
        h.succeed();
    }

    /** A cell that reports more than a long can add up (as infinite cells do) doesn't overflow the network's totals. */
    static void infiniteCell(GameTestHelper h) {
        if (!infiniteRegistered) {
            infiniteRegistered = true;
            StorageCells.addCellHandler(new InfiniteHandler());
        }
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(Items.STRUCTURE_VOID));
        drive.getDisks().setItem(1, new ItemStack(Items.STRUCTURE_VOID));
        drive.getDisks().setItem(2, new ItemStack(ModItems.COPPER_DISK.get()));
        StorageNetwork net = IronvaultGameTests.network(h, drivePos);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(net.insert(cobble, 10, false), 10L, "the cells take cobblestone");
        long count = net.count(cobble);
        h.assertTrue(count > 1_000_000_000_000L, "two infinite cells report a huge count, not an overflowed one: " + count);
        h.assertValueEqual(net.extract(cobble, 64, false), 64L, "and give out as much as asked");
        h.succeed();
    }

    /** Structure void acts as an endless supply of cobblestone that also takes any amount of it. */
    private static final class InfiniteHandler implements ICellHandler {
        @Override
        public boolean isCell(ItemStack stack) {
            return stack.is(Items.STRUCTURE_VOID);
        }

        @Override
        public @Nullable StorageCell getCellInventory(ItemStack stack, @Nullable ISaveProvider host) {
            return isCell(stack) ? new InfiniteCell() : null;
        }
    }

    private static final class InfiniteCell implements StorageCell {
        private static final AEKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

        @Override
        public CellState getStatus() {
            return CellState.NOT_EMPTY;
        }

        @Override
        public double getIdleDrain() {
            return 0;
        }

        @Override
        public void persist() {
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return COBBLE.equals(what) ? amount : 0;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return COBBLE.equals(what) ? amount : 0;
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            out.add(COBBLE, Long.MAX_VALUE);
        }

        @Override
        public Component getDescription() {
            return Component.literal("Infinite cobblestone");
        }
    }
}
