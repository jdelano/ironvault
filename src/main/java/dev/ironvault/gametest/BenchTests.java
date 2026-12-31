package dev.ironvault.gametest;

import com.mojang.logging.LogUtils;
import dev.ironvault.TickProfiler;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.TerminalBlockEntity;
import dev.ironvault.block.entity.VaultChestBlockEntity;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.PartType;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.JobRequesterBlockEntity;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.iface.InterfaceBlockEntity;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.wireless.WirelessClientBlockEntity;
import dev.ironvault.wireless.WirelessHubBlockEntity;
import dev.ironvault.workbench.DiskWorkbenchBlockEntity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.slf4j.Logger;

/**
 * The biggest base we can imagine, as one network at the size cap (8,192 blocks): 500 Advanced Disk Drives of Cosmic,
 * Quantum and Singularity disks (and Infinite Disks) holding 10,000 kinds of items, 400 Autocrafters, 150 Interfaces,
 * 200 Pattern Providers by furnaces (many sped up by Accelerator Cards), 784 cable parts of every kind (Storage and
 * Conversion Monitors, Level Emitters in every mode, Storage Buses with a Limit), Vault Chests, Job Requesters keeping
 * stock, terminals open for six players and a Portable Vault for a seventh, wireless, a Ferrite Bead, generators, and
 * thousands of cables. Measures whole server ticks with the base busy and idle, how much it crafts, and with
 * {@link TickProfiler} the cost of every block and part type and of the network's own work; checks that the 0.9.0
 * blocks work in it. Writes a report to {@code bench-report.txt} in the run folder. Runs only when asked:
 * {@code -PtestOnly=bench}.
 */
