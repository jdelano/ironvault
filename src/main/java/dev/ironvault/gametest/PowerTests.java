package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.network;
import static dev.ironvault.gametest.IronvaultGameTests.powerCell;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.iface.InterfaceBlockEntity;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.power.EnergySupply;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.EnergyDiskSavedData;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Game tests for FE disks and the FE Card. */
final class PowerTests {
    private PowerTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("energy_disks_charge_after_cells", () -> PowerTests::energyDisksChargeAfterCells);
        tests.register("upkeep_falls_back_on_energy_disks", () -> PowerTests::upkeepFallsBackOnEnergyDisks);
        tests.register("energy_card_powers_by_priority", () -> PowerTests::energyCardPowersByPriority);
        tests.register("interface_energy_card", () -> PowerTests::interfaceEnergyCard);
    }

    /** A Disk Drive at {@code rel} with an FE disk of the given tier holding {@code fe}. @return the disk's id. */
    private static UUID energyDisk(GameTestHelper h, BlockPos rel, ItemStack disk, long fe) {
        h.setBlock(rel, ModBlocks.DISK_DRIVE.get());
        UUID id = UUID.randomUUID();
        disk.set(ModComponents.DISK_ID.get(), id);
        EnergyDiskSavedData.get(h.getLevel().getServer()).set(id, fe);
        h.getBlockEntity(rel, DiskDriveBlockEntity.class).getDisks().setItem(0, disk);
        return id;
    }

    private static long fe(GameTestHelper h, UUID disk) {
        return EnergyDiskSavedData.get(h.getLevel().getServer()).get(disk);
    }

    private static int insert(EnergyHandler handler, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int n = handler.insert(amount, tx);
            tx.commit();
            return n;
        }
    }

    /**
     * FE into a cable fills the Power Cells first; only what they can't take charges the FE disks. A full Power Cell
     * passes what it can't hold on to the disks too, and an offline network charges no disk.
     */
    private static void energyDisksChargeAfterCells(GameTestHelper h) {
        UUID disk = energyDisk(h, new BlockPos(0, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 0);
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(1, 1, 0), 10_000);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.CABLE.get());
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(nw.isPowered(), "network runs");
        EnergyHandler cable = h.getLevel().getCapability(Capabilities.Energy.BLOCK, h.absolutePos(new BlockPos(0, 1, 1)), Direction.UP);
        h.assertTrue(cable != null, "the cable takes FE");

        int before = cell.getEnergy();
        h.assertValueEqual(insert(cable, 50_000), 50_000, "all taken");
        h.assertValueEqual(cell.getEnergy(), before + 50_000, "a cell with room takes it all at once, however much");
        h.assertValueEqual(fe(h, disk), 0L, "the disk gets nothing while the cell has room");

        cell.setEnergy(PowerCellBlockEntity.CAPACITY - 300);
        h.assertValueEqual(insert(cable, 1000), 1000, "all taken");
        h.assertValueEqual(cell.getEnergy(), PowerCellBlockEntity.CAPACITY, "the cell fills first");
        h.assertValueEqual(fe(h, disk), 700L, "the rest charges the disk");

        EnergyHandler cellSide = h.getLevel().getCapability(Capabilities.Energy.BLOCK, h.absolutePos(new BlockPos(1, 1, 0)), Direction.UP);
        h.assertValueEqual(insert(cellSide, 500), 500, "a full cell passes FE on");
        h.assertValueEqual(fe(h, disk), 1200L, "to the disk");

        // A second network that is offline: its cell is empty, so its disk is not charged
        UUID offDisk = energyDisk(h, new BlockPos(4, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 0);
        PowerCellBlockEntity offCell = powerCell(h, new BlockPos(5, 1, 0), 0);
        h.setBlock(new BlockPos(4, 1, 1), ModBlocks.CABLE.get());
        StorageNetwork off = network(h, new BlockPos(4, 1, 0));
        h.assertFalse(off.isPowered(), "no power: offline");
        EnergyHandler offCable = h.getLevel().getCapability(Capabilities.Energy.BLOCK, h.absolutePos(new BlockPos(4, 1, 1)), Direction.UP);
        insert(offCable, 5000);
        h.assertValueEqual(offCell.getEnergy(), 5000, "its cell charges, with no limit on the rate");
        h.assertValueEqual(fe(h, offDisk), 0L, "an offline network charges no disk");
        h.succeed();
    }

    /** With the Power Cells empty the network runs on its FE disks; a Creative Power Cell keeps them full. */
    private static void upkeepFallsBackOnEnergyDisks(GameTestHelper h) {
        UUID disk = energyDisk(h, new BlockPos(0, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 1000);
        powerCell(h, new BlockPos(1, 1, 0), 0);
        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(nw.isPowered(), "runs on the FE disk");
        h.assertValueEqual(fe(h, disk), 1000L - nw.upkeep(), "the disk pays the upkeep");

        UUID empty = energyDisk(h, new BlockPos(4, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 0);
        powerCell(h, new BlockPos(5, 1, 0), 0);
        h.assertFalse(network(h, new BlockPos(4, 1, 0)).isPowered(), "an empty cell and an empty disk: offline");

        UUID creative = energyDisk(h, new BlockPos(0, 1, 3), new ItemStack(ModItems.IRON_ENERGY_DISK.get()), 0);
        h.setBlock(new BlockPos(1, 1, 3), ModBlocks.CREATIVE_POWER_CELL.get());
        h.assertTrue(network(h, new BlockPos(0, 1, 3)).isPowered(), "creative power");
        h.assertValueEqual(fe(h, creative), ModItems.IRON_ENERGY_DISK.get().capacity(), "a Creative Power Cell fills the disk");
        h.assertValueEqual(fe(h, empty), 0L, "untouched");
        h.succeed();
    }

    /**
     * Two Pattern Providers with FE Cards, each facing a machine that takes 1,000 FE, and 1,500 FE on the disk: the
     * higher priority is served in full first. Without its card a provider sends nothing.
     */
    private static void energyCardPowersByPriority(GameTestHelper h) {
        UUID disk = energyDisk(h, new BlockPos(0, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 1500);
        powerCell(h, new BlockPos(1, 1, 0), PowerCellBlockEntity.CAPACITY);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity low = h.getBlockEntity(new BlockPos(0, 1, 1), PatternProviderBlockEntity.class);
        PatternProviderBlockEntity high = h.getBlockEntity(new BlockPos(1, 1, 1), PatternProviderBlockEntity.class);
        SimpleEnergyHandler lowMachine = new SimpleEnergyHandler(1000);
        SimpleEnergyHandler highMachine = new SimpleEnergyHandler(1000);
        EnergySupply.TEST_TARGETS.put(h.absolutePos(new BlockPos(0, 1, 2)), lowMachine);
        EnergySupply.TEST_TARGETS.put(h.absolutePos(new BlockPos(1, 1, 2)), highMachine);
        low.logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
        high.logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
        high.logic().energy().setPriority(5);

        StorageNetwork nw = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(nw.energySuppliers().size(), 2, "two devices with FE Cards");
        nw.supplyEnergy();
        h.assertValueEqual(highMachine.getAmountAsInt(), 1000, "the higher priority is served in full");
        h.assertValueEqual(lowMachine.getAmountAsInt(), 500, "the lower one gets what's left");
        h.assertValueEqual(fe(h, disk), 0L, "the disk is drained");

        // Take the card out of the high one and charge the disk again: only the low one is powered from now on
        high.logic().energy().card().setItem(0, ItemStack.EMPTY);
        SimpleEnergyHandler unpowered = new SimpleEnergyHandler(1000);
        EnergySupply.TEST_TARGETS.put(h.absolutePos(new BlockPos(1, 1, 2)), unpowered);
        EnergyDiskSavedData.get(h.getLevel().getServer()).set(disk, 2000);
        h.succeedWhen(() -> {
            h.assertValueEqual(lowMachine.getAmountAsInt(), 1000, "the low one fills up");
            h.assertValueEqual(unpowered.getAmountAsInt(), 0, "no card, no power");
        });
    }

    /** An Interface with an FE Card powers a machine beside it; the network's own blocks get none. */
    private static void interfaceEnergyCard(GameTestHelper h) {
        UUID disk = energyDisk(h, new BlockPos(0, 1, 0), new ItemStack(ModItems.COPPER_ENERGY_DISK.get()), 50_000);
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(1, 1, 0), PowerCellBlockEntity.CAPACITY / 2);
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.INTERFACE.get());
        InterfaceBlockEntity iface = h.getBlockEntity(new BlockPos(0, 1, 1), InterfaceBlockEntity.class);
        SimpleEnergyHandler machine = new SimpleEnergyHandler(10_000);
        EnergySupply.TEST_TARGETS.put(h.absolutePos(new BlockPos(0, 1, 2)), machine);
        iface.logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
        h.succeedWhen(() -> {
            h.assertValueEqual(machine.getAmountAsInt(), 10_000, "the machine is charged");
            h.assertTrue(fe(h, disk) <= 40_000, "from the disk");
            h.assertTrue(cell.getEnergy() < PowerCellBlockEntity.CAPACITY / 2 + 1, "the Power Cell isn't charged from the disk");
        });
    }
}
