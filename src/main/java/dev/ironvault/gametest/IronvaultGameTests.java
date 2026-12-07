package dev.ironvault.gametest;

import dev.ironvault.Ironvault;
import dev.ironvault.block.FacingNetworkBlock;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.ExporterBlockEntity;
import dev.ironvault.block.entity.ImporterBlockEntity;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.power.CoalGeneratorBlock;
import dev.ironvault.power.CoalGeneratorBlockEntity;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * In-world tests for the storage network. Run with {@code ./gradlew runGameTestServer}
 * or in game with {@code /test runall}.
 */
public final class IronvaultGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, Ironvault.MODID);

    static {
        TEST_FUNCTIONS.register("chest_link_storage", () -> IronvaultGameTests::chestLinkStorage);
        TEST_FUNCTIONS.register("disk_drive_capacity", () -> IronvaultGameTests::diskDriveCapacity);
        TEST_FUNCTIONS.register("disks_fill_before_chests", () -> IronvaultGameTests::disksFillBeforeChests);
        TEST_FUNCTIONS.register("network_split_and_merge", () -> IronvaultGameTests::networkSplitAndMerge);
        TEST_FUNCTIONS.register("import_export", () -> IronvaultGameTests::importExport);
        TEST_FUNCTIONS.register("unpowered_network_is_offline", () -> IronvaultGameTests::unpoweredNetworkIsOffline);
        TEST_FUNCTIONS.register("upkeep_drains_power_cell", () -> IronvaultGameTests::upkeepDrainsPowerCell);
        TEST_FUNCTIONS.register("coal_generator_charges_cell", () -> IronvaultGameTests::coalGeneratorChargesCell);
        TEST_FUNCTIONS.register("stack_upgrades_speed_up_importer", () -> IronvaultGameTests::stackUpgradesSpeedUpImporter);
        TEST_FUNCTIONS.register("copied_disk_counted_once", () -> IronvaultGameTests::copiedDiskCountedOnce);
        TEST_FUNCTIONS.register("restart_needs_buffer", () -> IronvaultGameTests::restartNeedsBuffer);
    }

    private IronvaultGameTests() {
    }

    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(Ironvault.id("default"));
        for (var entry : TEST_FUNCTIONS.getEntries()) {
            Identifier id = entry.getId();
            int maxTicks = switch (id.getPath()) {
                case "import_export", "coal_generator_charges_cell" -> 400;
                case "upkeep_drains_power_cell" -> 100;
                case "stack_upgrades_speed_up_importer" -> 40;
                default -> 20;
            };
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(env, Identifier.withDefaultNamespace("empty"),
                    maxTicks, 0, true, Rotation.NONE, false, 1, 1, false, 6);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }

    private static BlockState facing(net.minecraft.world.level.block.Block block, Direction dir) {
        return block.defaultBlockState().setValue(FacingNetworkBlock.FACING, dir);
    }

    private static int count(Container container, Item item) {
        int n = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Places a fully charged Power Cell so the network can run. */
    private static PowerCellBlockEntity powerCell(GameTestHelper h, BlockPos rel, int energy) {
        h.setBlock(rel, ModBlocks.POWER_CELL.get());
        PowerCellBlockEntity cell = h.getBlockEntity(rel, PowerCellBlockEntity.class);
        cell.setEnergy(energy);
        return cell;
    }

    private static void powered(GameTestHelper h, BlockPos rel) {
        powerCell(h, rel, PowerCellBlockEntity.CAPACITY);
    }

    private static StorageNetwork network(GameTestHelper h, BlockPos rel) {
        StorageNetwork net = NetworkManager.get(h.getLevel(), h.absolutePos(rel));
        h.assertTrue(net != null, "expected a network at " + rel);
        return net;
    }

    /** A Chest Link exposes the chest it faces; insert and extract go straight to the chest. */
    private static void chestLinkStorage(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.CHEST_LINK.get(), Direction.WEST));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.TERMINAL.get());
        powered(h, new BlockPos(3, 1, 1));
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 10));

        StorageNetwork net = network(h, new BlockPos(3, 1, 0));
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        h.assertValueEqual(net.count(iron), 10L, "iron seen by network");
        h.assertValueEqual(net.insert(ItemResource.of(Items.DIAMOND), 5, false), 5L, "diamonds inserted");
        h.assertValueEqual(count(chest, Items.DIAMOND), 5, "diamonds in chest");
        h.assertValueEqual(net.extract(iron, 4, false), 4L, "iron extracted");
        h.assertValueEqual(count(chest, Items.IRON_INGOT), 6, "iron left in chest");
        h.assertValueEqual(net.extract(iron, 100, true), 6L, "simulated extract is capped");
        h.assertValueEqual(count(chest, Items.IRON_INGOT), 6, "simulation changed nothing");
        h.succeed();
    }

    /** Disks respect capacity, and keep their contents when removed and reinserted. */
    private static void diskDriveCapacity(GameTestHelper h) {
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        powered(h, new BlockPos(1, 1, 1));
        DiskDriveBlockEntity drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));

        StorageNetwork net = network(h, new BlockPos(1, 1, 0));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(net.insert(cobble, 5000, false), 4096L, "iron disk capacity");
        h.assertValueEqual(net.extract(cobble, 96, false), 96L, "extracted");
        h.assertValueEqual(net.count(cobble), 4000L, "remaining");

        ItemStack disk = drive.getDisks().removeItemNoUpdate(0);
        h.assertValueEqual(net.count(cobble), 0L, "removed disk is offline");
        drive.getDisks().setItem(3, disk);
        h.assertValueEqual(net.count(cobble), 4000L, "contents survive moving the disk");

        // Type limit: an iron disk holds at most 64 item types.
        drive.getDisks().setItem(4, new ItemStack(ModItems.IRON_DISK.get()));
        int accepted = 0;
        for (Item item : new Item[]{Items.OAK_LOG, Items.BIRCH_LOG}) {
            accepted += (int) net.insert(ItemResource.of(item), 1, false);
        }
        h.assertValueEqual(accepted, 2, "second disk accepts new types");
        h.succeed();
    }

    /** New items go to disks first; items already in a chest keep stacking there. */
    private static void disksFillBeforeChests(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.CHEST_LINK.get(), Direction.WEST));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(2, 1, 1));
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 1));
        h.getBlockEntity(new BlockPos(2, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.GOLD_DISK.get()));

        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        net.insert(ItemResource.of(Items.STONE), 32, false);
        net.insert(ItemResource.of(Items.GOLD_INGOT), 10, false);
        h.assertValueEqual(count(chest, Items.STONE), 0, "stone went to the disk");
        h.assertValueEqual(count(chest, Items.GOLD_INGOT), 11, "gold stacked with existing gold");
        h.assertValueEqual(net.count(ItemResource.of(Items.STONE)), 32L, "stone stored");
        h.succeed();
    }

    /** Breaking a cable splits a network; replacing it joins them again. */
    private static void networkSplitAndMerge(GameTestHelper h) {
        BlockPos a = new BlockPos(0, 1, 0);
        BlockPos mid = new BlockPos(1, 1, 0);
        BlockPos b = new BlockPos(2, 1, 0);
        h.setBlock(a, ModBlocks.CABLE.get());
        h.setBlock(mid, ModBlocks.CABLE.get());
        h.setBlock(b, ModBlocks.CABLE.get());
        StorageNetwork whole = network(h, a);
        h.assertTrue(whole == network(h, b), "connected cables share one network");
        h.assertValueEqual(whole.members().size(), 3, "network size");

        h.setBlock(mid, Blocks.AIR);
        h.assertTrue(!whole.isValid(), "old network invalidated");
        StorageNetwork left = network(h, a);
        StorageNetwork right = network(h, b);
        h.assertTrue(left != right, "split networks are separate");

        h.setBlock(mid, ModBlocks.TERMINAL.get());
        h.assertTrue(network(h, a) == network(h, b), "devices connect without cable");
        h.succeed();
    }

    /** Importer pulls from chest A into a disk; Exporter pushes the filtered item into chest B. */
    private static void importExport(GameTestHelper h) {
        BlockPos chestA = new BlockPos(0, 1, 0);
        BlockPos chestB = new BlockPos(2, 1, 2);
        h.setBlock(chestA, Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.IMPORTER.get(), Direction.WEST));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(2, 1, 1), facing(ModBlocks.EXPORTER.get(), Direction.SOUTH));
        h.setBlock(chestB, Blocks.CHEST);
        powered(h, new BlockPos(3, 1, 1));
        h.getBlockEntity(new BlockPos(3, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        h.getBlockEntity(new BlockPos(2, 1, 1), ExporterBlockEntity.class).setFilter(0, new ItemStack(Items.IRON_INGOT));

        ChestBlockEntity a = h.getBlockEntity(chestA, ChestBlockEntity.class);
        a.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
        a.setItem(1, new ItemStack(Items.COAL, 5));
        ChestBlockEntity b = h.getBlockEntity(chestB, ChestBlockEntity.class);

        h.succeedWhen(() -> {
            h.assertValueEqual(count(a, Items.IRON_INGOT), 0, "iron left in chest A");
            h.assertValueEqual(count(a, Items.COAL), 0, "coal left in chest A");
            h.assertValueEqual(count(b, Items.IRON_INGOT), 20, "iron exported to chest B");
            h.assertValueEqual(count(b, Items.COAL), 0, "coal is not in the exporter filter");
            h.assertValueEqual(network(h, new BlockPos(2, 1, 0)).count(ItemResource.of(Items.COAL)), 5L, "coal stored on disk");
        });
    }

    /** Without a charged Power Cell the network sees no storage; charging it brings everything back. */
    private static void unpoweredNetworkIsOffline(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.CHEST_LINK.get(), Direction.WEST));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.TERMINAL.get());
        h.getBlockEntity(chestPos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);

        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        h.assertTrue(!net.isPowered(), "no Power Cell: offline");
        h.assertValueEqual(net.count(iron), 0L, "offline network shows nothing");
        h.assertValueEqual(net.insert(iron, 5, false), 0L, "offline network accepts nothing");

        PowerCellBlockEntity cell = powerCell(h, new BlockPos(2, 1, 1), 0);
        net = network(h, new BlockPos(2, 1, 0));
        h.assertTrue(!net.isPowered(), "empty Power Cell: still offline");

        cell.setEnergy(1_000);
        h.runAfterDelay(1, () -> {
            StorageNetwork charged = network(h, new BlockPos(2, 1, 0));
            h.assertTrue(charged.isPowered(), "charged Power Cell: online");
            h.assertValueEqual(charged.count(iron), 10L, "items are back");
            h.succeed();
        });
    }

    /** Devices draw their upkeep every tick; when the cell runs dry the network shuts down. */
    private static void upkeepDrainsPowerCell(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.CHEST_LINK.get(), Direction.WEST)); // 1 FE/t
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.TERMINAL.get());                         // 1 FE/t
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(2, 1, 1), 100);
        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        h.assertValueEqual(net.upkeep(), 2, "chest link + terminal upkeep");
        h.runAfterDelay(20, () -> {
            h.assertTrue(cell.getEnergy() < 100 && cell.getEnergy() >= 50,
                    "cell should drain by about 2 FE/t, has " + cell.getEnergy());
            h.succeedWhen(() -> {
                h.assertTrue(cell.getEnergy() < 2, "cell drained, has " + cell.getEnergy());
                h.assertTrue(!network(h, new BlockPos(2, 1, 0)).isPowered(), "network offline when drained");
            });
        });
    }

    /** A Coal Generator burns fuel and pushes FE into an adjacent Power Cell. */
    private static void coalGeneratorChargesCell(GameTestHelper h) {
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(0, 1, 0), 0);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.COAL_GENERATOR.get());
        CoalGeneratorBlockEntity gen = h.getBlockEntity(new BlockPos(1, 1, 0), CoalGeneratorBlockEntity.class);
        gen.getFuel().setItem(0, new ItemStack(Items.COAL, 2));
        h.succeedWhen(() -> {
            h.assertTrue(cell.getEnergy() >= 2_000, "cell charged to at least 2,000 FE, has " + cell.getEnergy());
            h.assertValueEqual(gen.getFuel().getItem(0).getCount(), 1, "one coal burned so far");
            h.assertTrue(h.getBlockState(new BlockPos(1, 1, 0)).getValue(CoalGeneratorBlock.LIT), "generator shows as lit");
        });
    }

    /** Four Stack Upgrades let an Importer move 256 items in a single transfer. */
    private static void stackUpgradesSpeedUpImporter(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.setBlock(new BlockPos(1, 1, 0), facing(ModBlocks.IMPORTER.get(), Direction.WEST));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(2, 1, 1));
        h.getBlockEntity(new BlockPos(2, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        ImporterBlockEntity importer = h.getBlockEntity(new BlockPos(1, 1, 0), ImporterBlockEntity.class);
        for (int i = 0; i < 4; i++) importer.getUpgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(importer.itemsPerTransfer(), 256, "items per transfer with 4 stack upgrades");
        h.assertValueEqual(importer.energyUpkeep(), 6, "upkeep with 4 upgrades");
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < 4; i++) chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        // Without upgrades this would take 16 transfers (160 ticks); with them it is one transfer.
        h.runAfterDelay(12, () -> {
            h.assertValueEqual(count(chest, Items.COBBLESTONE), 0, "cobblestone left in chest");
            h.succeed();
        });
    }

    /** A disk copied in creative shares its contents id; the network must not count it twice. */
    private static void copiedDiskCountedOnce(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemResource dirt = ItemResource.of(Items.DIRT);
        net.insert(dirt, 100, false);
        drive.getDisks().setItem(1, drive.getDisks().getItem(0).copy());
        h.assertValueEqual(net.count(dirt), 100L, "copied disk counted once");
        h.succeed();
    }

    /** An offline network waits for a second's worth of upkeep before restarting (no flicker). */
    private static void restartNeedsBuffer(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.TERMINAL.get());                 // 1 FE/t
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(1, 1, 0), 0);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(!net.isPowered(), "starts offline");
        cell.setEnergy(5); // enough for this tick, but less than 20 ticks of upkeep
        h.runAfterDelay(1, () -> {
            h.assertTrue(!network(h, new BlockPos(0, 1, 0)).isPowered(), "stays offline below the restart buffer");
            cell.setEnergy(100);
            h.runAfterDelay(1, () -> {
                h.assertTrue(network(h, new BlockPos(0, 1, 0)).isPowered(), "restarts once buffered");
                h.succeed();
            });
        });
    }
}
