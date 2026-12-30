package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.network;

import com.mojang.logging.LogUtils;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.VaultChestBlockEntity;
import dev.ironvault.bus.PartType;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.iface.InterfaceBlockEntity;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.InventoryStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.slf4j.Logger;

/**
 * The network keeps its lists of storages between operations and gathers them again only when something changes them;
 * these check that every such change is seen at once, and that a big network under Interface load gathers at most once
 * per kind a tick (timings logged with "[perf]").
 */
final class CacheTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private CacheTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("network_keeps_storage_lists", () -> CacheTests::keepsStorageLists);
        tests.register("stress_big_network", () -> CacheTests::bigNetwork);
        tests.register("network_index_matches_storage", () -> CacheTests::indexMatchesStorage);
        tests.register("terminal_syncs_only_changes", () -> CacheTests::terminalSyncsChanges);
        tests.register("plain_cables_stop_ticking", () -> CacheTests::plainCablesStopTicking);
    }

    /** What the storages really hold, counted the slow way: every storage, every kind. */
    private static Map<ItemResource, Long> bruteForce(StorageNetwork net) {
        Map<ItemResource, Long> out = new java.util.HashMap<>();
        for (ItemStorage s : net.storages()) s.collect(out);
        out.values().removeIf(v -> v <= 0);
        return out;
    }

    /**
     * The network's index agrees with its storages after a long run of random inserts and extracts across disks, named
     * variants, a void and a chest behind a Storage Bus; sees a chest filled by hand within its poll; sees a disk emptied;
     * and finds an item's variants.
     */
    private static void indexMatchesStorage(GameTestHelper h) {
        IronvaultGameTests.powered(h, new BlockPos(0, 1, 0));
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.ADVANCED_DISK_DRIVE.get());
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.part(h, new BlockPos(3, 1, 0), Direction.EAST, PartType.STORAGE_BUS);
        h.setBlock(new BlockPos(4, 1, 0), Blocks.CHEST);
        DiskDriveBlockEntity voiding = h.getBlockEntity(new BlockPos(1, 1, 0), DiskDriveBlockEntity.class);
        DiskDriveBlockEntity plain = h.getBlockEntity(new BlockPos(2, 1, 0), DiskDriveBlockEntity.class);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(4, 1, 0), ChestBlockEntity.class);
        voiding.getDisks().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));
        voiding.filter().setItem(0, new ItemStack(Items.COBBLESTONE));
        voiding.filter().toggleVoid();
        voiding.setPriority(30);
        for (int i = 0; i < 3; i++) plain.getDisks().setItem(i, new ItemStack(ModItems.COPPER_DISK.get()));
        StorageNetwork net = network(h, new BlockPos(1, 1, 0));

        List<ItemResource> kinds = new ArrayList<>();
        for (Item item : List.of(Items.COBBLESTONE, Items.DIRT, Items.IRON_INGOT, Items.DIAMOND, Items.STICK, Items.APPLE)) kinds.add(ItemResource.of(item));
        for (int i = 0; i < 6; i++) {
            ItemStack named = new ItemStack(Items.PAPER);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Note " + i));
            kinds.add(ItemResource.of(named));
        }
        java.util.Random random = new java.util.Random(42);
        for (int step = 0; step < 2_000; step++) {
            ItemResource r = kinds.get(random.nextInt(kinds.size()));
            long n = 1 + random.nextInt(300);
            if (random.nextInt(3) > 0) net.insert(r, n, false);
            else net.extract(r, n, false);
            if (step % 97 == 0) {
                Map<ItemResource, Long> real = bruteForce(net);
                for (ItemResource k : kinds) {
                    h.assertValueEqual(net.count(k), real.getOrDefault(k, 0L), "step " + step + ": the index counts " + k + " as the storages hold it");
                }
                h.assertTrue(net.snapshot().equals(real), "step " + step + ": the index's totals are what the storages hold");
            }
        }
        h.assertTrue(net.itemVariants(Items.PAPER).size() >= 1 && net.itemVariants(Items.PAPER).stream().allMatch(r -> r.is(Items.PAPER)),
                "an item's variants are found in the index");
        h.assertTrue(net.itemVariants(Items.PAPER).equals(new java.util.HashSet<>(bruteForce(net).keySet().stream().filter(r -> r.is(Items.PAPER)).toList())),
                "all of them");

        // A disk emptied without the network (its inventory cleared)
        java.util.UUID id = plain.getDisks().getItem(0).get(dev.ironvault.setup.ModComponents.DISK_ID.get());
        h.assertTrue(id != null, "the disk has its id");
        dev.ironvault.storage.DiskSavedData.get(h.getLevel().getServer()).getOrCreate(id).clear();
        h.assertTrue(net.snapshot().equals(bruteForce(net)), "a disk emptied is seen at once");

        // A chest behind the Storage Bus filled by hand, read after quiet ticks (nothing else uses the network): whatever
        // tick the read falls on, it's seen
        chest.setItem(0, new ItemStack(Items.EMERALD, 7));
        h.startSequence()
                .thenIdle(6)
                .thenExecute(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.EMERALD)), 7L, "a chest filled by hand is counted after 6 quiet ticks");
                    chest.setItem(1, new ItemStack(Items.REDSTONE, 4));
                })
                .thenIdle(7)
                .thenExecute(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.REDSTONE)), 4L, "and again after 7");
                    chest.setItem(2, new ItemStack(Items.LAPIS_LAZULI, 3));
                })
                .thenIdle(8)
                .thenExecute(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.LAPIS_LAZULI)), 3L, "and after 8");
                    chest.setItem(1, ItemStack.EMPTY);
                    chest.setItem(2, ItemStack.EMPTY);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    h.assertValueEqual(net.count(ItemResource.of(Items.EMERALD)), 7L, "a chest filled by hand is counted within a few ticks");
                    h.assertValueEqual(net.extract(ItemResource.of(Items.EMERALD), 3, false), 3L, "and taken from");
                    h.assertValueEqual(chest.countItem(Items.EMERALD), 4, "out of the chest");
                    h.assertValueEqual(net.count(ItemResource.of(Items.EMERALD)), 4L, "and counted down at once");
                    h.assertTrue(net.snapshot().equals(bruteForce(net)), "the index still agrees with the storages");
                })
                .thenSucceed();
    }

    /**
     * A terminal told only what changed since its last update ends up showing exactly what the network holds, through
     * inserts, extracts, a kind running out and a new one arriving; and one that fell too far behind compares everything.
     */
    private static void terminalSyncsChanges(GameTestHelper h) {
        StorageNetwork net = IronvaultGameTests.diskNetwork(h);
        var registries = h.getLevel().registryAccess();
        for (Item item : List.of(Items.COBBLESTONE, Items.DIRT, Items.IRON_INGOT)) net.insert(ItemResource.of(item), 100, false);
        dev.ironvault.menu.GridSync sync = new dev.ironvault.menu.GridSync();
        dev.ironvault.menu.GridSync.Contents client = new dev.ironvault.menu.GridSync.Contents();
        StorageNetwork.ItemSync synced = StorageNetwork.ItemSync.NONE;
        for (int round = 0; round < 4; round++) {
            StorageNetwork.ItemSync point = net.itemSyncPoint();
            java.util.Set<ItemResource> changed = net.itemChangesSince(synced);
            if (round > 0) h.assertTrue(changed != null, "round " + round + ": the changes since the last update are known");
            var update = sync.next(0, true, true, true, net.itemTotals(), changed, Map.of(), Map.of(), java.util.Set.of(), registries);
            if (update != null) client.apply(update);
            h.assertTrue(!sync.hasMore(), "one update is enough");
            synced = point;
            h.assertTrue(client.items().equals(net.snapshot()), "round " + round + ": the terminal shows what the network holds");
            switch (round) {
                case 0 -> {
                    net.insert(ItemResource.of(Items.DIRT), 5, false);
                    net.extract(ItemResource.of(Items.COBBLESTONE), 100, false);
                }
                case 1 -> net.insert(ItemResource.of(Items.DIAMOND), 2, false);
                case 2 -> {
                    net.insert(ItemResource.of(Items.IRON_INGOT), 1, false);
                    net.extract(ItemResource.of(Items.IRON_INGOT), 1, false);
                }
                default -> {
                }
            }
        }
        h.assertTrue(net.itemChangesSince(new StorageNetwork.ItemSync(new Object(), 0)) == null, "another index's point: compare everything");
        h.succeed();
    }

    /** A plain cable stops being ticked after its first tick; one given a part is ticked again, and the part works. */
    private static void plainCablesStopTicking(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 0);
        h.setBlock(at, ModBlocks.CABLE.get());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!h.getBlockState(at).getValue(dev.ironvault.bus.CableBusBlock.TICKING), "a cable with no parts isn't ticked");
                    IronvaultGameTests.part(h, at, Direction.WEST, PartType.LEVEL_EMITTER);
                    h.assertTrue(h.getBlockState(at).getValue(dev.ironvault.bus.CableBusBlock.TICKING), "given a part, it's ticked again");
                })
                .thenIdle(2)
                .thenExecute(() -> h.assertTrue(h.getBlockState(at).getValue(dev.ironvault.bus.CableBusBlock.TICKING), "and stays so"))
                .thenSucceed();
    }

    /**
     * A disk in or out of a drive, a block placed or broken in front of a Storage Bus, a drive's filter, void excess and
     * priority, a Vault Chest's disk swapped, and power off and back on: each shows in the storage lists at once. Asking
     * again with nothing changed gathers nothing, and {@code insertExcept} leaves the kept list as it was.
     */
    private static void keepsStorageLists(GameTestHelper h) {
        final ItemResource DIRT = ItemResource.of(Items.DIRT);
        final ItemResource COBBLESTONE = ItemResource.of(Items.COBBLESTONE);
        final ItemResource GRAVEL = ItemResource.of(Items.GRAVEL);
        PowerCellBlockEntity cell = IronvaultGameTests.powerCell(h, new BlockPos(0, 1, 0), PowerCellBlockEntity.CAPACITY);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.ADVANCED_DISK_DRIVE.get());
        IronvaultGameTests.part(h, new BlockPos(2, 1, 0), Direction.EAST, PartType.STORAGE_BUS);
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.VAULT_CHEST.get());
        DiskDriveBlockEntity drive = h.getBlockEntity(new BlockPos(1, 1, 0), DiskDriveBlockEntity.class);
        VaultChestBlockEntity vault = h.getBlockEntity(new BlockPos(1, 1, 1), VaultChestBlockEntity.class);
        StorageNetwork net = network(h, new BlockPos(1, 1, 0));

        h.assertTrue(net.storages().isEmpty(), "no disks and nothing in front of the bus: no storages");
        long gathered = net.gatherCount();
        for (int i = 0; i < 50; i++) {
            net.storages();
            net.count(DIRT);
            net.insert(DIRT, 1, true);
            net.extract(DIRT, 1, true);
        }
        h.assertValueEqual(net.gatherCount(), gathered, "asking again with nothing changed gathers nothing");

        // Disks in and out of a drive
        drive.getDisks().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));
        h.assertValueEqual(net.storages().size(), 1, "a disk put in a drive is a storage at once");
        h.assertTrue(net.storages() == net.storages(), "and the list is kept");
        drive.getDisks().removeItem(0, 1);
        h.assertTrue(net.storages().isEmpty(), "a disk taken out is gone at once");
        drive.getDisks().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));
        h.assertValueEqual(net.storages().size(), 1, "put back");
        drive.getDisks().removeItemNoUpdate(0);
        h.assertTrue(net.storages().isEmpty(), "taken out without an update, still gone at once");
        drive.getDisks().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));

        // A Storage Bus facing air, then a chest, then air again
        h.setBlock(new BlockPos(3, 1, 0), Blocks.CHEST);
        h.assertValueEqual(net.storages().size(), 2, "a chest placed in front of the Storage Bus is a storage at once");
        h.setBlock(new BlockPos(3, 1, 0), Blocks.AIR);
        h.assertValueEqual(net.storages().size(), 1, "and gone at once when broken");
        h.setBlock(new BlockPos(3, 1, 0), Blocks.CHEST);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(3, 1, 0), ChestBlockEntity.class);
        h.assertValueEqual(net.storages().size(), 2, "placed again");
        h.assertTrue(net.storages().get(0) instanceof InventoryStorage<?>, "the drive (priority 10) fills before the bus (0)");

        // The drive's filter: an allow list of cobblestone keeps dirt out of its disk, a block list lets it in
        drive.filter().setItem(0, new ItemStack(Items.COBBLESTONE));
        h.assertValueEqual(net.insert(DIRT, 5, false), 5L, "dirt goes in");
        h.assertValueEqual(net.storages().get(0).amount(DIRT), 0L, "past the drive that lists only cobblestone");
        h.assertValueEqual(chest.countItem(Items.DIRT), 5, "into the chest behind the bus");
        drive.filter().toggleWhitelist();
        h.assertValueEqual(net.insert(GRAVEL, 3, false), 3L, "gravel goes in");
        h.assertValueEqual(net.storages().get(0).amount(GRAVEL), 3L, "into the drive first, now that the list blocks only cobblestone");
        drive.filter().toggleWhitelist();

        // Void excess adds a sink after the drive's disks; a lower priority puts the drive after the bus
        drive.filter().toggleVoid();
        h.assertValueEqual(net.storages().size(), 3, "void excess on: a sink for listed overflow at once");
        drive.filter().toggleVoid();
        h.assertValueEqual(net.storages().size(), 2, "and gone when turned off");
        drive.setPriority(-5);
        h.assertTrue(!(net.storages().get(0) instanceof InventoryStorage<?>), "priority -5: the bus fills first, at once");
        drive.setPriority(10);
        h.assertTrue(net.storages().get(0) instanceof InventoryStorage<?>, "priority 10: the drive first again");

        // A Vault Chest's disk swapped from items to fluids
        vault.getDisk().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));
        h.assertValueEqual(net.storages().size(), 3, "a disk in the Vault Chest is a storage at once");
        vault.getDisk().setItem(0, new ItemStack(ModItems.COPPER_FLUID_DISK.get()));
        h.assertValueEqual(net.storages().size(), 2, "swapped for a fluid disk: no longer an item storage");
        h.assertValueEqual(net.fluidStorages().size(), 1, "but a fluid storage, at once");

        // insertExcept takes a copy, never the kept list
        List<ItemStorage> kept = net.storages();
        h.assertValueEqual(net.insertExcept(COBBLESTONE, 4, Set.of(kept.get(0))), 4L, "cobblestone goes in past the first storage");
        h.assertTrue(net.storages() == kept && kept.size() == 2, "the kept list is as it was");

        // Power off and back on
        int storages = net.storages().size();
        h.startSequence()
                .thenExecute(() -> cell.setEnergy(0))
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!net.isPowered(), "the network is off with an empty cell");
                    h.assertTrue(net.storages().isEmpty() && net.fluidStorages().isEmpty(), "no storages while off");
                    cell.setEnergy(PowerCellBlockEntity.CAPACITY);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(net.isPowered(), "back on with a full cell");
                    h.assertValueEqual(net.storages().size(), storages, "every storage back");
                    h.assertValueEqual(net.count(DIRT), 5L, "with what they hold");
                    h.assertValueEqual(net.count(GRAVEL), 3L, "all of it");
                })
                .thenSucceed();
    }

    /**
     * About the size of a big late-game base: 200 Advanced Disk Drives of 20 Cosmic disks each around a cable column,
     * 80 idle Autocrafters, and an Advanced Interface with 30 Push entries feeding a chest and 15 Keep entries short of
     * their item. Over 40 ticks the network gathers each kind of storage list at most once a tick (in fact once in all),
     * and the Interface still pushes. Logs how long one Interface tick, a count, the storage list and a round of idle
     * Autocrafters take.
     */
    private static void bigNetwork(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.CREATIVE_POWER_CELL.get());
        List<DiskDriveBlockEntity> drives = new ArrayList<>();
        List<AutocrafterBlockEntity> crafters = new ArrayList<>();
        BlockPos[] sides = {new BlockPos(0, 0, 1), new BlockPos(2, 0, 1), new BlockPos(1, 0, 0), new BlockPos(1, 0, 2)};
        BlockPos[] corners = {new BlockPos(0, 0, 0), new BlockPos(2, 0, 0), new BlockPos(0, 0, 2), new BlockPos(2, 0, 2)};
        for (int y = 2; y < 52; y++) {
            h.setBlock(new BlockPos(1, y, 1), ModBlocks.CABLE.get());
            for (BlockPos side : sides) {
                BlockPos at = side.above(y);
                h.setBlock(at, ModBlocks.ADVANCED_DISK_DRIVE.get());
                DiskDriveBlockEntity drive = h.getBlockEntity(at, DiskDriveBlockEntity.class);
                for (int i = 0; i < drive.slots(); i++) drive.getDisks().setItem(i, new ItemStack(ModItems.COSMIC_DISK.get()));
                drives.add(drive);
            }
            if (y < 22) {
                for (BlockPos corner : corners) {
                    BlockPos at = corner.above(y);
                    h.setBlock(at, ModBlocks.AUTOCRAFTER.get());
                    crafters.add(h.getBlockEntity(at, AutocrafterBlockEntity.class));
                }
            }
        }
        BlockPos face = new BlockPos(0, 1, 1);
        h.setBlock(face, ModBlocks.ADVANCED_INTERFACE.get());
        h.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        ChestBlockEntity machine = h.getBlockEntity(new BlockPos(0, 1, 0), ChestBlockEntity.class);
        InterfaceBlockEntity iface = h.getBlockEntity(face, InterfaceBlockEntity.class);
        InterfaceLogic logic = iface.logic();
        for (int i = 0; i < InterfaceLogic.MAX_UPGRADES; i++) logic.upgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));

        StorageNetwork net = network(h, new BlockPos(1, 1, 1));
        h.assertValueEqual(net.size(), 50 + 200 + 80 + 2, "every drive, Autocrafter and cable is on the network");
        List<Item> stocked = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL, Items.REDSTONE,
                Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD, Items.QUARTZ, Items.AMETHYST_SHARD);
        for (Item item : stocked) h.assertValueEqual(net.insert(ItemResource.of(item), 10_000, false), 10_000L, "stocked");
        List<Item> missing = BuiltInRegistries.ITEM.stream()
                .filter(i -> i != Items.AIR && !stocked.contains(i) && i.getDefaultMaxStackSize() == 64).limit(15).toList();
        // 30 Push entries keeping 2 of each stocked item in the chest (3 entries per item), then 15 Keep entries short
        for (int i = 0; i < 30; i++) {
            logic.setTarget(i, new ItemStack(stocked.get(i % stocked.size())));
            logic.cycleMode(i);
            logic.edit(i, 2, 0, 0);
            h.assertTrue(logic.mode(i) == InterfaceLogic.Mode.PUSH, "entry " + i + " pushes");
        }
        for (int i = 0; i < missing.size(); i++) {
            logic.setTarget(30 + i, new ItemStack(missing.get(i)));
            logic.edit(30 + i, 1, 0, 0);
        }

        int[] ticks = {0};
        long[] last = {net.gatherCount()};
        long first = last[0];
        h.onEachTick(() -> {
            long now = net.gatherCount();
            h.assertTrue(now - last[0] <= 3, "at most one gathering per kind in a tick, not " + (now - last[0]));
            last[0] = now;
            ticks[0]++;
        });
        h.startSequence()
                .thenIdle(40)
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getGameTime() % 4 == 0, "an Autocrafter tick"))
                .thenExecute(() -> {
                    for (Item item : stocked) h.assertValueEqual(machine.countItem(item), 2, "the chest holds 2 " + item);
                    long gatherings = net.gatherCount() - first;
                    h.assertTrue(gatherings <= 3, "nothing changed the storages: gathered once at most, not " + gatherings + " times");

                    final int calls = 200;
                    long t0 = System.nanoTime();
                    int size = 0;
                    for (int i = 0; i < calls; i++) size = net.storages().size();
                    long list = System.nanoTime() - t0;
                    h.assertValueEqual(size, 200 * 20, "every disk is a storage");
                    t0 = System.nanoTime();
                    long counted = 0;
                    for (int i = 0; i < calls; i++) counted += net.countAny(ItemResource.of(Items.IRON_INGOT));
                    long count = System.nanoTime() - t0;
                    h.assertTrue(counted > 0, "iron is counted");
                    t0 = System.nanoTime();
                    for (int i = 0; i < calls; i++) iface.serverTick();
                    long tick = System.nanoTime() - t0;
                    t0 = System.nanoTime();
                    for (AutocrafterBlockEntity crafter : crafters) crafter.serverTick();
                    long idle = System.nanoTime() - t0;
                    LOGGER.info("[perf] big network of {} blocks, {} storages: the storage list {} us, a count {} us, one Advanced Interface tick (30 push, 15 keep) {} us, one round of {} idle Autocrafters {} us; {} gatherings in {} ticks",
                            net.size(), size, list / 1000.0 / calls, count / 1000.0 / calls, tick / 1000.0 / calls, crafters.size(),
                            idle / 1000.0, gatherings, ticks[0]);
                })
                .thenSucceed();
    }
}
