package dev.ironvault.crafting;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskInventory;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.FluidDiskInventory;
import dev.ironvault.storage.FluidDiskSavedData;
import dev.ironvault.storage.ResourceInventory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Holds crafting patterns and runs crafting jobs, one at a time, with more queued behind. A running job
 * keeps the intermediates it crafts in the Autocrafter's crafting memory: a small built-in memory plus
 * up to four empty disks (item disks add room for items, fluid disks for fluids). Players can take items
 * out of the memory but never put any in.
 *
 * <p>The Advanced Autocrafter also takes upgrades: each Stack Upgrade (up to four) opens another row of nine
 * pattern slots, and each Speed Upgrade (up to four) adds another helping of crafts per operation. Rows
 * locked again by taking a Stack Upgrade out keep their patterns, unused, until they are taken out.
 */
public class AutocrafterBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer, QuickInsertTarget, dev.ironvault.network.StorageProvider {
    /** Pattern slots in a row; a regular Autocrafter has just the one row. */
    public static final int PATTERN_SLOTS = 9;
    public static final int PATTERN_ROWS = 5;
    public static final int MAX_PATTERN_SLOTS = PATTERN_SLOTS * PATTERN_ROWS;
    public static final int DISK_SLOTS = 4;
    /** Card slots (Advanced only), one card each: up to four Stack Upgrades and four Speed Upgrades. */
    public static final int MAX_UPGRADES = 4;
    public static final int UPGRADE_SLOTS = 2 * MAX_UPGRADES;
    /** FE/t each Speed Upgrade adds while crafting (an Advanced Autocrafter's; a regular one's adds a half). */
    public static final int SPEED_UPKEEP = 8;
    /** A regular Autocrafter's upgrade panel: two slots, for Speed Upgrades only. */
    public static final int REGULAR_UPGRADE_SLOTS = 2;
    public static final int MAX_QUEUE = 8;
    /** Built-in crafting memory: enough for everyday sub-crafts (a stack of pistons, a few chests). */
    public static final long BUILTIN_CAPACITY = 512;
    public static final int BUILTIN_TYPES = 16;
    /** Built-in fluid memory: 16 buckets of up to 4 fluids. */
    public static final long BUILTIN_FLUID = 16_000;
    public static final int BUILTIN_FLUID_TYPES = 4;
    private static final int INTERVAL = 4;
    private static final int CRAFTS_PER_OPERATION = 2;
    /** Working on its own, each craft costs this much FE: with less power coming in than its top speed uses, it crafts slower. */
    public static final int STANDALONE_CRAFT_FE = 40;
    /** The FE it holds for working on its own (an Advanced Autocrafter, at its higher speed, holds more). */
    public static final int STANDALONE_CAPACITY = 4_000;
    public static final int ADVANCED_STANDALONE_CAPACITY = 32_000;

    /**
     * The Advanced Autocrafter: four times the speed, works on up to four independent steps of a job at
     * once (while one waits for a machine, others carry on), 16 times the built-in memory and a longer queue.
     */
    public static final int ADVANCED_CRAFTS = 8;
    public static final int ADVANCED_LANES = 4;
    public static final int ADVANCED_QUEUE = 32;
    public static final long ADVANCED_CAPACITY = 8_192;
    public static final int ADVANCED_TYPES = 64;
    public static final long ADVANCED_FLUID = 256_000;
    public static final int ADVANCED_FLUID_TYPES = 16;