final class BenchTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Tower centres are this far apart along x; every tower stands on the bus, a cable line along x at y=1, z=CZ. */
    private static final int GAP = 6;
    private static final int CZ = 3;
    private static final int WINDOW = 200;

    private BenchTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("bench_max_network", () -> BenchTests::maxNetwork);
    }

    private static void maxNetwork(GameTestHelper h) {
        Bench b = new Bench(h);
        h.onEachTick(b::tick);
        h.startSequence()
                .thenExecute(b::forceChunks)
                .thenIdle(20)
                .thenExecute(() -> b.sample("Server with nothing built (baseline)"))
                .thenIdle(WINDOW)
                .thenExecute(b::endSample)
                .thenExecute(b::build)
                .thenIdle(400)
                .thenExecute(b::startMade)
                .thenExecute(() -> b.sample("Busy: jobs crafting and smelting, parts moving items, 6 terminals open"))
                .thenIdle(WINDOW)
                .thenExecute(b::endSample)
                .thenExecute(() -> b.profile("busy"))
                .thenIdle(WINDOW)
                .thenExecute(b::endProfile)
                .thenExecute(b::endMade)
                .thenExecute(b::checks)
                .thenExecute(b::goIdle)
                .thenIdle(100)
                .thenExecute(() -> b.sample("Idle: no crafting jobs (parts and terminals still running)"))
                .thenIdle(WINDOW)
                .thenExecute(b::endSample)
                .thenExecute(() -> b.profile("idle"))
                .thenIdle(WINDOW)
                .thenExecute(b::endProfile)
                .thenExecute(b::checks)
                .thenExecute(b::report)
                .thenSucceed();
    }

    /** What the benchmark built and measured. */
    private static final class Bench {
        final GameTestHelper h;
        final ServerLevel level;
        final MinecraftServer server;
        final List<ServerPlayer> players = new ArrayList<>();
        final List<PowerCellBlockEntity> cells = new ArrayList<>();
        final List<JobRequesterBlockEntity> requesters = new ArrayList<>();
        final List<BlockPos> breakerFronts = new ArrayList<>();
        final List<BlockPos> placerFronts = new ArrayList<>();
        final List<ChunkPos> forced = new ArrayList<>();
        final List<dev.ironvault.power.Accelerator> accelerators = new ArrayList<>();
        final List<dev.ironvault.bus.StorageMonitorPart> monitors = new ArrayList<>();
        final StringBuilder report = new StringBuilder();
        final Map<String, Integer> built = new LinkedHashMap<>();
        BlockPos anchor = BlockPos.ZERO;
        ItemStack visualizer = ItemStack.EMPTY;
        String sampling;
        List<Long> samples;
        /** Garbage-collection time (ms) in each sampled tick, alongside {@link #samples}. */
        List<Long> gcSamples;
        long gcBefore = gcMillis();
        String profiling;
        long profileStart;
        int ticks;

        Bench(GameTestHelper h) {
            this.h = h;
            this.level = h.getLevel();
            this.server = level.getServer();
        }

        // ------------------------------------------------------------------ every tick

        void tick() {
            ticks++;
            // The duration of the server tick that just ended (MinecraftServer keeps the last 100)
            long last = server.getTickTimesNanos()[Math.floorMod(server.getTickCount() - 1, 100)];
            long gc = gcMillis();
            if (samples != null) {
                samples.add(last);
                gcSamples.add(gc - gcBefore);
            }
            TickProfiler.noteGc(gc - gcBefore);
            gcBefore = gc;
            TickProfiler.tickBoundary(last);
            if (players.isEmpty()) return;
            // Mock players aren't ticked by a connection: do for them what a real player's tick does for Iron Vault
            // If the server doesn't tick the mock players, do for them what a player's tick does for Iron Vault: their open
            // terminals, their wireless terminal cards, the item in their hand
            ServerPlayer first = players.get(0);
            if (first.tickCount == lastPlayerTicks) {
                for (ServerPlayer p : players) {
                    p.containerMenu.broadcastChanges();
                    NeoForgeHooks.playerTick(p);
                }
                visualizer.inventoryTick(level, first, EquipmentSlot.MAINHAND);
                manualPlayerTicks++;
            }
            lastPlayerTicks = first.tickCount;
            // An outside FE supply keeps the cells topped up, as generators from other mods would
            if (ticks % 20 == 0) for (PowerCellBlockEntity cell : cells) cell.setEnergy(PowerCellBlockEntity.CAPACITY);
            // Something to break and somewhere to place, as a cobblestone generator would
            if (ticks % 40 == 0) {
                for (BlockPos p : breakerFronts) if (level.getBlockState(p).isAir()) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
                for (BlockPos p : placerFronts) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }

        int lastPlayerTicks = -1;
        int manualPlayerTicks;

        void sample(String name) {
            sampling = name;
            samples = new ArrayList<>();
            gcSamples = new ArrayList<>();
        }

        /** Total time the JVM's collectors have spent, in ms. */
        static long gcMillis() {
            long total = 0;
            for (var gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) total += Math.max(0, gc.getCollectionTime());
            return total;
        }

        void endSample() {
            // The three slowest ticks, with the garbage collection that fell in them
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < samples.size(); i++) order.add(i);
            order.sort((a, b) -> Long.compare(samples.get(b), samples.get(a)));
            StringBuilder slowest = new StringBuilder("    slowest ticks:");
            for (int i = 0; i < Math.min(3, order.size()); i++) {
                int at = order.get(i);
                // The collectors' clock is read mid-tick, so a pause in this tick shows in this reading or the next
                long gc = gcSamples.get(at) + (at + 1 < gcSamples.size() ? gcSamples.get(at + 1) : 0);
                slowest.append(String.format("  %.2f ms (GC around it %d ms)", samples.get(at) / 1e6, gc));
            }
            long gcTotal = gcSamples.stream().mapToLong(Long::longValue).sum();
            long[] t = samples.stream().mapToLong(Long::longValue).sorted().toArray();
            samples = null;
            gcSamples = null;
            double avg = Arrays.stream(t).average().orElse(0) / 1e6;
            String line = String.format("%-75s avg %6.2f ms   p50 %6.2f   p95 %6.2f   p99 %6.2f   max %6.2f   (%d ticks)",
                    sampling, avg, pct(t, 50), pct(t, 95), pct(t, 99), t.length == 0 ? 0 : t[t.length - 1] / 1e6, t.length);
            LOGGER.info("[bench] {}", line);
            report.append(line).append('\n').append(slowest).append(String.format("   GC in the window: %d ms%n", gcTotal));
        }

        static double pct(long[] sorted, int p) {
            if (sorted.length == 0) return 0;
            return sorted[Math.min(sorted.length - 1, (int) Math.ceil(p / 100.0 * sorted.length) - 1)] / 1e6;
        }

        void profile(String name) {
            profiling = name;
            profileStart = ticks;
            TickProfiler.start();
            Jfr.start();
        }

        void endProfile() {
            Map<Object, long[]> stats = TickProfiler.stop();
            Jfr.stop(server.getServerDirectory().resolve("bench-" + profiling + ".jfr"));
            int window = ticks - (int) profileStart;
            StorageNetwork net = NetworkManager.get(level, h.absolutePos(anchor));
            Map<Object, Integer> instances = new HashMap<>();
            if (net != null) {
                for (BlockEntity be : net.blockEntities()) {
                    instances.merge(be.getBlockState().getBlock(), 1, Integer::sum);
                    if (be instanceof CableBusBlockEntity bus) for (Part part : bus.parts().values()) instances.merge(part.type(), 1, Integer::sum);
                }
            }
            report.append("\nPer block and part, ").append(profiling).append(" (").append(window).append(" ticks; µs per tick, all of them together and each):\n");
            List<Map.Entry<Object, long[]>> rows = new ArrayList<>(stats.entrySet());
            rows.sort((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));
            double blocks = 0;
            for (Map.Entry<Object, long[]> e : rows) {
                Object key = e.getKey();
                double perTick = e.getValue()[0] / 1000.0 / window;
                int count = instances.getOrDefault(key, 0);
                String name = key instanceof Block block ? BuiltInRegistries.BLOCK.getKey(block).getPath()
                        : key instanceof PartType type ? "  part: " + type.id()
                        : key instanceof String k && (k.startsWith("terminal window open") || k.startsWith("wireless terminal cards")
                        || k.startsWith("Network Visualizer")) ? "(player) " + key : "  (inside) " + key;
                if (key instanceof Block) blocks += perTick;
                double calls = e.getValue()[1] / (double) window;
                String line = count > 0
                        ? String.format("  %-58s %6d  %9.1f µs/tick   %7.3f µs each   (%.0f calls a tick)", name, count, perTick, perTick / count, calls)
                        : String.format("  %-58s %6s  %9.1f µs/tick   (%.1f calls a tick)", name, "", perTick, calls);
                report.append(line).append('\n');
            }
            report.append(String.format("  %-58s %6s  %9.1f µs/tick = %.2f ms%n", "ALL IRON VAULT BLOCKS", "", blocks, blocks / 1000));
            double players = 0;
            for (Map.Entry<Object, long[]> e : rows) {
                // Only what players' ticks do (sections like "network: ..." or "interface: ..." are inside the blocks above)
                if (e.getKey() instanceof String k && (k.startsWith("terminal window open") || k.startsWith("wireless terminal cards")
                        || k.startsWith("Network Visualizer"))) players += e.getValue()[0] / 1000.0 / window;
            }
            report.append(String.format("  %-58s %6s  %9.1f µs/tick = %.2f ms%n", "ALL IRON VAULT (blocks, and players' terminals and items)", "",
                    blocks + players, (blocks + players) / 1000));
            report.append("  The slowest ticks, and where Iron Vault's time in them went:\n");
            for (TickProfiler.Worst w : TickProfiler.worst()) {
                List<Map.Entry<Object, Long>> spent = new ArrayList<>(w.spent().entrySet());
                spent.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
                StringBuilder line = new StringBuilder(String.format("    %7.2f ms:", w.tickNanos() / 1e6));
                for (int i = 0; i < Math.min(8, spent.size()); i++) {
                    Object k = spent.get(i).getKey();
                    String n = k instanceof Block block ? BuiltInRegistries.BLOCK.getKey(block).getPath() : k instanceof PartType t ? "part " + t.id() : k.toString();
                    line.append(String.format("  %s %.2f", n, spent.get(i).getValue() / 1e6));
                }
                report.append(line).append('\n');
            }
            LOGGER.info("[bench] profiled {}: Iron Vault blocks {} ms a tick", profiling, String.format("%.2f", blocks / 1000));
        }

        static final List<Item> MADE = List.of(Items.TORCH, Items.CHEST, Items.STONE_BRICKS, Items.LADDER, Items.OAK_SLAB, Items.GLASS,
                Items.IRON_BARS, Items.PAPER);
        long madeBefore;
        int madeFrom;

        long made() {
            StorageNetwork net = NetworkManager.get(level, h.absolutePos(anchor));
            long total = 0;
            if (net != null) for (Item item : MADE) total += net.count(ItemResource.of(item));
            return total;
        }

        void startMade() {
            madeBefore = made();
            madeFrom = ticks;
        }

        /** How much the Job Requesters' items grew in storage over the busy windows: a measure of crafting speed. */
        void endMade() {
            long made = made() - madeBefore;
            String line = String.format("Crafted into storage over the busy windows: %,d of the Job Requesters' items in %d ticks (%,.0f a tick)",
                    made, ticks - madeFrom, made / (double) Math.max(1, ticks - madeFrom));
            LOGGER.info("[bench] {}", line);
            report.append(line).append('\n');
        }

        /** Whether the 0.9.0 blocks do what they should in the running base, for the report. */
        void checks() {
            StorageNetwork network = NetworkManager.get(level, h.absolutePos(anchor));
            if (network == null) return;
            var water = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
            StorageNetwork net = network;
            int speeding = 0;
            int machines = 0;
            for (var a : accelerators) {
                if (a.accelerated() > 0) speeding++;
                machines += a.accelerated();
            }
            int right = 0;
            for (var m : monitors) if (m.amount() == net.countAny(m.resource())) right++;
            boolean endless = dev.ironvault.storage.InfiniteStorage.endless(net.count(ItemResource.of(Items.COBBLESTONE)))
                    && dev.ironvault.storage.InfiniteStorage.endless(net.countFluid(water));
            int emittersOn = 0;
            int emitterCount = 0;
            for (BlockEntity be : net.blockEntities()) {
                if (!(be instanceof CableBusBlockEntity bus)) continue;
                for (Part part : bus.parts().values()) {
                    if (part instanceof dev.ironvault.bus.LevelEmitterPart e) {
                        emitterCount++;
                        if (e.lit()) emittersOn++;
                    }
                }
            }
            int portable = -1;
            for (ServerPlayer p : players) {
                if (p.containerMenu instanceof dev.ironvault.menu.PortableVaultMenu menu && menu.network() != null) portable = menu.network().itemTotals().size();
            }
            String line = String.format("Checks: %d of %d accelerated devices speeding up %d machines; %d of %d monitors showing the network's"
                            + " amount; cobblestone and water endless: %s; %d of %d Level Emitters on; Portable Vault sees %,d kinds; network upkeep %,d FE/t",
                    speeding, accelerators.size(), machines, right, monitors.size(), endless ? "yes" : "NO", emittersOn, emitterCount, portable, net.upkeep());
            LOGGER.info("[bench] {}", line);
            report.append(line).append('\n');
        }

        /** Stops every job and every Job Requester: what's left is the base at rest. */
        void goIdle() {
            for (JobRequesterBlockEntity r : requesters) {
                for (int i = 0; i < JobRequesterBlockEntity.MAX_JOBS; i++) if (!r.targets().getItem(i).isEmpty()) r.setTarget(i, ItemStack.EMPTY);
            }
            StorageNetwork net = NetworkManager.get(level, h.absolutePos(anchor));
            int cancelled = 0;
            if (net != null) {
                for (AutocrafterBlockEntity a : net.autocrafters()) {
                    while (!a.jobs().isEmpty() && a.cancel(a.jobs().iterator().next())) cancelled++;
                }
            }
            report.append(String.format("(%d jobs cancelled for the idle measurement)%n", cancelled));
        }

        void report() {
            for (ChunkPos c : forced) level.setChunkForced(c.x(), c.z(), false);
            for (ServerPlayer p : players) p.discard();
            report.append(String.format("%n(the players' ticks were run by the benchmark %d times, by the server the rest)%n", manualPlayerTicks));
            StringBuilder out = new StringBuilder("Iron Vault benchmark: the biggest base\n\nBuilt:\n");
            built.forEach((k, v) -> out.append(String.format("  %-40s %,8d%n", k, v)));
            out.append('\n').append(report);
            try {
                Path file = server.getServerDirectory().resolve("bench-report.txt");
                Files.writeString(file, out.toString());
                LOGGER.info("[bench] report written to {}\n{}", file.toAbsolutePath(), out);
            } catch (IOException e) {
                LOGGER.error("[bench] could not write the report", e);
            }
        }

        // ------------------------------------------------------------------ building

        void count(String what, int n) {
            built.merge(what, n, Integer::sum);
        }

        void set(BlockPos rel, Block block) {
            h.setBlock(rel, block);
        }

        <T extends BlockEntity> T be(BlockPos rel, Class<T> type) {
            return h.getBlockEntity(rel, type);
        }

        static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        static final int[][] CORNERS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

        /** Keeps every chunk of the base loaded and ticking, as players or chunk loaders would (before the baseline, so it counts them too). */
        void forceChunks() {
            for (int cx = -2; cx <= 9; cx++) {
                for (int cz = -2; cz <= 6; cz++) {
                    ChunkPos c = new ChunkPos((h.absolutePos(BlockPos.ZERO).getX() >> 4) + cx, (h.absolutePos(BlockPos.ZERO).getZ() >> 4) + cz);
                    level.setChunkForced(c.x(), c.z(), true);
                    forced.add(c);
                }
            }
        }

        void build() {
            long t0 = System.nanoTime();
            Deque<Block> ifaceCorners = new ArrayDeque<>();
            for (int i = 0; i < 100; i++) ifaceCorners.add(ModBlocks.POWER_CELL.get());
            for (int i = 0; i < 20; i++) ifaceCorners.add(ModBlocks.JOB_REQUESTER.get());
            for (Block t : List.of(ModBlocks.TERMINAL.get(), ModBlocks.CRAFTING_TERMINAL.get(), ModBlocks.PATTERN_TERMINAL.get(),
                    ModBlocks.CRAFTING_STATUS_TERMINAL.get(), ModBlocks.PATTERN_ACCESS_TERMINAL.get(), ModBlocks.UNIVERSAL_TERMINAL.get())) {
                ifaceCorners.addFirst(t);
            }
            for (int i = 0; i < 10; i++) ifaceCorners.add(ModBlocks.TERMINAL.get());
            ifaceCorners.add(ModBlocks.ANTENNA.get());
            ifaceCorners.add(ModBlocks.ANTENNA.get());
            ifaceCorners.add(ModBlocks.NETWORK_LOCK.get());
            ifaceCorners.add(ModBlocks.DISK_WORKBENCH.get());
            ifaceCorners.add(ModBlocks.DISK_WORKBENCH.get());
            ifaceCorners.add(ModBlocks.WIRELESS_HUB.get());
            Deque<Block> providerCorners = new ArrayDeque<>();
            for (int i = 0; i < 10; i++) {
                providerCorners.add(ModBlocks.SOLAR_PANEL.get());
                providerCorners.add(ModBlocks.POTATO_BATTERY.get());
                providerCorners.add(ModBlocks.COAL_GENERATOR.get());
            }

            int x = 2;
            int busStart = x - 1;
            anchor = new BlockPos(busStart, 1, CZ);
            x = interfaceTower(x, 19, ifaceCorners, true) + GAP;
            x = interfaceTower(x, 19, ifaceCorners, false) + GAP;
            x = ringTower(x, 32, this::drive) + GAP;
            x = ringTower(x, 31, this::drive) + GAP;
            x = ringTower(x, 25, this::autocrafter) + GAP;
            x = ringTower(x, 25, this::autocrafter) + GAP;
            x = ringTower(x, 6, this::vaultChest) + GAP;
            x = providerTower(x, 25, providerCorners) + GAP;
            x = providerTower(x, 25, providerCorners) + GAP;
            for (int t = 0; t < 4; t++) x = partTower(x, 45) + GAP;
            x = monitorTower(x, 16) + GAP;
            int busEnd = x;
            for (int bx = busStart; bx <= busEnd; bx++) {
                if (!(level.getBlockEntity(h.absolutePos(new BlockPos(bx, 1, CZ))) instanceof CableBusBlockEntity)) set(new BlockPos(bx, 1, CZ), ModBlocks.CABLE.get());
            }
            // A cable mass behind the bus (long runs in a real base), filling the network up to its cap
            int cables = 0;
            int budget = NetworkManager.MAX_NETWORK_SIZE - 40 - countNetworkBlocks();
            outer:
            for (int y = 1; y <= 40; y++) {
                for (int bx = busStart; bx <= busEnd; bx++) {
                    for (int dz = 7; dz <= 12; dz++) {
                        if (cables >= budget) break outer;
                        set(new BlockPos(bx, y, CZ + dz), ModBlocks.CABLE.get());
                        cables++;
                    }
                }
            }
            // Join it to the bus
            for (int dz = 1; dz <= 6; dz++) set(new BlockPos(busEnd, 1, CZ + dz), ModBlocks.CABLE.get());
            count("plain cables (bus, spines, cable mass)", cables + (busEnd - busStart + 1) + 6);
            ferriteBead(busEnd + 1);
            wireless();

            StorageNetwork net = NetworkManager.get(level, h.absolutePos(anchor));
            h.assertTrue(net != null && net.isPowered(), "the base's network runs");
            stock(net);
            players(net);
            report.append(String.format("Network: %,d blocks (the cap is %,d), %,d storages, %,d kinds of items stored; built in %.1f s%n%n",
                    net.size(), NetworkManager.MAX_NETWORK_SIZE, net.storages().size(), net.snapshot().size(), (System.nanoTime() - t0) / 1e9));
            LOGGER.info("[bench] built: {}", report);
        }

        int networkBlocks;

        int countNetworkBlocks() {
            return networkBlocks;
        }

        void member(BlockPos rel, Block block) {
            set(rel, block);
            networkBlocks++;
        }

        /** A 3x3 tower: a cable spine with eight devices around it on every level. */
        int ringTower(int cx, int levels, java.util.function.BiConsumer<BlockPos, Integer> device) {
            for (int y = 2; y < 2 + levels; y++) {
                member(new BlockPos(cx, y, CZ), ModBlocks.CABLE.get());
                int i = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        device.accept(new BlockPos(cx + dx, y, CZ + dz), y * 8 + i++);
                    }
                }
            }
            return cx;
        }

        void drive(BlockPos at, int n) {
            member(at, ModBlocks.ADVANCED_DISK_DRIVE.get());
            DiskDriveBlockEntity drive = be(at, DiskDriveBlockEntity.class);
            // Two drives in a hundred hold FE disks: power for the FE Cards
            boolean energy = n % 50 == 0;
            if (energy) {
                for (int i = 0; i < drive.slots(); i++) drive.getDisks().setItem(i, new ItemStack(ModItems.COSMIC_ENERGY_DISK.get()));
                count("Advanced Disk Drives (20 Cosmic FE disks)", 1);
                count("Cosmic FE disks", drive.slots());
                return;
            }
            // One in ten of Singularity disks, one in ten of Quantum, the rest Cosmic
            Item disk = n % 10 == 1 ? ModItems.SINGULARITY_DISK.get() : n % 10 == 2 ? ModItems.QUANTUM_DISK.get() : ModItems.COSMIC_DISK.get();
            String kind = n % 10 == 1 ? "Singularity" : n % 10 == 2 ? "Quantum" : "Cosmic";
            for (int i = 0; i < drive.slots(); i++) drive.getDisks().setItem(i, new ItemStack(disk));
            // Two drives also hold an Infinite Cobblestone Disk and an Infinite Water Disk
            if (infiniteDrives < 2 && n % 10 == 5) {
                infiniteDrives++;
                drive.getDisks().setItem(0, new ItemStack(ModItems.INFINITE_COBBLESTONE_DISK.get()));
                drive.getDisks().setItem(1, new ItemStack(ModItems.INFINITE_WATER_DISK.get()));
                count("Infinite Disks (cobblestone and water)", 2);
                count(kind + " disks", drive.slots() - 2);
            } else {
                count(kind + " disks", drive.slots());
            }
            count("Advanced Disk Drives (20 " + kind + " disks)", 1);
        }

        int infiniteDrives;

        static final List<ItemStack> CRAFTING = new ArrayList<>();
        static final List<ItemStack> SMELTING = new ArrayList<>();

        static void patterns() {
            if (!CRAFTING.isEmpty()) return;
            Item A = Items.AIR, P = Items.OAK_PLANKS, S = Items.STICK, C = Items.COBBLESTONE, I = Items.IRON_INGOT, T = Items.STONE;
            CRAFTING.add(IronvaultGameTests.pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG));
            CRAFTING.add(IronvaultGameTests.pattern(Items.STICK, 4, P, A, A, P));
            CRAFTING.add(IronvaultGameTests.pattern(Items.CHEST, 1, P, P, P, P, A, P, P, P, P));
            CRAFTING.add(IronvaultGameTests.pattern(Items.CRAFTING_TABLE, 1, P, P, A, P, P));
            CRAFTING.add(IronvaultGameTests.pattern(Items.TORCH, 4, Items.COAL, A, A, S));
            CRAFTING.add(IronvaultGameTests.pattern(Items.STONE_BRICKS, 4, T, T, A, T, T));
            CRAFTING.add(IronvaultGameTests.pattern(Items.FURNACE, 1, C, C, C, C, A, C, C, C, C));
            CRAFTING.add(IronvaultGameTests.pattern(Items.LADDER, 3, S, A, S, S, S, S, S, A, S));
            CRAFTING.add(IronvaultGameTests.pattern(Items.OAK_SLAB, 6, P, P, P));
            CRAFTING.add(IronvaultGameTests.pattern(Items.BOWL, 4, P, A, P, A, P));
            CRAFTING.add(IronvaultGameTests.pattern(Items.IRON_BARS, 16, I, I, I, I, I, I));
            CRAFTING.add(IronvaultGameTests.pattern(Items.RAIL, 16, I, A, I, I, S, I, I, A, I));
            CRAFTING.add(IronvaultGameTests.pattern(Items.HOPPER, 1, I, A, I, I, Items.CHEST, I, A, I));
            CRAFTING.add(IronvaultGameTests.pattern(Items.PAPER, 3, Items.SUGAR_CANE, Items.SUGAR_CANE, Items.SUGAR_CANE));
            CRAFTING.add(IronvaultGameTests.pattern(Items.STONE_SLAB, 6, T, T, T));
            SMELTING.add(smelt(Items.COBBLESTONE, Items.STONE));
            SMELTING.add(smelt(Items.SAND, Items.GLASS));
            SMELTING.add(smelt(Items.RAW_IRON, Items.IRON_INGOT));
            SMELTING.add(smelt(Items.CLAY_BALL, Items.BRICK));
            SMELTING.add(smelt(Items.CACTUS, Items.GREEN_DYE));
            SMELTING.add(smelt(Items.KELP, Items.DRIED_KELP));
        }

        static ItemStack smelt(Item in, Item out) {
            return IronvaultGameTests.encoded(PatternData.processing(List.of(new ItemStack(in)), List.of(new ItemStack(out))));
        }

        void autocrafter(BlockPos at, int n) {
            patterns();
            boolean advanced = n % 2 == 0;
            member(at, advanced ? ModBlocks.ADVANCED_AUTOCRAFTER.get() : ModBlocks.AUTOCRAFTER.get());
            AutocrafterBlockEntity a = be(at, AutocrafterBlockEntity.class);
            if (advanced) {
                a.getUpgrades().setItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get()));
                a.getUpgrades().setItem(1, new ItemStack(ModItems.SPEED_UPGRADE.get()));
                a.getUpgrades().setItem(2, new ItemStack(ModItems.STACK_UPGRADE.get()));
            } else {
                a.getUpgrades().setItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get()));
            }
            // Three patterns each, so every pattern is in many Autocrafters (parallel crafting)
            for (int i = 0; i < 3; i++) a.getPatterns().setItem(i, CRAFTING.get((n + i * 5) % CRAFTING.size()).copy());
            count(advanced ? "Advanced Autocrafters (2 Speed, 1 Stack)" : "Autocrafters (1 Speed)", 1);
        }

        void vaultChest(BlockPos at, int n) {
            member(at, ModBlocks.VAULT_CHEST.get());
            be(at, VaultChestBlockEntity.class).getDisk().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
            count("Vault Chests (a Cosmic disk)", 1);
        }

        /** A tower of Interfaces on all four sides, each facing a chest; its corners hold other devices. */
        int interfaceTower(int cx, int levels, Deque<Block> corners, boolean first) {
            int n = 0;
            for (int y = 2; y < 2 + levels; y++) {
                member(new BlockPos(cx, y, CZ), ModBlocks.CABLE.get());
                for (Direction d : SIDES) {
                    BlockPos at = new BlockPos(cx, y, CZ).relative(d);
                    boolean advanced = n++ % 3 != 0;
                    member(at, advanced ? ModBlocks.ADVANCED_INTERFACE.get() : ModBlocks.INTERFACE.get());
                    set(at.relative(d), Blocks.CHEST);
                    configureInterface(be(at, InterfaceBlockEntity.class).logic(), advanced, n);
                    count(advanced ? "Advanced Interfaces (45 entries)" : "Interfaces (9 entries)", 1);
                }
                for (int[] c : CORNERS) {
                    if (corners.isEmpty()) break;
                    Block block = corners.poll();
                    BlockPos at = new BlockPos(cx + c[0], y, CZ + c[1]);
                    member(at, block);
                    corner(at, block);
                }
            }
            return cx;
        }

        static final List<Item> STOCKED = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL, Items.REDSTONE,
                Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD, Items.QUARTZ, Items.OAK_LOG, Items.COBBLESTONE, Items.SAND,
                Items.RAW_IRON, Items.STONE, Items.GLASS, Items.OAK_PLANKS, Items.STICK, Items.TORCH);

        void configureInterface(InterfaceLogic logic, boolean advanced, int n) {
            if (!advanced) {
                for (int i = 0; i < 9; i++) logic.setTarget(i, new ItemStack(STOCKED.get((n + i) % STOCKED.size())));
                return;
            }
            for (int i = 0; i < InterfaceLogic.MAX_UPGRADES; i++) logic.upgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));
            // A fifth of them craft what they're short of
            if (n % 5 == 0) logic.upgrades().setItem(InterfaceLogic.MAX_UPGRADES, new ItemStack(ModItems.AUTOCRAFTING_CARD.get()));
            if (n % 5 == 1) {
                logic.accelerator().cards().setItem(0, new ItemStack(ModItems.ACCELERATOR_CARD.get()));
                count("Accelerator Cards on Interfaces (by chests: nothing to speed up)", 1);
            }
            for (int i = 0; i < InterfaceLogic.MAX_ENTRIES; i++) {
                int group = i / 15;
                if (group == 0) {
                    // Keep a stack of something stored ready
                    logic.setTarget(i, new ItemStack(STOCKED.get((n + i) % STOCKED.size())));
                } else if (group == 1) {
                    // Push 32 of it into the chest
                    logic.setTarget(i, new ItemStack(STOCKED.get((n + i) % STOCKED.size())));
                    logic.cycleMode(i);
                    logic.edit(i, 32, 0, 0);
                } else {
                    // Keep something the network has none of: counted every time, never found
                    logic.setTarget(i, new ItemStack(missing((n * 7 + i) % 400)));
                }
            }
        }

        static List<Item> missingItems;

        static Item missing(int i) {
            if (missingItems == null) {
                missingItems = BuiltInRegistries.ITEM.stream().filter(it -> it != Items.AIR && it.getDefaultMaxStackSize() == 64
                        && !STOCKED.contains(it)).skip(1000).limit(400).toList();
            }
            return missingItems.get(i % missingItems.size());
        }

        void corner(BlockPos at, Block block) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            BlockEntity be = level.getBlockEntity(h.absolutePos(at));
            if (be instanceof PowerCellBlockEntity cell) {
                cell.setEnergy(PowerCellBlockEntity.CAPACITY);
                cells.add(cell);
            } else if (be instanceof JobRequesterBlockEntity r) {
                requesters.add(r);
                Item[] targets = {Items.TORCH, Items.CHEST, Items.STONE_BRICKS, Items.LADDER, Items.OAK_SLAB, Items.GLASS, Items.IRON_BARS, Items.PAPER};
                for (int i = 0; i < 8; i++) {
                    r.setTarget(i, new ItemStack(targets[(i + requesters.size()) % targets.length]));
                    // A batch of 64 at a time, up to 100 million: never satisfied, always crafting
                    r.edit(i, 64, 100_000_000, 0);
                    r.toggle(i);
                }
            } else if (be instanceof DiskWorkbenchBlockEntity w) {
                boolean empty = level.getBlockEntity(h.absolutePos(at.below())) instanceof DiskWorkbenchBlockEntity;
                w.setIoMode(empty ? DiskWorkbenchBlockEntity.IoMode.EMPTY : DiskWorkbenchBlockEntity.IoMode.FILL);
                w.slots().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
                if (!empty) w.setFilterSlot(0, new ItemStack(Items.COBBLESTONE));
            }
            count(name, 1);
        }

        /** Pattern Providers on all four sides, each facing a furnace with fuel; corners hold generators. */
        int providerTower(int cx, int levels, Deque<Block> corners) {
            patterns();
            int n = 0;
            for (int y = 2; y < 2 + levels; y++) {
                member(new BlockPos(cx, y, CZ), ModBlocks.CABLE.get());
                for (Direction d : SIDES) {
                    BlockPos at = new BlockPos(cx, y, CZ).relative(d);
                    boolean advanced = n % 4 == 0;
                    member(at, advanced ? ModBlocks.ADVANCED_PATTERN_PROVIDER.get() : ModBlocks.PATTERN_PROVIDER.get());
                    BlockPos furnace = at.relative(d);
                    set(furnace, Blocks.FURNACE);
                    be(furnace, AbstractFurnaceBlockEntity.class).setItem(1, new ItemStack(Items.COAL_BLOCK, 64));
                    PatternProviderBlockEntity p = be(at, PatternProviderBlockEntity.class);
                    for (int i = 0; i < 3; i++) p.logic().patterns().setItem(i, SMELTING.get((n + i) % SMELTING.size()).copy());
                    if (n % 20 == 0) p.logic().energy().card().setItem(0, new ItemStack(ModItems.ENERGY_CARD.get()));
                    // A quarter run their furnace at 8x (three Accelerator Cards), another quarter at 2x (one)
                    int cards = n % 4 == 1 ? 3 : n % 4 == 3 ? 1 : 0;
                    for (int i = 0; i < cards; i++) p.logic().accelerator().cards().setItem(i, new ItemStack(ModItems.ACCELERATOR_CARD.get()));
                    if (cards > 0) {
                        accelerators.add(p.logic().accelerator());
                        count("Accelerator Cards (furnaces at 2x and 8x)", cards);
                    }
                    count(advanced ? "Advanced Pattern Providers (by a furnace)" : "Pattern Providers (by a furnace)", 1);
                    n++;
                }
                for (int[] c : CORNERS) {
                    if (corners.isEmpty()) break;
                    Block block = corners.poll();
                    BlockPos at = new BlockPos(cx + c[0], y, CZ + c[1]);
                    member(at, block);
                    if (level.getBlockEntity(h.absolutePos(at)) instanceof dev.ironvault.power.CoalGeneratorBlockEntity gen) {
                        gen.getFuel().setItem(0, new ItemStack(Items.COAL_BLOCK, 64));
                    }
                    count(BuiltInRegistries.BLOCK.getKey(block).getPath(), 1);
                }
            }
            return cx;
        }

        /**
         * A cable spine with a part on each side of every level. Even levels: Importers on chests, a Storage Bus on a
         * chest of goods, a Chest Link. Odd levels: Exporters pushing cobblestone into hoppers that drop it into the
         * chests below (where the Importers take it back), a Level Emitter by a lamp, and one of the rest.
         */
        int partTower(int cx, int levels) {
            patterns();
            for (int y = 2; y < 2 + levels; y++) {
                BlockPos spine = new BlockPos(cx, y, CZ);
                member(spine, ModBlocks.CABLE.get());
                boolean even = y % 2 == 0;
                for (Direction d : SIDES) {
                    BlockPos front = spine.relative(d);
                    if (even) {
                        if (d == Direction.EAST) {
                            set(front, Blocks.CHEST);
                            ChestBlockEntity chest = be(front, ChestBlockEntity.class);
                            for (int s = 0; s < 27; s++) chest.setItem(s, new ItemStack(STOCKED.get(s % STOCKED.size()), 64));
                            var bus = (dev.ironvault.bus.StorageBusPart) part(spine, d, PartType.STORAGE_BUS, "Storage Buses (on a full chest)");
                            if (y % 4 == 0) {
                                bus.setLimit(32);
                                count("  of them with a Limit of 32", 1);
                            }
                        } else if (d == Direction.WEST) {
                            set(front, Blocks.BARREL);
                            part(spine, d, PartType.CHEST_LINK, "Chest Links");
                        } else {
                            set(front, Blocks.CHEST);
                            part(spine, d, PartType.IMPORTER, "Importers (from a chest)");
                        }
                    } else {
                        if (d == Direction.NORTH || d == Direction.SOUTH) {
                            set(front, Blocks.HOPPER);
                            var exporter = (dev.ironvault.bus.TransferPart) part(spine, d, PartType.EXPORTER, "Exporters (into a hopper)");
                            exporter.setFilter(0, new ItemStack(Items.COBBLESTONE));
                        } else if (d == Direction.EAST) {
                            set(front, Blocks.REDSTONE_LAMP);
                            var emitter = (dev.ironvault.bus.LevelEmitterPart) part(spine, d, PartType.LEVEL_EMITTER, "Level Emitters");
                            emitter.getFilter().setItem(0, new ItemStack(Items.IRON_INGOT));
                            emitter.setThreshold(1_000);
                            // The 0.9.0 modes: latched, while crafting (torches, always being crafted), to craft (a farm item)
                            switch (emitters++ % 4) {
                                case 1 -> {
                                    emitter.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_LATCHED);
                                    emitter.setUntil(50_000_000);
                                    count("  of them latched", 1);
                                }
                                case 2 -> {
                                    emitter.getFilter().setItem(0, new ItemStack(Items.TORCH));
                                    emitter.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_WHILE_CRAFTING);
                                    count("  of them on while crafting", 1);
                                }
                                case 3 -> {
                                    emitter.getFilter().setItem(0, new ItemStack(missing(emitters)));
                                    emitter.setMode(dev.ironvault.bus.LevelEmitterPart.MODE_TO_CRAFT);
                                    count("  of them to craft (offering a farm's item)", 1);
                                }
                                default -> { }
                            }
                        } else {
                            westPart(spine, front, y);
                        }
                    }
                }
            }
            return cx;
        }

        int west;
        int emitters;

        void westPart(BlockPos spine, BlockPos front, int y) {
            int k = west++ % 9;
            switch (k) {
                case 0, 1 -> {
                    set(front, Blocks.CHEST);
                    boolean advanced = k == 1;
                    var p = (dev.ironvault.bus.InterfacePart) part(spine, Direction.WEST, advanced ? PartType.ADVANCED_INTERFACE : PartType.INTERFACE,
                            advanced ? "Slim Advanced Interfaces" : "Slim Interfaces");
                    configureInterface(p.logic(), advanced, west);
                }
                case 2, 3 -> {
                    set(front, Blocks.FURNACE);
                    be(front, AbstractFurnaceBlockEntity.class).setItem(1, new ItemStack(Items.COAL_BLOCK, 64));
                    boolean advanced = k == 3;
                    var p = (dev.ironvault.bus.PatternProviderPart) part(spine, Direction.WEST,
                            advanced ? PartType.ADVANCED_PATTERN_PROVIDER : PartType.PATTERN_PROVIDER,
                            advanced ? "Slim Advanced Pattern Providers" : "Slim Pattern Providers");
                    p.logic().patterns().setItem(0, SMELTING.get(west % SMELTING.size()).copy());
                    p.logic().accelerator().cards().setItem(0, new ItemStack(ModItems.ACCELERATOR_CARD.get()));
                    accelerators.add(p.logic().accelerator());
                    count("Accelerator Cards (furnaces at 2x and 8x)", 1);
                }
                case 4 -> part(spine, Direction.WEST, List.of(PartType.TERMINAL, PartType.CRAFTING_TERMINAL, PartType.PATTERN_TERMINAL,
                        PartType.CRAFTING_STATUS_TERMINAL, PartType.UNIVERSAL_TERMINAL).get(west % 5), "Terminal parts");
                case 5 -> {
                    set(front, Blocks.STONE);
                    breakerFronts.add(h.absolutePos(front));
                    var b = (dev.ironvault.bus.BlockBreakerPart) part(spine, Direction.WEST, PartType.BLOCK_BREAKER, "Block Breakers");
                    b.getTool().setItem(dev.ironvault.bus.BlockBreakerPart.TOOL_SLOT, new ItemStack(Items.NETHERITE_PICKAXE));
                }
                case 6 -> {
                    placerFronts.add(h.absolutePos(front));
                    var p = (dev.ironvault.bus.BlockPlacerPart) part(spine, Direction.WEST, PartType.BLOCK_PLACER, "Block Placers");
                    p.setFilter(0, new ItemStack(Items.COBBLESTONE));
                }
                default -> {
                    set(front, Blocks.CHEST);
                    part(spine, Direction.WEST, PartType.IMPORTER, "Importers (from a chest)");
                }
            }
        }

        /**
         * Monitors on all four sides of a spine: three Storage Monitors and a Conversion Monitor a level, showing what jobs
         * use and make (their counts change all the time), the endless cobblestone, and water.
         */
        int monitorTower(int cx, int levels) {
            List<ItemStack> shown = new ArrayList<>();
            for (Item item : List.of(Items.OAK_PLANKS, Items.STICK, Items.TORCH, Items.STONE, Items.GLASS, Items.IRON_INGOT, Items.CHEST,
                    Items.STONE_BRICKS, Items.PAPER, Items.LADDER, Items.OAK_SLAB, Items.IRON_BARS, Items.COAL, Items.SAND)) {
                shown.add(new ItemStack(item));
            }
            shown.add(new ItemStack(Items.COBBLESTONE));
            shown.add(dev.ironvault.crafting.GhostFluid.ghostFrom(new ItemStack(Items.WATER_BUCKET), true));
            int n = 0;
            for (int y = 2; y < 2 + levels; y++) {
                BlockPos spine = new BlockPos(cx, y, CZ);
                member(spine, ModBlocks.CABLE.get());
                for (Direction d : SIDES) {
                    boolean conversion = d == Direction.WEST;
                    var monitor = (dev.ironvault.bus.StorageMonitorPart) part(spine, d, conversion ? PartType.CONVERSION_MONITOR : PartType.STORAGE_MONITOR,
                            conversion ? "Conversion Monitors" : "Storage Monitors");
                    monitor.setWatched(shown.get(n++ % shown.size()).copy());
                    monitors.add(monitor);
                }
            }
            return cx;
        }

        Part part(BlockPos spine, Direction side, PartType type, String what) {
            count(what, 1);
            return be(spine, CableBusBlockEntity.class).addPart(side, type);
        }

        /** A Ferrite Bead at the end of the bus, and past it a small network that runs on this one's power. */
        void ferriteBead(int x) {
            set(new BlockPos(x, 1, CZ), ModBlocks.CABLE.get());
            be(new BlockPos(x, 1, CZ), CableBusBlockEntity.class).addPart(Direction.EAST, PartType.FERRITE_BEAD);
            set(new BlockPos(x + 1, 1, CZ), ModBlocks.CABLE.get());
            set(new BlockPos(x + 2, 1, CZ), ModBlocks.ADVANCED_DISK_DRIVE.get());
            be(new BlockPos(x + 2, 1, CZ), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.COSMIC_DISK.get()));
            count("Ferrite Bead (to a network sharing power)", 1);
        }

        /** Eight Wireless Clients 40 blocks out, linked to the hub, each with a drive of Cosmic disks. */
        void wireless() {
            WirelessHubBlockEntity hub = null;
            StorageNetwork net = NetworkManager.get(level, h.absolutePos(anchor));
            if (net != null) for (BlockEntity be : net.blockEntities()) if (be instanceof WirelessHubBlockEntity w) hub = w;
            if (hub == null) return;
            for (int i = 0; i < 8; i++) {
                BlockPos client = new BlockPos(4 + i * 3, 2, CZ + 40);
                member(client, ModBlocks.WIRELESS_CLIENT.get());
                be(client, WirelessClientBlockEntity.class).setHub(hub.globalPos());
                BlockPos drive = client.above();
                member(drive, ModBlocks.ADVANCED_DISK_DRIVE.get());
                DiskDriveBlockEntity d = be(drive, DiskDriveBlockEntity.class);
                for (int s = 0; s < d.slots(); s++) d.getDisks().setItem(s, new ItemStack(ModItems.COSMIC_DISK.get()));
            }
            count("Wireless Clients (each with a drive of 20 Cosmic disks)", 8);
        }

        /** 10,000 kinds of items: everything stackable in the game, then named ledgers; and the raw materials for the jobs. */
        void stock(StorageNetwork net) {
            int kinds = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR || item.getDefaultMaxStackSize() < 64 || missingItems != null && missingItems.contains(item)) continue;
                net.insert(ItemResource.of(item), 1_000, false);
                kinds++;
            }
            for (int i = 0; kinds < 10_000; i++, kinds++) {
                ItemStack ledger = new ItemStack(Items.PAPER);
                ledger.set(DataComponents.CUSTOM_NAME, Component.literal("Ledger " + i));
                net.insert(ItemResource.of(ledger), 100 + i, false);
            }
            for (Item raw : List.of(Items.OAK_LOG, Items.COBBLESTONE, Items.SAND, Items.RAW_IRON, Items.COAL, Items.IRON_INGOT,
                    Items.SUGAR_CANE, Items.CLAY_BALL, Items.CACTUS, Items.KELP, Items.STONE)) {
                net.insert(ItemResource.of(raw), 50_000_000, false);
            }
            count("kinds of items stored", kinds);
        }

        /**
         * A mock player's connection never agreed on Iron Vault's channels, so NeoForge refuses to send it Iron Vault's
         * messages: list them as agreed, so the menus run as they would for a real player, sending included.
         */
        static void acceptPayloads(ServerPlayer p) {
            var channels = net.neoforged.neoforge.network.registration.ChannelAttributes.getOrCreateAdHocChannels(p.connection.getConnection());
            for (String id : List.of("autocrafter_memory", "craft_plan", "grid_contents", "interface_state", "job_list",
                    "job_requester_state", "lock_state", "menu_message", "menu_text", "network_view", "pattern_tree", "upload_choices")) {
                channels.add(dev.ironvault.Ironvault.id(id));
            }
            channels.add(net.minecraft.resources.Identifier.fromNamespaceAndPath("neoforge", "advanced_open_screen"));
        }

        /** Six players, each with a terminal open; one also holds a linked wireless terminal and the Network Visualizer. */
        void players(StorageNetwork net) {
            List<TerminalBlockEntity> terminals = new ArrayList<>();
            for (BlockEntity be : net.blockEntities()) {
                if (be instanceof TerminalBlockEntity t && terminals.stream().noneMatch(o -> o.kind() == t.kind())) terminals.add(t);
            }
            for (TerminalBlockEntity t : terminals) {
                ServerPlayer p = h.makeMockServerPlayerInLevel();
                acceptPayloads(p);
                p.setPos(Vec3.atCenterOf(t.getBlockPos()).add(1.5, 0, 1.5));
                // As openFor does, without the screen-opening message a mock connection refuses
                var holders = t.shownKind() == dev.ironvault.menu.TerminalKind.ACCESS
                        ? dev.ironvault.menu.PatternHolder.collect(net) : List.<dev.ironvault.menu.PatternHolder>of();
                p.containerMenu = t.createShownMenu(1, p.getInventory(), holders);
                players.add(p);
            }
            count("players with a terminal open", players.size());
            if (players.isEmpty()) return;
            ServerPlayer carrier = h.makeMockServerPlayerInLevel();
            acceptPayloads(carrier);
            carrier.setPos(Vec3.atCenterOf(h.absolutePos(anchor)).add(0, 3, -3));
            ItemStack disk = new ItemStack(ModItems.SINGULARITY_DISK.get());
            java.util.UUID id = java.util.UUID.randomUUID();
            disk.set(ModComponents.DISK_ID.get(), id);
            var inv = dev.ironvault.storage.DiskSavedData.get(server).getOrCreate(id);
            int put = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                if (put >= 2_000 || item == Items.AIR || item.getDefaultMaxStackSize() < 64) continue;
                inv.insert(ItemResource.of(item), 5_000, dev.ironvault.storage.DiskTier.SINGULARITY.capacity(),
                        dev.ironvault.storage.DiskTier.SINGULARITY.maxTypes(), false);
                put++;
            }
            // The game has fewer stackable items than that: named ledgers make up the rest
            for (int i = 0; put < 2_000; i++, put++) {
                ItemStack ledger = new ItemStack(Items.PAPER);
                ledger.set(DataComponents.CUSTOM_NAME, Component.literal("Field notes " + i));
                inv.insert(ItemResource.of(ledger), 50 + i, dev.ironvault.storage.DiskTier.SINGULARITY.capacity(),
                        dev.ironvault.storage.DiskTier.SINGULARITY.maxTypes(), false);
            }
            ItemStack vault = new ItemStack(ModItems.PORTABLE_VAULT.get());
            dev.ironvault.item.PortableVaultItem.setDisk(vault, disk);
            carrier.getInventory().setItem(4, vault);
            carrier.containerMenu = ModItems.PORTABLE_VAULT.get().createMenu(1, carrier, 4);
            players.add(carrier);
            count("player with a Portable Vault open (Singularity disk, 2,000 kinds)", 1);
            ServerPlayer first = players.get(0);
            ItemStack terminal = new ItemStack(ModItems.WIRELESS_TERMINAL.get());
            terminal.set(ModComponents.WIRELESS_LINK.get(), GlobalPos.of(level.dimension(), h.absolutePos(anchor)));
            terminal.set(ModComponents.UPGRADES.get(), ItemContainerContents.fromItems(List.of(new ItemStack(ModItems.MAGNET_CARD.get()),
                    new ItemStack(ModItems.RESTOCK_CARD.get()))));
            terminal.set(ModComponents.MAGNET_MODE.get(), dev.ironvault.item.WirelessCards.MAGNET_NETWORK);
            first.getInventory().setItem(8, terminal);
            visualizer = new ItemStack(ModItems.NETWORK_VISUALIZER.get());
            visualizer.set(ModComponents.VISUALIZED_NETWORK.get(), GlobalPos.of(level.dimension(), h.absolutePos(anchor)));
            first.getInventory().setItem(0, visualizer);
            first.getInventory().setSelectedSlot(0);
        }

    }

    /** What a real player's tick does that matters here: the PlayerTickEvent (wireless terminal cards). */
    private static final class NeoForgeHooks {
        static void playerTick(ServerPlayer p) {
            dev.ironvault.item.WirelessCards.onPlayerTick(new PlayerTickEvent.Post(p));
        }
    }

    /** Java Flight Recorder, in this JVM, for the profiled windows: where the server thread's time goes, method by method. */
    private static final class Jfr {
        static Object recording;

        static void start() {
            try {
                var r = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
                // Every millisecond: the server is mostly waiting now, so the default (every 10-20 ms) sees little
                r.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(1));
                r.start();
                recording = r;
            } catch (Throwable e) {
                LOGGER.warn("[bench] no flight recording: {}", e.toString());
            }
        }

        static void stop(Path file) {
            if (!(recording instanceof jdk.jfr.Recording r)) return;
            try {
                r.stop();
                r.dump(file);
                LOGGER.info("[bench] flight recording written to {}", file.toAbsolutePath());
            } catch (Throwable e) {
                LOGGER.warn("[bench] flight recording not written: {}", e.toString());
            } finally {
                r.close();
                recording = null;
            }
        }
    }
}
