package dev.ironvault.gametest;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.ChemicalHandler;
import dev.ironvault.storage.ChemicalResource;
import dev.ironvault.storage.Chemicals;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Mekanism chemicals through Iron Vault. Only registered when Mekanism is installed (-PwithMekanism). */
final class MekanismTests {
    private MekanismTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("mekanism_chemical_tank_in_terminal", () -> MekanismTests::tankInTerminal);
        tests.register("mekanism_storage_bus_on_chemical_tank", () -> MekanismTests::storageBus);
        tests.register("mekanism_chemical_import_export", () -> MekanismTests::importExport);
        tests.register("mekanism_interface_chemicals", () -> MekanismTests::interfaceChemicals);
        tests.register("mekanism_chemical_processing", () -> MekanismTests::chemicalProcessing);
    }

    static ChemicalResource chemical(String path) {
        return ChemicalResource.of(Identifier.fromNamespaceAndPath("mekanism", path));
    }

    static ItemStack mekanismItem(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mekanism", path)));
    }

    /** A network with a powered Disk Drive holding a chemical disk at (0, 1, 0). */
    static StorageNetwork chemicalNetwork(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_CHEMICAL_DISK.get()));
        return IronvaultGameTests.network(h, new BlockPos(0, 1, 0));
    }

    static void mekanismBlock(GameTestHelper h, BlockPos pos, String path) {
        h.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mekanism", path)));
    }

    /**
     * A Mekanism chemical tank whose every face both takes and gives chemicals. One placed with setBlock starts with every
     * face off (a placed item brings its defaults), so the test sets them, as a Configurator would.
     */
    static void chemicalTank(GameTestHelper h, BlockPos pos) {
        mekanismBlock(h, pos, "basic_chemical_tank");
        var tank = (mekanism.common.tile.TileEntityChemicalTank) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var config = tank.getConfig();
        var info = config.getConfig(mekanism.common.lib.transmitter.TransmissionType.CHEMICAL);
        var type = info.supports(mekanism.common.tile.component.config.DataType.INPUT_OUTPUT)
                ? mekanism.common.tile.component.config.DataType.INPUT_OUTPUT : mekanism.common.tile.component.config.DataType.INPUT;
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            info.setDataType(type, side);
            config.sideChanged(mekanism.common.lib.transmitter.TransmissionType.CHEMICAL, side);
        }
        h.assertTrue(type == mekanism.common.tile.component.config.DataType.INPUT_OUTPUT, "the tank's faces can take and give: " + info.getSupportedDataTypes());
    }

    static ChemicalHandler tanksAt(GameTestHelper h, BlockPos rel) {
        ChemicalHandler handler = Chemicals.block(h.getLevel(), h.absolutePos(rel), net.minecraft.core.Direction.UP);
        h.assertTrue(handler != null, "expected chemical tanks at " + rel);
        return handler;
    }

    static long amountIn(ChemicalHandler handler, ChemicalResource chemical) {
        long n = 0;
        for (int i = 0; i < handler.tanks(); i++) if (chemical.equals(handler.resource(i))) n += handler.amount(i);
        return n;
    }

    /** A Storage Bus on a Mekanism chemical tank makes the tank network chemical storage: in, counted and out. */
    private static void storageBus(GameTestHelper h) {
        chemicalTank(h, new BlockPos(0, 1, 2));
        IronvaultGameTests.powered(h, new BlockPos(1, 1, 1));
        IronvaultGameTests.part(h, new BlockPos(0, 1, 1), net.minecraft.core.Direction.SOUTH, dev.ironvault.bus.PartType.STORAGE_BUS);
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        StorageNetwork storage = IronvaultGameTests.network(h, new BlockPos(0, 1, 1));
        ChemicalResource oxygen = chemical("oxygen");
        h.assertValueEqual(storage.chemicalStorages().size(), 1, "the tank is chemical storage");
        h.assertValueEqual(storage.insertChemical(oxygen, 8_000, false), 8_000L, "oxygen goes into the tank");
        h.assertValueEqual(amountIn(tanksAt(h, new BlockPos(0, 1, 2)), oxygen), 8_000L, "the tank holds it");
        h.assertValueEqual(storage.countChemical(oxygen), 8_000L, "the network counts it");
        h.assertValueEqual(storage.extractChemical(oxygen, 3_000, false), 3_000L, "and takes it back out");
        h.assertValueEqual(amountIn(tanksAt(h, new BlockPos(0, 1, 2)), oxygen), 5_000L, "from the tank");
        h.succeed();
    }

    /** An Importer drains one Mekanism tank onto a chemical disk; an Exporter listing the chemical fills another. */
    private static void importExport(GameTestHelper h) {
        StorageNetwork storage = chemicalNetwork(h);
        ChemicalResource hydrogen = chemical("hydrogen");
        chemicalTank(h, new BlockPos(0, 1, 3));
        chemicalTank(h, new BlockPos(2, 1, 3));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.CABLE.get());
        IronvaultGameTests.part(h, new BlockPos(0, 1, 2), net.minecraft.core.Direction.SOUTH, dev.ironvault.bus.PartType.IMPORTER);
        h.setBlock(new BlockPos(1, 1, 2), ModBlocks.CABLE.get());
        var exporter = (dev.ironvault.bus.TransferPart) IronvaultGameTests.part(h, new BlockPos(2, 1, 2), net.minecraft.core.Direction.SOUTH,
                dev.ironvault.bus.PartType.EXPORTER);
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.CABLE.get());
        exporter.getFilter().setItem(0, dev.ironvault.crafting.GhostChemical.stack(hydrogen, 1000));
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        h.assertValueEqual(tanksAt(h, new BlockPos(0, 1, 3)).insert(hydrogen, 2_000, false), 2_000L, "the first tank starts with hydrogen");
        h.succeedWhen(() -> {
            h.assertValueEqual(amountIn(tanksAt(h, new BlockPos(0, 1, 3)), hydrogen), 0L, "the Importer drained the first tank");
            h.assertValueEqual(amountIn(tanksAt(h, new BlockPos(2, 1, 3)), hydrogen), 2_000L, "the Exporter filled the second");
            h.assertValueEqual(IronvaultGameTests.network(h, new BlockPos(0, 1, 0)).countChemical(hydrogen), 0L, "passing through the network");
        });
    }

    /**
     * An Interface: Mekanism pipes see its chemical tanks; what they put in goes to the network, and an entry set to a
     * chemical keeps it ready for them to take.
     */
    private static void interfaceChemicals(GameTestHelper h) {
        StorageNetwork storage = chemicalNetwork(h);
        ChemicalResource hydrogen = chemical("hydrogen");
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.INTERFACE.get());
        dev.ironvault.network.NetworkManager.invalidate(h.getLevel());
        var pipes = h.getLevel().getCapability(dev.ironvault.compat.mekanism.MekanismChemicals.BLOCK, h.absolutePos(new BlockPos(0, 1, 1)),
                net.minecraft.core.Direction.SOUTH);
        h.assertTrue(pipes != null, "Mekanism sees the Interface's chemical tanks");
        var offer = dev.ironvault.compat.mekanism.MekanismChemicals.stack(hydrogen, 5_000);
        h.assertTrue(pipes.insertChemical(offer, mekanism.api.Action.EXECUTE).isEmpty(), "pipes put 5 buckets in");
        h.assertValueEqual(IronvaultGameTests.network(h, new BlockPos(0, 1, 0)).countChemical(hydrogen), 5_000L, "straight into the network");
        var iface = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.iface.InterfaceBlockEntity.class);
        iface.logic().setTarget(0, dev.ironvault.crafting.GhostChemical.stack(hydrogen, 1000));
        h.succeedWhen(() -> {
            h.assertValueEqual(iface.logic().held(0), 5_000, "the entry keeps the hydrogen ready (up to 16 buckets)");
            var taken = pipes.extractChemical(1_000, mekanism.api.Action.SIMULATE);
            h.assertValueEqual(taken.getAmount(), 1_000L, "pipes can take it");
        });
    }

    /**
     * A processing pattern with chemicals: 2 B of hydrogen in, 1 B of oxygen out. The job puts the hydrogen into the
     * "machine" (a tank standing in for one), the machine's oxygen is pulled back out by the provider, and the job ends
     * with the oxygen in storage.
     */
    private static void chemicalProcessing(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        IronvaultGameTests.powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        BlockPos machine = new BlockPos(0, 1, 2);
        chemicalTank(h, machine);
        var disks = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks();
        disks.setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        disks.setItem(1, new ItemStack(ModItems.IRON_CHEMICAL_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var provider = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ChemicalResource hydrogen = chemical("hydrogen");
        ChemicalResource oxygen = chemical("oxygen");
        var pattern = dev.ironvault.crafting.PatternData.processing(java.util.List.of(dev.ironvault.crafting.GhostChemical.stack(hydrogen, 2000)),
                java.util.List.of(dev.ironvault.crafting.GhostChemical.stack(oxygen, 1000)));
        h.assertValueEqual(pattern.mainOutput(), (net.neoforged.neoforge.transfer.resource.Resource) oxygen, "the pattern makes oxygen");
        h.assertValueEqual(pattern.ingredients().get(hydrogen), 2000L, "from 2 B of hydrogen");
        provider.logic().patterns().setItem(0, IronvaultGameTests.encoded(pattern));
        StorageNetwork storage = IronvaultGameTests.network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(storage.insertChemical(hydrogen, 4000, false), 4000L, "4 B of hydrogen stored");
        h.assertTrue(storage.patterns().containsKey(oxygen), "oxygen is craftable");
        var plan = dev.ironvault.crafting.CraftingPlan.plan(oxygen, 1000, storage.resourceSnapshot(), storage.patterns());
        h.assertTrue(plan.isPossible(), "plan: hydrogen -> oxygen");
        h.assertValueEqual(plan.reserve.get(hydrogen), 2000L, "2 B of hydrogen reserved");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, storage, null));
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(amountIn(tanksAt(h, machine), hydrogen), 2000L, "the hydrogen went into the machine"))
                .thenExecute(() -> {
                    h.assertValueEqual(IronvaultGameTests.network(h, new BlockPos(0, 1, 0)).countChemical(hydrogen), 2000L, "2 B left in storage");
                    // The "machine" works: hydrogen in, oxygen out
                    ChemicalHandler tank = tanksAt(h, machine);
                    tank.extract(hydrogen, 2000, false);
                    h.assertValueEqual(tank.insert(oxygen, 1000, false), 1000L, "the machine made oxygen");
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(IronvaultGameTests.network(h, new BlockPos(0, 1, 0)).countChemical(oxygen), 1000L, "the oxygen reached storage");
                    h.assertTrue(crafter.jobs().isEmpty(), "and the job is done");
                })
                .thenExecute(() -> h.assertValueEqual(amountIn(tanksAt(h, machine), oxygen), 0L, "pulled out of the machine"))
                .thenSucceed();
    }

    /** The terminal's fill and empty with a Mekanism Basic Chemical Tank: hydrogen out of the network and back. */
    private static void tankInTerminal(GameTestHelper h) {
        StorageNetwork storage = chemicalNetwork(h);
        ChemicalResource hydrogen = chemical("hydrogen");
        h.assertValueEqual(storage.insertChemical(hydrogen, 10_000, false), 10_000L, "hydrogen stored");
        h.assertValueEqual(hydrogen.name().getString(), "Hydrogen", "Mekanism names it");
        ItemStack tank = mekanismItem("basic_chemical_tank");
        ChemicalHandler handler = Chemicals.item(tank);
        h.assertTrue(handler != null, "the tank item has chemical tanks");
        h.assertValueEqual(dev.ironvault.menu.GridMenu.fillChemical(storage, handler, hydrogen), 10_000L, "filled from the network");
        h.assertValueEqual(storage.countChemical(hydrogen), 0L, "the network gave it all");
        h.assertValueEqual(Chemicals.contained(tank), hydrogen, "the tank holds hydrogen");
        h.assertValueEqual(dev.ironvault.menu.GridMenu.emptyChemical(storage, Chemicals.item(tank)), 10_000L, "emptied back");
        h.assertValueEqual(storage.countChemical(hydrogen), 10_000L, "the network has it again");
        h.assertTrue(Chemicals.contained(tank).isEmpty(), "the tank is empty");
        h.succeed();
    }
}