    private final SimpleContainer patterns = new SimpleContainer(MAX_PATTERN_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < unlockedPatterns() && accepts(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AutocrafterBlockEntity.this.setChanged();
            dev.ironvault.network.StorageNetwork.patternsChanged(level, worldPosition);
        }
    };
    private final SimpleContainer disks = new SimpleContainer(DISK_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return acceptsDisk(stack, level == null ? null : level.getServer());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            memoryCache = null;
            return super.removeItemNoUpdate(slot);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AutocrafterBlockEntity.this.setChanged();
            usageDirty = true;
            memoryCache = null;
        }
    };
    /** The memory as last put together, and the built-in parts it was made of (see {@link #memory()}). */
    private @Nullable CraftingMemory memoryCache;
    private @Nullable Object memoryOf;
    private final SimpleContainer upgrades = new SimpleContainer(UPGRADE_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (!(stack.getItem() instanceof UpgradeItem card)) return false;
            if (!isAdvanced()) return slot < REGULAR_UPGRADE_SLOTS && card.type() == UpgradeItem.Type.SPEED
                    && UpgradeItem.roomFor(this, slot, card.type(), REGULAR_UPGRADE_SLOTS);
            return acceptsUpgrade(card.type()) && UpgradeItem.roomFor(this, slot, card.type(), MAX_UPGRADES);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AutocrafterBlockEntity.this.setChanged();
            // Stack Upgrades open rows of patterns
            dev.ironvault.network.StorageNetwork.patternsChanged(level, worldPosition);
        }
    };
    private DiskInventory builtin = new DiskInventory();
    private FluidDiskInventory builtinFluid = new FluidDiskInventory();
    /** Built-in memory for Mekanism chemicals, as large as the one for fluids. */
    private dev.ironvault.storage.ChemicalDiskInventory builtinChemical = new dev.ironvault.storage.ChemicalDiskInventory();
    private final Deque<CraftingJob> jobs = new ArrayDeque<>();
    /** The disks' tooltips (items stored) need refreshing. */
    private boolean usageDirty = true;
    /** The game tick a busy Autocrafter last took this idle one on as a helper (each one helps one at a time). */
    /** The game tick this idle one last did work on another Autocrafter's job. */
    private long helpedAt = Long.MIN_VALUE;
    /** What it last helped with: the job's target and amount, and the output of the step it worked on. */
    private @Nullable Resource helpTarget;
    private int helpAmount;
    private @Nullable Resource helpStep;

    /** With no network around it, it works on its own from its input and output slots. */
    private final StandaloneCrafter standalone = new StandaloneCrafter(this::setChanged, this::standalonePatterns,
            () -> level instanceof ServerLevel s ? s : null, this::isStandalone);
    /**
     * The FE it crafts with when working on its own: anything can push FE in (another mod's cable, a generator beside
     * it), and Power Cells on its network top it up. It takes none while it works for jobs.
     */
    private final net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler standaloneEnergy;
    /** The game tick FE last came in, so a trickle of power doesn't read as none. */
    private long fedAt = Long.MIN_VALUE;
    /** Switched to work on its own (Standalone) rather than for the network's jobs (Network, the default). */
    private boolean standaloneMode;
    /** Working on its own: the pattern slots (bits) whose result goes back into the input instead of the output. */
    private long loopPatterns;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            if (id == 7) return isHelping() ? 1 : 0;
            if (id == 8) return (isStandalone() ? 1 : 0) | (starved() ? 2 : 0) | (busy() ? 4 : 0);
            // The FE it holds working on its own, in two halves (synced values are short)
            if (id == 9) return standaloneEnergy.getAmountAsInt() & 0x7FFF;
            if (id == 10) return standaloneEnergy.getAmountAsInt() >> 15 & 0x7FFF;
            CraftingJob job = jobs.peek();
            if (job == null) return id == 5 ? 0 : -1;
            CraftingJob.StepState step = job.currentStep();
            return switch (id) {
                case 0 -> job.amount;
                case 1 -> job.stepIndex();
                case 2 -> job.stepCount();
                case 3 -> step == null ? 0 : step.done();
                case 4 -> step == null ? 0 : step.crafts();
                case 5 -> jobs.size();
                default -> job.displayStatus();
            };
        }

        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return 11;
        }
    };

    public StandaloneCrafter standalone() {
        return standalone;
    }

    /** What other mods' cables and generators push FE into: its own store while it works on its own, nothing otherwise. */
    public net.neoforged.neoforge.transfer.energy.EnergyHandler standaloneEnergy() {
        return standaloneEnergy;
    }

    public int standaloneCapacity() {
        return standaloneEnergy.getCapacityAsInt();
    }

    /** Working on its own, without FE for a craft and none coming in for a second. */
    public boolean starved() {
        return level != null && standaloneEnergy.getAmountAsInt() < STANDALONE_CRAFT_FE
                && (fedAt == Long.MIN_VALUE || level.getGameTime() - fedAt > 20) && isStandalone();
    }

    /**
     * Whether it's switched to work on its own: pipes feed it ingredients and take its results, and it crafts with FE. It
     * takes no jobs then, and its patterns don't count as the network's, even on a network with storage.
     */
    public boolean isStandalone() {
        return standaloneMode;
    }

    /** Running or queued jobs, or helping another Autocrafter: it can't be switched to work on its own then. */
    public boolean busy() {
        return !jobs.isEmpty() || isHelping();
    }

    /**
     * Switches between working for the network's jobs and working on its own. To Standalone (not while busy): its
     * memory disks come out to {@code player} (or drop, with no player or no room), and what its built-in memory holds goes
     * to storage, or out with them. Back to Network: what its Input, Output and Keep slots hold comes out the same way.
     * @return whether it switched.
     */
    public boolean setStandalone(boolean on, @Nullable Player player) {
        if (on == standaloneMode || level == null) return on == standaloneMode;
        if (on && busy()) return false;
        java.util.function.Consumer<ItemStack> give = stack -> {
            if (stack.isEmpty()) return;
            if (player != null) player.getInventory().placeItemBackInInventory(stack);
            else Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, stack);
        };
        if (on) {
            StorageNetwork network = NetworkManager.get(level, worldPosition);
            if (network != null && network.isPowered()) CraftingJob.emptyMemory(network, memory());
            builtin.contents().forEach((res, amount) -> {
                long left = amount;
                while (left > 0) {
                    int n = (int) Math.min(left, res.getMaxStackSize());
                    give.accept(res.toStack(n));
                    left -= n;
                }
            });
            builtin = new DiskInventory();
            builtin.setOnChange(this::setChanged);
            for (int i = 0; i < disks.getContainerSize(); i++) give.accept(disks.removeItemNoUpdate(i));
            disks.setChanged();
        } else {
            standalone.takeAll(give);
        }
        standaloneMode = on;
        usageDirty = true;
        setChanged();
        // Working on its own it doesn't join the Interfaces facing it: the networks on either side split (or join again)
        NetworkManager.invalidate(level);
        if (level instanceof ServerLevel serverLevel) refreshDiskUsage(serverLevel);
        return true;
    }

    /**
     * One operation working on its own: tops its FE up (from its network's FE Disks and Power Cells, through each
     * Interface facing it that has an FE Card from the network beyond, and from Autocrafters on its network holding more
     * than it), makes as many crafts as it can pay for, at {@link #STANDALONE_CRAFT_FE} each, up to its usual crafts per
     * operation, then pushes its results out: into the Interfaces facing it, then into storage on its own network (not its
     * own input); what nothing takes stays in its output.
     */
    private void standaloneTick(ServerLevel level, @Nullable StorageNetwork network) {
        List<Junction> junctions = junctions(level);
        int room = standaloneEnergy.getCapacityAsInt() - standaloneEnergy.getAmountAsInt();
        int got = 0;
        if (network != null && room > 0) got += network.drawEnergy(room);
        for (Junction j : junctions) {
            if (got >= room) break;
            if (j.powers()) got += j.network().drawEnergyAcross(room - got);
        }
        if (network != null && got < room) got += shareEnergy(network, room - got, standaloneEnergy.getAmountAsInt() + got);
        if (got > 0) {
            standaloneEnergy.set(standaloneEnergy.getAmountAsInt() + got);
            fedAt = level.getGameTime();
        }
        int affordable = Math.min(craftsPerOperation(), standaloneEnergy.getAmountAsInt() / STANDALONE_CRAFT_FE);
        int made = affordable > 0 ? standalone.craft(level, affordable) : 0;
        if (made > 0) {
            standaloneEnergy.set(standaloneEnergy.getAmountAsInt() - made * STANDALONE_CRAFT_FE);
            setChanged();
        }
        for (Junction j : junctions) pushResults(level, j);
        if (network != null && network.isPowered() && !standalone.output().isEmpty()) pushResults(network);
    }

    /**
     * FE from the other Autocrafters on its network working on their own: from each holding more than it, half the
     * difference, so power fed in through one Interface spreads along a row of them without going back and forth.
     */
    private int shareEnergy(StorageNetwork network, int max, int have) {
        int taken = 0;
        for (AutocrafterBlockEntity other : network.standaloneCrafters()) {
            if (taken >= max) break;
            if (other == this || other.isRemoved()) continue;
            int diff = other.standaloneEnergy.getAmountAsInt() - (have + taken);
            if (diff < 2) continue;
            taken += other.drainStandaloneEnergy(Math.min(max - taken, diff / 2));
        }
        return taken;
    }

    /** Puts what's in its output into storage on its own network (another Autocrafter's input included, not its own). */
    private void pushResults(StorageNetwork network) {
        SimpleContainer out = standalone.output();
        boolean moved = false;
        for (int i = 0; i < out.getContainerSize(); i++) {
            ItemStack stack = out.getItem(i);
            if (stack.isEmpty()) continue;
            int n = (int) network.insertExcept(ItemResource.of(stack), stack.getCount(), java.util.Set.of(standalone.storage(), passThrough));
            if (n <= 0) continue;
            stack.shrink(n);
            moved = true;
        }
        if (moved) out.setChanged();
    }

    /** An Interface facing an Autocrafter working on its own, on a running network the Autocrafter isn't part of. */
    private record Junction(BlockPos pos, Direction side, StorageNetwork network, boolean powers) {
    }

    /** The Interfaces it hands results to and takes power from: one per side at most. */
    private List<Junction> junctions(ServerLevel level) {
        List<Junction> list = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            BlockPos at = worldPosition.relative(dir);
            if (!level.isLoaded(at)) continue;
            dev.ironvault.power.EnergySupplier face = interfaceFacing(level, worldPosition, dir);
            if (face == null) continue;
            StorageNetwork beyond = NetworkManager.get(level, at);
            // Not its own network seen through another side: results would only come back in, and FE go round
            if (beyond == null || !beyond.isPowered() || beyond.contains(level, worldPosition)) continue;
            list.add(new Junction(at, dir, beyond, face.energySupply().active()));
        }
        return list;
    }

    /**
     * The Interface (block, or Slim Interface on a cable) facing an Autocrafter's side {@code dir}, or null. Working on its
     * own, an Autocrafter doesn't join the network through it: it's where the Autocrafter's network ends.
     */
    public static dev.ironvault.power.@Nullable EnergySupplier interfaceFacing(net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction dir) {
        BlockPos at = pos.relative(dir);
        BlockEntity be = level.getBlockEntity(at);
        if (be instanceof dev.ironvault.iface.InterfaceBlockEntity iface) return iface;
        if (be instanceof dev.ironvault.bus.CableBusBlockEntity bus && bus.getPart(dir.getOpposite()) instanceof dev.ironvault.bus.InterfacePart part) return part;
        return null;
    }

    /** Puts what's in its output into an Interface facing it, which passes it on to its network as it does for pipes. */
    private void pushResults(ServerLevel level, Junction j) {
        var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, j.pos(), j.side().getOpposite());
        if (handler == null) return;
        SimpleContainer out = standalone.output();
        boolean moved = false;
        for (int i = 0; i < out.getContainerSize(); i++) {
            ItemStack stack = out.getItem(i);
            if (stack.isEmpty()) continue;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int n = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
                if (n <= 0) continue;
                tx.commit();
                stack.shrink(n);
                moved = true;
            }
        }
        if (moved) out.setChanged();
    }

    /**
     * Working on its own, it's storage on its network: its input takes what its patterns use, first of every storage; and,
     * last of every storage, what no pattern uses passes on through the Interfaces facing it to the network beyond (seeds
     * from planters reach the main storage instead of clogging them). Ingredients never pass on: with the input full they
     * wait where they are.
     */
    @Override
    public void provideStorages(java.util.function.Consumer<dev.ironvault.network.ItemStorage> consumer) {
        if (!standaloneMode) return;
        consumer.accept(standalone.storage());
        consumer.accept(passThrough);
    }

    private final dev.ironvault.network.ItemStorage passThrough = new dev.ironvault.network.ItemStorage() {
        @Override
        public void collect(java.util.Map<ItemResource, Long> out) {
        }

        /** What goes in passes on through the Interfaces beside it. */
        @Override
        public boolean holdsWhatItTakes() {
            return false;
        }

        @Override
        public long insert(ItemResource resource, long amount, boolean simulate) {
            if (!standaloneMode || !(level instanceof ServerLevel serverLevel) || resource.isEmpty() || amount <= 0) return 0;
            if (standalone.usedByPattern(resource.toStack(1))) return 0;
            long done = 0;
            for (Junction j : junctions(serverLevel)) {
                if (done >= amount) break;
                var handler = serverLevel.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, j.pos(), j.side().getOpposite());
                if (handler == null) continue;
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    int n = handler.insert(resource, (int) Math.min(Integer.MAX_VALUE, amount - done), tx);
                    if (!simulate) tx.commit();
                    done += n;
                }
            }
            return done;
        }

        @Override
        public long extract(ItemResource resource, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public boolean contains(ItemResource resource) {
            return false;
        }

        @Override
        public int priority() {
            return Integer.MIN_VALUE;
        }
    };

    /**
     * Gives up to {@code max} of the FE it holds working on its own, to keep its network up or to power another
     * Autocrafter through an Interface. @return the FE given.
     */
    public int drainStandaloneEnergy(int max) {
        int n = Math.min(Math.max(0, max), standaloneEnergy.getAmountAsInt());
        if (n > 0) standaloneEnergy.set(standaloneEnergy.getAmountAsInt() - n);
        return n;
    }


    public AutocrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTOCRAFTER.get(), pos, state);
        int capacity = state.is(dev.ironvault.setup.ModBlocks.ADVANCED_AUTOCRAFTER.get()) ? ADVANCED_STANDALONE_CAPACITY : STANDALONE_CAPACITY;
        standaloneEnergy = new net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler(capacity, capacity, 0) {
            @Override
            public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                int n = isStandalone() ? super.insert(amount, transaction) : 0;
                if (n > 0 && level != null) fedAt = level.getGameTime();
                return n;
            }

            @Override
            protected void onEnergyChanged(int previousAmount) {
                setChanged();
            }
        };
        builtin.setOnChange(this::setChanged);
        builtinFluid.setOnChange(this::setChanged);
        builtinChemical.setOnChange(this::setChanged);
    }
    /** Removed (broken, replaced, or its chunk unloaded): the network stops using what it offered at once. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        dev.ironvault.network.StorageNetwork.storagesChanged(level, worldPosition);
    }


    /** Only crafting patterns: processing patterns belong in a Pattern Provider. */
    public static boolean accepts(ItemStack stack) {
        PatternData data = PatternItem.data(stack);
        return data != null && !data.processing();
    }

    /**
     * Memory slots take empty disks, item or fluid: the memory is for a job's intermediates, so a disk can't
     * bring anything in with it. On the client (no server) the disk's own usage summary decides.
     */
    public static boolean acceptsDisk(ItemStack stack, @Nullable MinecraftServer server) {
        if (!(stack.getItem() instanceof StorageDiskItem)) return false;
        if (server == null) {
            ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
            return usage == null || usage.used() == 0;
        }
        ResourceInventory<?> inv = diskContents(stack, server);
        return inv == null || inv.total() == 0;
    }

    /** The cards an Advanced Autocrafter takes: Stack and Speed Upgrades. */
    public static boolean acceptsUpgrade(UpgradeItem.Type type) {
        return type == UpgradeItem.Type.STACK || type == UpgradeItem.Type.SPEED;
    }

    /** How many cards of a type count (at most four, whatever a save holds). */
    public static int upgradeCount(net.minecraft.world.Container upgrades, UpgradeItem.Type type) {
        return Math.min(MAX_UPGRADES, UpgradeItem.count(upgrades, type));
    }

    /** Pattern slots in use: nine, plus nine per Stack Upgrade on an Advanced Autocrafter. */
    public static int unlockedPatterns(boolean advanced, net.minecraft.world.Container upgrades) {
        return advanced ? PATTERN_SLOTS * (1 + upgradeCount(upgrades, UpgradeItem.Type.STACK)) : PATTERN_SLOTS;
    }

    public int unlockedPatterns() {
        return unlockedPatterns(isAdvanced(), upgrades);
    }

    public int speedUpgrades() {
        return speedUpgrades(isAdvanced(), upgrades);
    }

    /** Speed Upgrades that count: up to 4 in an Advanced Autocrafter, 2 in a regular one. */
    public static int speedUpgrades(boolean advanced, net.minecraft.world.Container upgrades) {
        return Math.min(advanced ? MAX_UPGRADES : REGULAR_UPGRADE_SLOTS, UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED));
    }

    /** FE/t the Speed Upgrades add while crafting. */
    public static int speedUpkeep(boolean advanced, int speed) {
        return (advanced ? SPEED_UPKEEP : SPEED_UPKEEP / 2) * speed;
    }

    /** What is on a disk (null if it has never been used). */
    private static @Nullable ResourceInventory<?> diskContents(ItemStack stack, MinecraftServer server) {
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id == null || !(stack.getItem() instanceof StorageDiskItem disk)) return null;
        return disk.kind().files(server).find(id);
    }

    public SimpleContainer getPatterns() {
        return patterns;
    }

    public SimpleContainer getDisks() {
        return disks;
    }

    public SimpleContainer getUpgrades() {
        return upgrades;
    }

    /** The patterns it can craft: those in unlocked slots. */
    /** The patterns it crafts working on its own, each with where its result goes. */
    private List<StandaloneCrafter.Entry> standalonePatterns() {
        List<StandaloneCrafter.Entry> list = new ArrayList<>();
        for (int i = 0, n = unlockedPatterns(); i < n; i++) {
            PatternData data = PatternItem.data(patterns.getItem(i));
            if (data != null && !data.processing()) list.add(new StandaloneCrafter.Entry(data, loops(i)));
        }
        return list;
    }

    /** Whether the pattern in slot {@code slot} sends its result back into the input (working on its own). */
    public boolean loops(int slot) {
        return slot >= 0 && slot < 64 && (loopPatterns & 1L << slot) != 0;
    }

    /** Sends a pattern slot's result back into the input, or to the output again. */
    public void toggleLoop(int slot) {
        if (slot < 0 || slot >= MAX_PATTERN_SLOTS) return;
        loopPatterns ^= 1L << slot;
        setChanged();
    }

    /** The pattern slots whose result goes back into the input, as bits (for the window). */
    public long loopPatterns() {
        return loopPatterns;
    }

    public List<PatternData> patternList() {
        List<PatternData> list = new ArrayList<>();
        for (int i = 0, n = unlockedPatterns(); i < n; i++) {
            PatternData data = PatternItem.data(patterns.getItem(i));
            if (data != null && !data.processing()) list.add(data);
        }
        return list;
    }

    // ------------------------------------------------------------------ crafting memory

    /** The built-in memory and every disk in the memory slots (disks only count on the server). */
    public boolean isAdvanced() {
        return getBlockState().is(dev.ironvault.setup.ModBlocks.ADVANCED_AUTOCRAFTER.get());
    }

    /** Crafts (or batches) per step each operation (every {@value #INTERVAL} ticks); each Speed Upgrade adds as many again. */
    public int craftsPerOperation() {
        return craftsPerOperation(isAdvanced(), speedUpgrades());
    }

    /**
     * Crafts per operation (every {@link #INTERVAL} ticks). A regular Autocrafter's Speed Upgrades each add its base speed
     * again (2, 4, 6); an Advanced Autocrafter's each make it 8 times as fast, so with all four (32,768 an operation,
     * 8,192 a tick) a job is as good as instant.
     */
    public static int craftsPerOperation(boolean advanced, int speed) {
        if (!advanced) return CRAFTS_PER_OPERATION * (1 + speed);
        int crafts = ADVANCED_CRAFTS;
        for (int i = 0; i < speed; i++) crafts *= 8;
        return crafts;
    }

    /** How many times its speed without Speed Upgrades it works at, for the window. */
    public static int speedMultiplier(boolean advanced, int speed) {
        return craftsPerOperation(advanced, speed) / craftsPerOperation(advanced, 0);
    }

    /** How many steps of a job it works on at once. */
    public int lanes() {
        return isAdvanced() ? ADVANCED_LANES : 1;
    }

    public int maxQueue() {
        return isAdvanced() ? ADVANCED_QUEUE : MAX_QUEUE;
    }

    public CraftingMemory memory() {
        // Kept until a memory disk goes in or out or the built-in memory is replaced: placing a job asks every Autocrafter
        if (memoryCache != null && memoryOf == builtin && level instanceof ServerLevel) return memoryCache;
        CraftingMemory memory = buildMemory();
        if (level instanceof ServerLevel) {
            memoryCache = memory;
            memoryOf = builtin;
        }
        return memory;
    }

    private CraftingMemory buildMemory() {
        List<CraftingMemory.Part> parts = new ArrayList<>(2 + DISK_SLOTS);
        boolean advanced = isAdvanced();
        parts.add(new CraftingMemory.Part(builtin, advanced ? ADVANCED_CAPACITY : BUILTIN_CAPACITY,
                advanced ? ADVANCED_TYPES : BUILTIN_TYPES, 0));
        parts.add(new CraftingMemory.Part(builtinFluid, advanced ? ADVANCED_FLUID : BUILTIN_FLUID,
                advanced ? ADVANCED_FLUID_TYPES : BUILTIN_FLUID_TYPES, 1));
        // The chemical part only counts with Mekanism there, so the memory shown without it is as before
        if (dev.ironvault.storage.Chemicals.available()) {
            parts.add(new CraftingMemory.Part(builtinChemical, advanced ? ADVANCED_FLUID : BUILTIN_FLUID,
                    advanced ? ADVANCED_FLUID_TYPES : BUILTIN_FLUID_TYPES, 2));
        }
        if (level instanceof ServerLevel serverLevel) {
            for (int i = 0; i < DISK_SLOTS; i++) {
                ItemStack stack = disks.getItem(i);
                if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
                ResourceInventory<?> inv = disk.kind().files(serverLevel.getServer()).getOrCreate(ensureId(stack));
                parts.add(new CraftingMemory.Part(inv, disk.capacity(), disk.maxTypes(), disk.kind().ordinal()));
            }
        }
        return new CraftingMemory(parts);
    }

    /** Whether a job needing this much memory (items and kinds, millibuckets and fluid kinds) fits here at all. */
    public boolean hasMemoryFor(long items, int types, long fluid, int fluidTypes) {
        CraftingMemory memory = memory();
        return memory.capacity() >= items && memory.maxTypes() >= types
                && memory.fluidCapacity() >= fluid && memory.fluidMaxTypes() >= fluidTypes;
    }

    /**
     * A disk can come out once it holds nothing and the jobs here still fit in the memory left without it.
     * Queued jobs count: they were started on the promise of this much memory.
     */
    public boolean canRemoveDisk(int slot) {
        ItemStack stack = disks.getItem(slot);
        if (!(stack.getItem() instanceof StorageDiskItem disk)) return true;
        if (level instanceof ServerLevel serverLevel) {
            ResourceInventory<?> inv = diskContents(stack, serverLevel.getServer());
            if (inv != null && inv.total() > 0) return false;
        }
        long need = 0;
        int types = 0;
        for (CraftingJob job : jobs) {
            need = Math.max(need, disk.kind().bucketed() ? job.memoryFluid() : job.memoryItems());
            types = Math.max(types, disk.kind().bucketed() ? job.memoryFluidTypes() : job.memoryTypes());
        }
        CraftingMemory memory = memory();
        long room = disk.kind().bucketed() ? memory.fluidCapacity() : memory.capacity();
        int kinds = disk.kind().bucketed() ? memory.fluidMaxTypes() : memory.maxTypes();
        return room - disk.capacity() >= need && kinds - disk.maxTypes() >= types;
    }

    /** Bit {@code i} set: the disk in memory slot i can't come out right now. */
    public int lockedDisks() {
        int mask = 0;
        for (int i = 0; i < DISK_SLOTS; i++) {
            if (!disks.getItem(i).isEmpty() && !canRemoveDisk(i)) mask |= 1 << i;
        }
        return mask;
    }

    private UUID ensureId(ItemStack stack) {
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(ModComponents.DISK_ID.get(), id);
            setChanged();
        }
        return id;
    }

    /** Keeps the "Items: n / max" line on each disk's tooltip current. */
    private void refreshDiskUsage(ServerLevel level) {
        usageDirty = false;
        for (int i = 0; i < DISK_SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            ResourceInventory<?> inv = disk.kind().files(level.getServer()).getOrCreate(ensureId(stack));
            ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
            if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) {
                stack.set(ModComponents.DISK_USAGE.get(), usage);
                setChanged();
            }
        }
    }

    // ------------------------------------------------------------------ jobs

    /** Jobs in this Autocrafter, current first. */
    public java.util.Collection<CraftingJob> jobs() {
        return jobs;
    }

    /** Offers an item or fluid entering the network to the job here that is waiting for it; returns how much it took. */
    public long credit(StorageNetwork network, Resource resource, long amount, boolean simulate) {
        CraftingJob job = jobs.peek();
        // Only the running job hands work to machines, so only it can be waiting for something
        if (job == null || job.awaited(resource) <= 0) return 0;
        long taken = job.credit(resource, amount, simulate, simulate ? CraftingMemory.NONE : memory(), network);
        if (taken > 0 && !simulate) {
            usageDirty = true;
            setChanged();
        }
        return taken;
    }

    public int queueSize() {
        return jobs.size();
    }

    public boolean canAcceptJob() {
        return jobs.size() < maxQueue();
    }

    public void addJob(CraftingJob job) {
        jobs.add(job);
        setChanged();
    }

    /** 2 FE/t idle, 4 FE/t while crafting; the Advanced Autocrafter 8 and 32, plus 8 per Speed Upgrade while crafting. */
    @Override
    public int energyUpkeep() {
        // Working on its own it pays per craft from its own FE instead
        if (isStandalone()) return 0;
        boolean working = !jobs.isEmpty() || isHelping();
        if (isAdvanced()) return working ? 32 + speedUpkeep(true, speedUpgrades()) : 8;
        return working ? 4 + speedUpkeep(false, speedUpgrades()) : 2;
    }

    /** Whether this idle Autocrafter is working on steps of a busy one's job. */
    public boolean isHelping() {
        // (helpedAt starts at Long.MIN_VALUE: subtracting it would overflow and read as "just now")
        return jobs.isEmpty() && level != null && helpedAt != Long.MIN_VALUE && level.getGameTime() - helpedAt <= 2L * INTERVAL;
    }

    /** The target of the job it is helping with, or null when it isn't helping. */
    public @Nullable Resource helpTarget() {
        return isHelping() ? helpTarget : null;
    }

    public int helpAmount() {
        return helpAmount;
    }

    /** What the step it is helping with makes, or null when it isn't helping. */
    public @Nullable Resource helpStep() {
        return isHelping() ? helpStep : null;
    }

    /** This Autocrafter's share of an operation: its crafts per step and how many steps at once. */
    private CraftingJob.Worker worker() {
        return new CraftingJob.Worker(craftsPerOperation(), lanes());
    }

    /**
     * As a spare Autocrafter (no job of its own), works on a running job of another one on the network, in its own
     * operation: its crafts and lanes go to that job's steps, so a big job goes faster and its steps run side by side,
     * for every spare Autocrafter. Spares pick different jobs, and a different one each operation, so all running jobs
     * get help; and since each works on its own ticks, a base's many spares don't all work in one Autocrafter's tick.
     */
    private void helpOut(ServerLevel level, StorageNetwork network, long time) {
        List<AutocrafterBlockEntity> owners = network.jobsWantingHelp();
        if (owners.isEmpty()) return;
        int start = (int) Math.floorMod(Long.hashCode(worldPosition.asLong()) + time / INTERVAL, (long) owners.size());
        // If the job it picks has nothing for it, it tries a couple of others
        for (int k = 0; k < Math.min(3, owners.size()); k++) {
            AutocrafterBlockEntity owner = owners.get((start + k) % owners.size());
            if (owner == this || owner.isRemoved()) continue;
            CraftingJob job = owner.jobs.peek();
            if (job == null || job.stepsDone()) continue;
            int step = job.help(level, network, worker(), owner.memory());
            if (step < 0) continue;
            helped(job, step, time);
            owner.usageDirty = true;
            owner.setChanged();
            return;
        }
    }

    private void helped(CraftingJob job, int step, long time) {
        if (step < 0) return;
        helpedAt = time;
        helpTarget = job.target;
        helpAmount = job.amount;
        helpStep = job.step(step).pattern().mainOutput();
    }

    /**
     * An idle Autocrafter takes over a job waiting in another one's queue, if its memory has room for it: queued jobs
     * start sooner, side by side, instead of each waiting for the one before it.
     */
    private boolean takeQueuedJob(StorageNetwork network) {
        // Most of the time no job waits anywhere: the network finds that out once a tick, not once per idle Autocrafter
        if (!network.hasQueuedJobs()) return false;
        AutocrafterBlockEntity from = null;
        CraftingJob pick = null;
        for (AutocrafterBlockEntity other : network.autocrafters()) {
            if (other == this || other.jobs.size() < 2 || from != null && other.jobs.size() <= from.jobs.size()) continue;
            CraftingJob queued = other.firstQueued(j -> hasMemoryFor(j.memoryItems(), j.memoryTypes(), j.memoryFluid(), j.memoryFluidTypes()));
            if (queued != null) {
                from = other;
                pick = queued;
            }
        }
        if (from == null || !from.jobs.remove(pick)) return false;
        from.setChanged();
        jobs.add(pick);
        setChanged();
        return true;
    }

    /** How many jobs wait behind the running one. */
    public int queuedJobs() {
        return Math.max(0, jobs.size() - 1);
    }

    /** The first job waiting behind the running one that {@code fits}, or null. */
    private @Nullable CraftingJob firstQueued(java.util.function.Predicate<CraftingJob> fits) {
        boolean head = true;
        for (CraftingJob job : jobs) {
            if (head) {
                head = false;
                continue;
            }
            if (fits.test(job)) return job;
        }
        return null;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        long time = serverLevel.getGameTime();
        // Each Autocrafter works on ticks of its own, spread by position: a base's hundreds don't all work on one tick
        long phased = time + Long.hashCode(worldPosition.asLong());
        if (usageDirty && Math.floorMod(phased, 20) == 0) {
            long profile = dev.ironvault.TickProfiler.begin();
            refreshDiskUsage(serverLevel);
            dev.ironvault.TickProfiler.end("autocrafter: refreshing its memory disks' usage", profile);
        }
        if (Math.floorMod(phased, INTERVAL) != 0) return;
        StorageNetwork network = NetworkManager.get(serverLevel, worldPosition);
        if (standaloneMode) {
            standaloneTick(serverLevel, network);
            return;
        }
        if (network == null || !network.isPowered()) return;
        CraftingJob job = jobs.peek();
        if (job == null) {
            long profile = dev.ironvault.TickProfiler.begin();
            boolean took = takeQueuedJob(network);
            dev.ironvault.TickProfiler.end("autocrafter: taking over a queued job", profile);
            if (took) job = jobs.peek();
        }
        if (job == null) {
            // Leftovers of a job cancelled while storage was full or out of reach go home once there's room
            if (Math.floorMod(phased, 20) == 0) {
                CraftingMemory memory = memory();
                if (!memory.isEmpty()) {
                    long profile = dev.ironvault.TickProfiler.begin();
                    CraftingJob.emptyMemory(network, memory);
                    dev.ironvault.TickProfiler.end("autocrafter: emptying leftovers into storage", profile);
                    usageDirty = true;
                }
            }
            long profile = dev.ironvault.TickProfiler.begin();
            helpOut(serverLevel, network, time);
            dev.ironvault.TickProfiler.end("autocrafter: helping with another one's job", profile);
            return;
        }
        CraftingMemory memory = memory();
        if (!job.stepsDone()) {
            // Spare Autocrafters help in operations of their own (helpOut), spread over the ticks
            long profile = dev.ironvault.TickProfiler.begin();
            job.tick(serverLevel, network, List.of(worker()), memory);
            dev.ironvault.TickProfiler.end("autocrafter: working its own job's steps", profile);
            job.setHelpers(job.takeHelpers());
        } else if (job.isAwaiting()) {
            job.setHelpers(0);
            job.setWaitingForResults();
        } else if (flushTimed(job, network, memory)) {
            jobs.poll();
            notifyRequester(serverLevel, job, Component.translatable("message.ironvault.craft.done", Resources.line(job.target, job.amount)));
        }
        usageDirty = true;
        setChanged();
    }

    private static boolean flushTimed(CraftingJob job, StorageNetwork network, CraftingMemory memory) {
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            return job.flush(network, memory);
        } finally {
            dev.ironvault.TickProfiler.end("autocrafter: emptying a finished job's memory into storage", profile);
        }
    }

    private static void notifyRequester(ServerLevel level, CraftingJob job, Component message) {
        if (job.requester() == null) return;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(job.requester());
        if (player != null) player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.GREEN));
    }

    /** Cancels the current job and returns its items to storage (or drops what doesn't fit). */
    public void cancelCurrent() {
        CraftingJob job = jobs.peek();
        if (job != null) cancel(job);
    }

    /**
     * Cancels a job here, running or queued, and returns its items to storage. What doesn't fit is dropped,
     * except intermediates in memory: they wait there (and go to storage once there's room).
     */
    public boolean cancel(CraftingJob job) {
        if (level == null) return false;
        boolean running = jobs.peek() == job;
        if (!jobs.remove(job)) return false;
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        if (network == null || !job.flush(network, running ? memory() : CraftingMemory.NONE)) {
            for (ItemStack s : job.bufferStacks()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, s);
        }
        usageDirty = true;
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
        ContainerHelper.saveAllItems(output.child("disks"), disks.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        output.store("memory", DiskInventory.CODEC, builtin);
        output.store("fluid_memory", FluidDiskInventory.CODEC, builtinFluid);
        if (builtinChemical.total() > 0) output.store("chemical_memory", dev.ironvault.storage.ChemicalDiskInventory.CODEC, builtinChemical);
        output.store("jobs", CraftingJob.CODEC.listOf(), List.copyOf(jobs));
        standalone.save(output);
        output.putInt("standalone_energy", standaloneEnergy.getAmountAsInt());
        output.putBoolean("standalone_mode", standaloneMode);
        if (loopPatterns != 0) output.putLong("standalone_loops", loopPatterns);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        dev.ironvault.network.StorageNetwork.patternsChanged(level, worldPosition);
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        disks.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("disks"), disks.getItems());
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        UpgradeItem.spread(upgrades);
        memoryCache = null;
        builtin = input.read("memory", DiskInventory.CODEC).orElseGet(DiskInventory::new);
        builtin.setOnChange(this::setChanged);
        builtinFluid = input.read("fluid_memory", FluidDiskInventory.CODEC).orElseGet(FluidDiskInventory::new);
        builtinFluid.setOnChange(this::setChanged);
        builtinChemical = input.read("chemical_memory", dev.ironvault.storage.ChemicalDiskInventory.CODEC)
                .orElseGet(dev.ironvault.storage.ChemicalDiskInventory::new);
        builtinChemical.setOnChange(this::setChanged);
        jobs.clear();
        input.read("jobs", CraftingJob.CODEC.listOf()).ifPresent(jobs::addAll);
        standalone.load(input);
        standaloneEnergy.set(Math.clamp(input.getIntOr("standalone_energy", 0), 0, standaloneEnergy.getCapacityAsInt()));
        standaloneMode = input.getBooleanOr("standalone_mode", false);
        loopPatterns = input.getLongOr("standalone_loops", 0L);
        usageDirty = true;
    }

    /**
     * Broken: patterns, disks and upgrades drop. Jobs' items and the memory's contents go back to storage while the
     * network is up; what can't is dropped, except what is on disks, which stays on them.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        List<CraftingJob> all = new ArrayList<>(jobs);
        jobs.clear();
        StorageNetwork network = NetworkManager.get(level, pos);
        if (network != null && network.isPowered()) {
            for (CraftingJob job : all) job.flush(network, CraftingMemory.NONE);
            CraftingJob.emptyMemory(network, memory());
        }
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        for (CraftingJob job : all) {
            for (ItemStack s : job.bufferStacks()) Containers.dropItemStack(level, x, y, z, s);
        }
        builtin.contents().forEach((res, amount) -> {
            long left = amount;
            while (left > 0) {
                int n = (int) Math.min(left, res.getMaxStackSize());
                Containers.dropItemStack(level, x, y, z, res.toStack(n));
                left -= n;
            }
        });
        builtin = new DiskInventory();
        builtinFluid = new FluidDiskInventory();
        builtinChemical = new dev.ironvault.storage.ChemicalDiskInventory();
        if (level instanceof ServerLevel serverLevel) refreshDiskUsage(serverLevel);
        Containers.dropContents(level, pos, patterns);
        Containers.dropContents(level, pos, disks);
        Containers.dropContents(level, pos, upgrades);
        Containers.dropContents(level, pos, standalone.input());
        Containers.dropContents(level, pos, standalone.output());
        Containers.dropContents(level, pos, standalone.keep());
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AutocrafterMenu(id, inventory, patterns, disks, upgrades, standalone.input(), standalone.output(), standalone.keep(), data, this,
                isAdvanced());
    }

    // ------------------------------------------------------------------ sneak-use insertion

    /** Empty disks go into the memory; Speed Upgrades (and, in an Advanced Autocrafter, Stack Upgrades) into its upgrade slots. */
    @Override
    public Result quickInsert(ItemStack stack, Player player) {
        if (stack.getItem() instanceof StorageDiskItem) {
            return !standaloneMode && acceptsDisk(stack, level == null ? null : level.getServer()) ? QuickInsertTarget.insertOne(disks, stack) : Result.REFUSED;
        }
        if (UpgradeItem.is(stack, UpgradeItem.Type.STACK) || UpgradeItem.is(stack, UpgradeItem.Type.SPEED)) {
            return QuickInsertTarget.insertOne(upgrades, stack);
        }
        return Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }

    @Override
    public @Nullable Component refusal(ItemStack stack) {
        if (stack.getItem() instanceof StorageDiskItem) return Component.translatable("message.ironvault.autocrafter.disk_not_empty");
        if (UpgradeItem.is(stack, UpgradeItem.Type.STACK) && !isAdvanced()) {
            return Component.translatable("message.ironvault.autocrafter.upgrades_advanced");
        }
        if (UpgradeItem.is(stack, UpgradeItem.Type.SPEED)) {
            return Component.translatable("message.ironvault.autocrafter.speed_full", isAdvanced() ? MAX_UPGRADES : REGULAR_UPGRADE_SLOTS);
        }
        return null;
    }
}
