package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.network;

import com.mojang.logging.LogUtils;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.PartType;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.GridContentsPayload;
import dev.ironvault.packet.GridUpdate;
import dev.ironvault.storage.DiskFile;
import dev.ironvault.menu.GridSync;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.DiskSavedData;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.slf4j.Logger;

/**
 * Large disks under load: thousands of different items, each carrying a lot of data, put in fast, saved, synced to a
 * terminal, and moved to another network. Correctness is asserted; timings and sizes are logged with "[stress]".
 */
final class StressTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** A Cosmic disk's type limit. */
    static final int TYPES = 2_048;
    /** Pieces of paper in each shulker box: about 800 bytes of data each. */
    static final int PAPERS = 8;

    private StressTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("stress_heavy_items", () -> StressTests::heavyItems);
        tests.register("stress_heavy_transfer", () -> StressTests::heavyTransfer);
        tests.register("old_disk_file_moves_to_disk_files", () -> StressTests::oldDiskFileMoves);
        tests.register("stress_interface_ticks", () -> StressTests::interfaceTicks);
    }

    /**
     * A big network under Interface load: 360 cables, four full Disk Drives, four Storage Buses on chests and four Advanced
     * Interfaces with 45 entries each, half of them short of their item. Checks the Interfaces still fill up and hand back
     * what they hold, and logs with "[perf]" how long gathering the storages, one Interface tick and a count take.
     */
    static void interfaceTicks(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.CREATIVE_POWER_CELL.get());
        for (int y = 2; y <= 41; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) h.setBlock(new BlockPos(x, y, z), ModBlocks.CABLE.get());
            }
        }
        BlockPos[] drives = {new BlockPos(0, 1, 0), new BlockPos(1, 1, 0), new BlockPos(2, 1, 0), new BlockPos(0, 1, 1)};
        for (BlockPos d : drives) {
            h.setBlock(d, ModBlocks.DISK_DRIVE.get());
            DiskDriveBlockEntity be = h.getBlockEntity(d, DiskDriveBlockEntity.class);
            for (int i = 0; i < be.slots(); i++) be.getDisks().setItem(i, new ItemStack(ModItems.COPPER_DISK.get()));
        }
        for (int x = 0; x < 3; x += 2) {
            for (int z = 0; z < 3; z += 2) {
                IronvaultGameTests.part(h, new BlockPos(x, 41, z), Direction.UP, PartType.STORAGE_BUS);
                h.setBlock(new BlockPos(x, 42, z), Blocks.CHEST);
            }
        }
        BlockPos[] faces = {new BlockPos(2, 1, 1), new BlockPos(0, 1, 2), new BlockPos(1, 1, 2), new BlockPos(2, 1, 2)};
        List<dev.ironvault.iface.InterfaceBlockEntity> interfaces = new ArrayList<>();
        List<net.minecraft.world.item.Item> stocked = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL,
                Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD, Items.QUARTZ);
        List<net.minecraft.world.item.Item> missing = new ArrayList<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.stream()
                .filter(i -> i != Items.AIR && !stocked.contains(i) && i.getDefaultMaxStackSize() == 64).limit(40).forEach(missing::add);
        for (BlockPos f : faces) {
            h.setBlock(f, ModBlocks.ADVANCED_INTERFACE.get());
            var be = h.getBlockEntity(f, dev.ironvault.iface.InterfaceBlockEntity.class);
            for (int i = 0; i < dev.ironvault.iface.InterfaceLogic.MAX_UPGRADES; i++) be.logic().upgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));
            interfaces.add(be);
        }
        StorageNetwork net = network(h, new BlockPos(1, 1, 1));
        for (var item : stocked) h.assertValueEqual(net.insert(ItemResource.of(item), 1_000, false), 1_000L, "stocked");
        for (int n = 0; n < interfaces.size(); n++) {
            var logic = interfaces.get(n).logic();
            h.assertValueEqual(logic.entries(), dev.ironvault.iface.InterfaceLogic.MAX_ENTRIES, "four Stack Upgrades open every row");
            for (int i = 0; i < logic.entries(); i++) {
                // Odd entries want what the network has; even ones, something it has none of
                var item = i % 2 == 1 ? stocked.get((i / 2 + n) % stocked.size()) : missing.get((i / 2 + n * 5) % missing.size());
                logic.setTarget(i, new ItemStack(item));
                logic.edit(i, 1, 0, 0);
            }
        }
        h.assertValueEqual(net.size(), 360 + 1 + 4 + 4, "every cable and device is on the network");

        final int calls = 2_000;
        final int ticks = 1_000;
        long t0 = System.nanoTime();
        int storages = 0;
        for (int i = 0; i < calls; i++) storages = net.storages().size();
        long gather = System.nanoTime() - t0;
        h.assertValueEqual(storages, 4 * 10 + 4, "every disk and every Storage Bus is a storage");
        t0 = System.nanoTime();
        long counted = 0;
        for (int i = 0; i < calls; i++) counted += net.count(ItemResource.of(Items.IRON_INGOT));
        long count = System.nanoTime() - t0;
        h.assertTrue(counted > 0, "iron is counted");
        t0 = System.nanoTime();
        for (int t = 0; t < ticks; t++) {
            for (var be : interfaces) be.serverTick();
        }
        long tick = System.nanoTime() - t0;
        for (var be : interfaces) {
            for (int i = 1; i < be.logic().entries(); i += 2) h.assertValueEqual(be.logic().held(i), 1, "a stocked entry holds its one item");
        }
        int held = 0;
        for (var be : interfaces) held += be.logic().entries() / 2;
        long ironHeld = 0;
        for (var item : stocked) ironHeld += 1_000 - net.count(ItemResource.of(item));
        h.assertValueEqual(ironHeld, (long) held, "what the Interfaces hold came out of storage");
        LOGGER.info("[perf] network of {} blocks, {} storages: gathering the storages {} us, a count {} us, one tick of one Advanced Interface (45 entries) {} us",
                net.size(), storages, gather / 1000.0 / calls, count / 1000.0 / calls, tick / 1000.0 / ticks / interfaces.size());
        h.succeed();
    }

    /** A shulker box full of named, described paper with custom data: a few kilobytes of components, unique per {@code i}. */
    static ItemStack heavy(int i) {
        List<ItemStack> inside = new ArrayList<>(PAPERS);
        for (int j = 0; j < PAPERS; j++) {
            ItemStack paper = new ItemStack(Items.PAPER);
            paper.set(DataComponents.CUSTOM_NAME, Component.literal("Ledger " + i + ", page " + j));
            paper.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal("Entry " + i + "/" + j + ": " + "x".repeat(60)),
                    Component.literal("Checked by the night clerk, filed under " + (i * 31 + j)))));
            CompoundTag tag = new CompoundTag();
            tag.putString("notes", "lorem ipsum dolor sit amet ".repeat(18) + i + ":" + j);
            tag.putIntArray("data", new int[32]);
            paper.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            inside.add(paper);
        }
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
        box.set(DataComponents.CUSTOM_NAME, Component.literal("Archive #" + i));
        return box;
    }

    private static DiskDriveBlockEntity cosmicDrive(GameTestHelper h, BlockPos drive, BlockPos power) {
        h.setBlock(drive, ModBlocks.DISK_DRIVE.get());
        IronvaultGameTests.powered(h, power);
        DiskDriveBlockEntity be = h.getBlockEntity(drive, DiskDriveBlockEntity.class);
        be.getDisks().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
        return be;
    }

    /** How many bytes an update takes on the wire. */
    private static int encoded(GameTestHelper h, GridContentsPayload update) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        GridContentsPayload.STREAM_CODEC.encode(buf, update);
        int bytes = buf.readableBytes();
        GridContentsPayload decoded = GridContentsPayload.STREAM_CODEC.decode(buf);
        h.assertValueEqual(decoded.entries().size(), update.entries().size(), "an update decodes");
        return bytes;
    }

    private static double ms(long nanos) {
        return nanos / 1_000_000.0;
    }

    /**
     * 2,048 different heavy items into one Cosmic disk: every one comes back out exactly as it went in, through a save
     * and a load as well. Logs how long inserting, snapshotting, syncing to a terminal and saving take, and how big the
     * terminal update and the save are.
     */
    static void heavyItems(GameTestHelper h) {
        cosmicDrive(h, new BlockPos(0, 1, 0), new BlockPos(1, 1, 0));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        List<ItemStack> stacks = new ArrayList<>(TYPES);
        for (int i = 0; i < TYPES; i++) stacks.add(heavy(i));

        long t0 = System.nanoTime();
        for (ItemStack s : stacks) h.assertValueEqual(net.insert(ItemResource.of(s), 1, false), 1L, "each heavy item goes in");
        long insertNew = System.nanoTime() - t0;
        t0 = System.nanoTime();
        for (ItemStack s : stacks) net.insert(ItemResource.of(s), 1, false);
        long insertMore = System.nanoTime() - t0;
        t0 = System.nanoTime();
        int pipeInserts = 20_000;
        for (int k = 0; k < pipeInserts; k++) net.insert(ItemResource.of(stacks.get(k % TYPES)), 1, false);
        long insertRepeat = System.nanoTime() - t0;

        t0 = System.nanoTime();
        Map<ItemResource, Long> snapshot = net.snapshot();
        long snapshotTime = System.nanoTime() - t0;
        h.assertValueEqual(snapshot.size(), TYPES, "every type is listed once");

        // What an open terminal used to be sent on every change: everything at once
        var registries = h.getLevel().registryAccess();
        List<GridUpdate> everything = new ArrayList<>(snapshot.size());
        snapshot.forEach((r, a) -> everything.add(new GridUpdate(everything.size() + 1, java.util.Optional.of(r), a)));
        t0 = System.nanoTime();
        int payloadBytes = encoded(h, new GridContentsPayload(0, true, true, true, true, everything, List.of(), List.of(), java.util.Optional.empty()));
        long encodeTime = System.nanoTime() - t0;

        // What it is sent now: the first load in pieces of about 512 KB, then numbers and amounts of what changed
        GridSync sync = new GridSync();
        GridSync.Contents client = new GridSync.Contents();
        int pieces = 0;
        int largestPiece = 0;
        long firstLoadTime = 0;
        do {
            t0 = System.nanoTime();
            GridContentsPayload update = sync.next(0, true, true, true, net.snapshot(), Map.of(), java.util.Set.of(), registries);
            firstLoadTime += System.nanoTime() - t0;
            h.assertTrue(update != null, "a piece of the first load");
            int bytes = encoded(h, update);
            h.assertTrue(bytes <= GridSync.MAX_BYTES + 32 * 1024, "a piece stays near the cap: " + bytes);
            largestPiece = Math.max(largestPiece, bytes);
            client.apply(update);
            pieces++;
        } while (sync.hasMore());
        h.assertTrue(client.items().equals(net.snapshot()), "the client's copy matches the network after the first load");
        h.assertTrue(sync.next(0, true, true, true, net.snapshot(), Map.of(), java.util.Set.of(), registries) == null, "nothing changed, nothing sent");
        net.insert(ItemResource.of(stacks.get(5)), 3, false);
        long seventh = net.extract(ItemResource.of(stacks.get(7)), Long.MAX_VALUE, false);
        GridContentsPayload small = sync.next(0, true, true, true, net.snapshot(), Map.of(), java.util.Set.of(), registries);
        h.assertTrue(small != null && small.entries().size() == 2 && !small.full(), "a change sends just the two items that changed");
        h.assertTrue(small.entries().stream().allMatch(u -> u.resource().isEmpty()), "...by number, without their data");
        int smallBytes = encoded(h, small);
        h.assertTrue(smallBytes < 64, "a change to two heavy items takes a few bytes: " + smallBytes);
        client.apply(small);
        h.assertTrue(client.items().equals(net.snapshot()), "the client's copy still matches");
        h.assertTrue(!client.items().containsKey(ItemResource.of(stacks.get(7))), "an item taken out is gone from the client's copy");
        // Back as they were, for the checks below; item 7 comes back with a new number and its data
        net.insert(ItemResource.of(stacks.get(7)), seventh, false);
        net.extract(ItemResource.of(stacks.get(5)), 3, false);
        GridContentsPayload back = sync.next(0, true, true, true, net.snapshot(), Map.of(), java.util.Set.of(), registries);
        h.assertTrue(back != null && back.entries().stream().anyMatch(u -> u.resource().isPresent()), "an item seen again comes with its data");
        client.apply(back);
        h.assertTrue(client.items().equals(net.snapshot()), "and the client's copy matches again");

        // The disk's own save file: only disks that changed are saved
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        java.util.UUID id = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().getItem(0)
                .get(dev.ironvault.setup.ModComponents.DISK_ID.get());
        DiskSavedData data = DiskSavedData.get(h.getLevel().getServer());
        var file = data.file(id);
        h.assertTrue(file != null, "the Cosmic disk has its own file");
        java.util.UUID otherId = java.util.UUID.randomUUID();
        data.getOrCreate(otherId).insert(ItemResource.of(Items.COBBLESTONE), 5, 100, 10, false);
        file.setDirty(false);
        data.file(otherId).setDirty(false);
        net.insert(ItemResource.of(stacks.get(0)), 1, false);
        net.extract(ItemResource.of(stacks.get(0)), 1, false);
        h.assertTrue(file.isDirty() && !data.file(otherId).isDirty(), "a change marks only the disk it happened on for saving");
        data.remove(otherId);
        var fileCodec = DiskFile.codec(dev.ironvault.storage.DiskInventory.CODEC);
        t0 = System.nanoTime();
        Tag saved = fileCodec.encodeStart(ops, file).getOrThrow();
        long saveTime = System.nanoTime() - t0;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed((CompoundTag) saved, out);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        t0 = System.nanoTime();
        var reloaded = fileCodec.parse(ops, saved).getOrThrow().inventory();
        long loadTime = System.nanoTime() - t0;

        // Every item comes back exactly, from the reloaded file and from the live disk
        h.assertTrue(reloaded.types() == TYPES, "the reloaded disk has every type");
        for (int i = 0; i < TYPES; i++) {
            ItemResource r = ItemResource.of(stacks.get(i));
            long expected = 2 + (pipeInserts / TYPES) + (i < pipeInserts % TYPES ? 1 : 0);
            h.assertValueEqual(reloaded.contents().getOrDefault(r, 0L), expected, "reloaded count of item " + i);
        }
        t0 = System.nanoTime();
        for (int i = 0; i < TYPES; i++) {
            ItemResource r = ItemResource.of(stacks.get(i));
            long expected = 2 + (pipeInserts / TYPES) + (i < pipeInserts % TYPES ? 1 : 0);
            h.assertValueEqual(net.extract(r, Long.MAX_VALUE, false), expected, "all of item " + i + " comes back");
            h.assertTrue(ItemStack.matches(r.toStack(1), stacks.get(i)), "item " + i + " is unchanged");
        }
        long extractTime = System.nanoTime() - t0;
        h.assertValueEqual(net.snapshot().size(), 0, "the disk is empty again");

        LOGGER.info("[stress] {} types of ~{} KB each: insert new {} ms ({} us each), insert onto existing {} ms, {} pipe-style inserts {} ms ({} us each)",
                TYPES, payloadBytes / TYPES / 1024.0, ms(insertNew), ms(insertNew) * 1000 / TYPES, ms(insertMore), pipeInserts,
                ms(insertRepeat), ms(insertRepeat) * 1000 / pipeInserts);
        LOGGER.info("[stress] snapshot {} ms; everything at once would be {} KB ({} ms to encode); now the first load is {} pieces of at most {} KB ({} ms to work out), and a change of two items {} bytes",
                ms(snapshotTime), payloadBytes / 1024, ms(encodeTime), pieces, largestPiece / 1024, ms(firstLoadTime), smallBytes);
        LOGGER.info("[stress] the Cosmic disk's own file: {} KB compressed, encoded in {} ms, loaded in {} ms; extract all {} ms",
                out.size() / 1024, ms(saveTime), ms(loadTime), ms(extractTime));
        h.succeed();
    }

    /**
     * A world from before 0.6.1 keeps every disk in one file. Opened by 0.6.1, each disk moves into a file of its own with
     * nothing changed, the old file is saved empty, and from then on changing one disk rewrites only that disk's file.
     * Uses a saved-data folder of its own, with real files.
     */
    static void oldDiskFileMoves(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var registries = server.registryAccess();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        java.nio.file.Path dir;
        try {
            dir = java.nio.file.Files.createTempDirectory("ironvault-disks");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.UUID a = java.util.UUID.randomUUID();
        java.util.UUID b = java.util.UUID.randomUUID();
        var invA = new dev.ironvault.storage.DiskInventory();
        invA.insert(ItemResource.of(heavy(1)), 7, 10_000, 64, false);
        invA.insert(ItemResource.of(Items.COBBLESTONE), 640, 10_000, 64, false);
        var invB = new dev.ironvault.storage.DiskInventory();
        invB.insert(ItemResource.of(Items.DIAMOND), 12, 10_000, 64, false);
        Map<java.util.UUID, Map<ItemResource, Long>> expected = Map.of(a, Map.copyOf(invA.contents()), b, Map.copyOf(invB.contents()));

        // An old world: both disks in data/ironvault/disks.dat
        Tag oldTag = com.mojang.serialization.Codec.unboundedMap(net.minecraft.core.UUIDUtil.STRING_CODEC, dev.ironvault.storage.DiskInventory.CODEC)
                .encodeStart(ops, Map.of(a, invA, b, invB)).getOrThrow();
        DiskSavedData oldData = DiskSavedData.CODEC.parse(ops, oldTag).getOrThrow();
        var first = new net.minecraft.world.level.storage.SavedDataStorage(dir, server.getFixerUpper(), registries);
        first.set(DiskSavedData.TYPE, oldData);
        first.saveAndJoin();
        h.assertTrue(java.nio.file.Files.exists(dir.resolve("ironvault/disks.dat")), "the old single file was written");

        // 0.6.1 opens it: each disk moves to its own file
        var second = new net.minecraft.world.level.storage.SavedDataStorage(dir, server.getFixerUpper(), registries);
        DiskSavedData opened = DiskSavedData.open(second);
        for (var e : expected.entrySet()) {
            h.assertTrue(opened.find(e.getKey()) != null && opened.find(e.getKey()).contents().equals(e.getValue()), "a disk's contents moved unchanged");
        }
        second.saveAndJoin();
        java.nio.file.Path fileA = dir.resolve("ironvault/disks/" + a + ".dat");
        java.nio.file.Path fileB = dir.resolve("ironvault/disks/" + b + ".dat");
        h.assertTrue(java.nio.file.Files.exists(fileA) && java.nio.file.Files.exists(fileB), "each disk has its own file");

        // Opened again: read from the disk files, the old file has nothing left to move
        var third = new net.minecraft.world.level.storage.SavedDataStorage(dir, server.getFixerUpper(), registries);
        DiskSavedData again = DiskSavedData.open(third);
        h.assertTrue(DiskSavedData.CODEC.encodeStart(ops, third.computeIfAbsent(DiskSavedData.TYPE)).getOrThrow() instanceof CompoundTag c && c.isEmpty(),
                "the old file is empty now");
        for (var e : expected.entrySet()) {
            h.assertTrue(again.find(e.getKey()).contents().equals(e.getValue()), "a disk reads back from its own file");
        }

        // Changing disk A rewrites A's file and leaves B's alone
        try {
            byte[] beforeA = java.nio.file.Files.readAllBytes(fileA);
            byte[] beforeB = java.nio.file.Files.readAllBytes(fileB);
            java.nio.file.Files.setLastModifiedTime(fileB, java.nio.file.attribute.FileTime.fromMillis(0));
            again.find(a).insert(ItemResource.of(Items.DIRT), 3, 10_000, 64, false);
            third.saveAndJoin();
            h.assertTrue(!java.util.Arrays.equals(beforeA, java.nio.file.Files.readAllBytes(fileA)), "disk A's file was rewritten");
            h.assertTrue(java.util.Arrays.equals(beforeB, java.nio.file.Files.readAllBytes(fileB))
                    && java.nio.file.Files.getLastModifiedTime(fileB).toMillis() == 0, "disk B's file wasn't touched");
            try (var walk = java.nio.file.Files.walk(dir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        h.succeed();
    }

    /**
     * 2,048 different heavy items move from one network to another: network A's Exporter (exporting everything) fills a
     * chest and network B's Importer empties it. Nothing is lost, duplicated or changed. Logs how long it takes.
     */
    static void heavyTransfer(GameTestHelper h) {
        cosmicDrive(h, new BlockPos(0, 1, 0), new BlockPos(0, 1, 1));
        cosmicDrive(h, new BlockPos(4, 1, 0), new BlockPos(4, 1, 1));
        BlockPos chestPos = new BlockPos(2, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        TransferPart exporter = (TransferPart) IronvaultGameTests.part(h, new BlockPos(1, 1, 0), Direction.EAST, PartType.EXPORTER);
        TransferPart importer = (TransferPart) IronvaultGameTests.part(h, new BlockPos(3, 1, 0), Direction.WEST, PartType.IMPORTER);
        exporter.setWhitelist(false);
        for (TransferPart p : List.of(exporter, importer)) {
            for (int i = 0; i < 4; i++) p.getUpgrades().setItem(i, new ItemStack(i < 2 ? ModItems.SPEED_UPGRADE.get() : ModItems.STACK_UPGRADE.get()));
        }
        StorageNetwork a = network(h, new BlockPos(0, 1, 0));
        StorageNetwork b = network(h, new BlockPos(4, 1, 0));
        h.assertTrue(a != b, "two separate networks");
        List<ItemStack> stacks = new ArrayList<>(TYPES);
        for (int i = 0; i < TYPES; i++) {
            stacks.add(heavy(i));
            a.insert(ItemResource.of(stacks.get(i)), 1, false);
        }
        h.assertValueEqual(a.snapshot().size(), TYPES, "network A holds every type");
        // One export round on its own: picking what to send out of 2,048 kinds
        long round = System.nanoTime();
        exporter.transfer(a);
        round = System.nanoTime() - round;
        h.assertValueEqual(a.snapshot().size(), TYPES - 27, "one round fills the chest's 27 slots");
        long full = System.nanoTime();
        exporter.transfer(a);
        full = System.nanoTime() - full;
        h.assertValueEqual(a.snapshot().size(), TYPES - 27, "nothing more fits in the full chest");
        LOGGER.info("[stress] one export round with {} heavy types: {} ms; into the full chest: {} ms", TYPES, ms(round), ms(full));
        long start = System.nanoTime();
        long startTick = h.getTick();
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        h.succeedWhen(() -> {
            StorageNetwork na = network(h, new BlockPos(0, 1, 0));
            StorageNetwork nb = network(h, new BlockPos(4, 1, 0));
            h.assertValueEqual(na.snapshot().size(), 0, "network A emptied");
            h.assertTrue(chest.isEmpty(), "the chest is empty");
            Map<ItemResource, Long> got = nb.snapshot();
            h.assertValueEqual(got.size(), TYPES, "network B has every type");
            for (int i = 0; i < TYPES; i++) {
                h.assertValueEqual(got.getOrDefault(ItemResource.of(stacks.get(i)), 0L), 1L, "item " + i + " arrived once, unchanged");
            }
            LOGGER.info("[stress] moved {} heavy types between networks in {} ticks ({} ms of test time)",
                    TYPES, h.getTick() - startTick, ms(System.nanoTime() - start));
        });
    }
}
