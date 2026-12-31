package dev.ironvault.crafting;

import dev.ironvault.Ironvault;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * What a Pattern Provider does, shared by the block and the cable part. It holds processing patterns;
 * when a job reaches a processing step it pushes one batch of inputs into a machine it faces (all or
 * nothing). Outputs come back into the network however they get there: the machine (or a hopper) can
 * push them into the provider, an Importer can pull them, or the provider takes them out of the machine
 * it fed when the machine lets it.
 *
 * <p>It reaches every face of the machine, not only the one it touches: furnaces get cookable inputs in
 * the top, fuel in the side and give results from the bottom; anything else gets inputs through the
 * touching face first and through its other faces only what that face refuses.
 *
 * <p>Fluids work the same way: fluid inputs go into the machine's tanks, fluid results come back when the
 * machine pushes them into the provider or when the provider drains them from the machine it fed.
 *
 * <p>A block in the {@link #KEEPS_PATTERN_LAYOUT} tag gets each input in the slot of the same number instead
 * (input 3 in slot 3), through the face the provider touches, so a machine with a crafting grid gets the
 * pattern's layout. With {@link #redstonePulse()} on, each delivery is followed by a short redstone pulse into
 * the block it went to, for machines that start on a signal.
 */
public class PatternProviderLogic {
    public static final int PATTERN_SLOTS = 9;
    /** Pattern slots of an Advanced Pattern Provider: a row of nine, and a row more for each Stack Upgrade. */
    public static final int ADVANCED_PATTERN_SLOTS = 45;
    /** Stack Upgrade slots of an Advanced Pattern Provider. */
    public static final int STACK_SLOTS = 4;
    private static final int PULL_INTERVAL = 10;
    /** Blocks that take a pattern's inputs by position: input {@code i} into slot {@code i}. Other mods add theirs. */
    public static final TagKey<Block> KEEPS_PATTERN_LAYOUT = TagKey.create(Registries.BLOCK, Ironvault.id("keeps_pattern_layout"));
    /** Game tests only: a block treated as if it were in {@link #KEEPS_PATTERN_LAYOUT} (tags can't change while the game runs). */
    public static @Nullable Block testLayoutBlock;
    /** How long a pulse stays on, and then off before the next one, in ticks. */
    private static final int PULSE_TICKS = 2;

    /** Where the provider is and which sides it feeds. */
    public interface Host {
        @Nullable Level level();

        BlockPos pos();

        /** Sides with machines it may feed: all six for the block, its own side for the part. */
        Direction[] machineSides();

        void markChanged();

        /** The provider's redstone output toward {@code side} changed: tell the block there. */
        void signalChanged(Direction side);
    }

    private final Host host;
    /** Blocking mode: don't feed a machine that still holds inputs of this provider's patterns. */
    private boolean blocking;
    /** After each delivery, pulse redstone into the block it went to. */
    private boolean pulse;
    /** Per side: pulses still to give, one for each delivery. */
    private final int[] pulsesWaiting = new int[6];
    /** Per side: ticks the signal stays on (above 0), or stays off before the next pulse can start (below 0). */
    private final int[] pulseTimer = new int[6];

    /** An Advanced Pattern Provider puts each input into the face of the machine its pattern names. */
    private final boolean followsFaces;
    private final SimpleContainer patterns;
    /** An Advanced Pattern Provider's Stack Upgrades: each opens another row of nine pattern slots. */
    private final SimpleContainer upgrades;

    private SimpleContainer newPatterns(int size) {
        return new SimpleContainer(size) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return accepts(stack) && slot < unlockedPatterns();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                host.markChanged();
                dev.ironvault.network.StorageNetwork.patternsChanged(host.level(), host.pos());
            }
        };
    }

    /** Items pushed into the provider, on their way into the network. */
    private final ItemStacksResourceHandler returns = new ItemStacksResourceHandler(PATTERN_SLOTS) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            host.markChanged();
        }
    };
    /** What other blocks see: they can put items in but not take them out. */
    private final ResourceHandler<ItemResource> insertOnly = new DelegatingResourceHandler<>(returns) {
        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    /** Fluid pushed into the provider, on its way into the network. */
    private final FluidStacksResourceHandler fluidReturns = new FluidStacksResourceHandler(3, 16_000) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            host.markChanged();
        }
    };
    private final ResourceHandler<FluidResource> fluidInsertOnly = new DelegatingResourceHandler<>(fluidReturns) {
        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    /** Faces tried after the touching one, in order. */
    private static final Direction[] FACE_ORDER = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN};

    /** Item handler caches per machine side and machine face. */
    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] machines = new BlockCapabilityCache[36];
    /** Fluid handler caches, the same way. */
    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction>[] tanks = new BlockCapabilityCache[36];
    private int nextSide;
    /** Sides it has pushed inputs into (bit per direction): the only ones it takes outputs back from. */
    private int fedSides;

    /** The FE Card slot and power priority (see {@link EnergySupply}). */
    private final dev.ironvault.power.EnergySupply energy;

    public PatternProviderLogic(Host host) {
        this(host, false);
    }

    /** With {@code advanced}, the 36 pattern slots of an Advanced Pattern Provider, which follows each input's face. */
    public PatternProviderLogic(Host host, boolean advanced) {
        this.host = host;
        this.followsFaces = advanced;
        this.patterns = newPatterns(advanced ? ADVANCED_PATTERN_SLOTS : PATTERN_SLOTS);
        this.upgrades = new SimpleContainer(advanced ? STACK_SLOTS : 0) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.STACK)
                        && dev.ironvault.item.UpgradeItem.roomFor(this, slot, dev.ironvault.item.UpgradeItem.Type.STACK, STACK_SLOTS);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                host.markChanged();
                // Stack Upgrades open rows of patterns
                dev.ironvault.network.StorageNetwork.patternsChanged(host.level(), host.pos());
            }
        };
        this.energy = new dev.ironvault.power.EnergySupply(host::level, host::pos, host::machineSides, host::markChanged);
        this.accelerator = new dev.ironvault.power.Accelerator(host::level, host::pos, host::machineSides, host::markChanged);
    }

    /** The Accelerator Cards (see {@link dev.ironvault.power.Accelerator}). */
    private final dev.ironvault.power.Accelerator accelerator;

    public dev.ironvault.power.Accelerator accelerator() {
        return accelerator;
    }

    public dev.ironvault.power.EnergySupply energy() {
        return energy;
    }

    /** Only processing patterns: crafting patterns belong in an Autocrafter. */
    public static boolean accepts(ItemStack stack) {
        PatternData data = PatternItem.data(stack);
        return data != null && data.processing();
    }

    public SimpleContainer patterns() {
        return patterns;
    }

    /** The insert-only handler machines and hoppers hand results back through. */
    public ResourceHandler<ItemResource> itemHandler() {
        return insertOnly;
    }

    /** Chemicals for the batch being delivered: checked to fit, put in once the batch's items and fluids are in. */
    private final List<Runnable> pendingChemicals = new ArrayList<>();

    /**
     * What Mekanism machines hand chemical results back through (with Mekanism installed): straight to the network,
     * where the job waiting for them takes them first.
     */
    public dev.ironvault.storage.ChemicalHandler chemicalHandler() {
        return new dev.ironvault.storage.ChemicalHandler() {
            @Override
            public int tanks() {
                return 1;
            }

            @Override
            public dev.ironvault.storage.ChemicalResource resource(int tank) {
                return dev.ironvault.storage.ChemicalResource.EMPTY;
            }

            @Override
            public long amount(int tank) {
                return 0;
            }

            @Override
            public long insert(dev.ironvault.storage.ChemicalResource chemical, long amount, boolean simulate) {
                StorageNetwork network = network();
                return network == null ? 0 : network.insertChemical(chemical, amount, simulate);
            }

            @Override
            public long extract(dev.ironvault.storage.ChemicalResource chemical, long amount, boolean simulate) {
                return 0;
            }
        };
    }

    private @Nullable StorageNetwork network() {
        Level level = host.level();
        if (level == null || level.isClientSide()) return null;
        StorageNetwork network = dev.ironvault.network.NetworkManager.get(level, host.pos());
        return network != null && network.isPowered() ? network : null;
    }

    /**
     * Checks a chemical fits into the machine on one side (through {@code onlyFace}, or touching face first) and queues it
     * to go in with the rest of the batch. False if it doesn't all fit.
     */
    private boolean queueChemical(Direction dir, @Nullable Direction onlyFace, dev.ironvault.storage.ChemicalResource chemical, long amount) {
        Level level = host.level();
        if (level == null) return false;
        net.minecraft.core.BlockPos pos = host.pos().relative(dir);
        long left = amount;
        for (Direction face : onlyFace != null ? new Direction[]{onlyFace} : touchingFirst(dir.getOpposite())) {
            dev.ironvault.storage.ChemicalHandler handler = dev.ironvault.storage.Chemicals.block(level, pos, face);
            if (handler == null) continue;
            long fits = handler.insert(chemical, left, true);
            if (fits <= 0) continue;
            long n = fits;
            pendingChemicals.add(() -> {
                dev.ironvault.storage.ChemicalHandler h = dev.ironvault.storage.Chemicals.block(level, pos, face);
                long in = h == null ? 0 : h.insert(chemical, n, false);
                // Should the machine take less than it said, the rest goes back to the network
                StorageNetwork network = network();
                if (in < n && network != null) network.store(chemical, n - in, false);
            });
            left -= fits;
            if (left <= 0) break;
        }
        return left <= 0;
    }

    /** The insert-only handler machines hand fluid results back through. */
    public ResourceHandler<FluidResource> fluidHandler() {
        return fluidInsertOnly;
    }

    public boolean advanced() {
        return followsFaces;
    }

    public SimpleContainer upgrades() {
        return upgrades;
    }

    /** The sides it feeds machines on (every side for the block, the faced side for a slim provider). */
    public Direction[] machineSides() {
        return host.machineSides();
    }

    /** Pattern slots in use: nine, plus nine per Stack Upgrade on an Advanced Pattern Provider. */
    public int unlockedPatterns() {
        return unlockedPatterns(patterns.getContainerSize(), upgrades);
    }

    /** Pattern slots in use, for a provider with {@code slots} slots and these cards (the menu works it out on the client too). */
    public static int unlockedPatterns(int slots, net.minecraft.world.Container upgrades) {
        if (slots <= PATTERN_SLOTS) return slots;
        int cards = Math.min(STACK_SLOTS, dev.ironvault.item.UpgradeItem.count(upgrades, dev.ironvault.item.UpgradeItem.Type.STACK));
        return Math.min(slots, PATTERN_SLOTS * (1 + cards));
    }

    /** The patterns it can push: those in unlocked slots (a locked row keeps its patterns but doesn't use them). */
    public List<PatternData> patternList() {
        List<PatternData> list = new ArrayList<>();
        for (int i = 0, n = unlockedPatterns(); i < n; i++) {
            PatternData data = PatternItem.data(patterns.getItem(i));
            if (data != null && data.processing()) list.add(data);
        }
        return list;
    }

    public boolean hasPattern(PatternData pattern) {
        for (int i = 0, n = unlockedPatterns(); i < n; i++) {
            if (pattern.equals(PatternItem.data(patterns.getItem(i)))) return true;
        }
        return false;
    }

    /** The level, if the block on one side is a loaded machine (other network blocks don't count). */
    private @Nullable ServerLevel machineLevel(Direction dir) {
        if (!(host.level() instanceof ServerLevel level)) return null;
        BlockPos target = host.pos().relative(dir);
        if (!level.isLoaded(target) || level.getBlockState(target).getBlock() instanceof NetworkBlock) return null;
        return level;
    }

    /** The item handler of the machine on one side as seen from one of its faces, or null. */
    private @Nullable ResourceHandler<ItemResource> machine(Direction dir, Direction face) {
        ServerLevel level = machineLevel(dir);
        if (level == null) return null;
        int key = dir.ordinal() * 6 + face.ordinal();
        BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache = machines[key];
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, host.pos().relative(dir), face);
            machines[key] = cache;
        }
        return cache.getCapability();
    }

    /** The fluid handler of the machine on one side as seen from one of its faces, or null. */
    private @Nullable ResourceHandler<FluidResource> tank(Direction dir, Direction face) {
        ServerLevel level = machineLevel(dir);
        if (level == null) return null;
        int key = dir.ordinal() * 6 + face.ordinal();
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = tanks[key];
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, host.pos().relative(dir), face);
            tanks[key] = cache;
        }
        return cache.getCapability();
    }

    private @Nullable AbstractFurnaceBlockEntity furnace(Direction dir) {
        ServerLevel level = machineLevel(dir);
        return level != null && level.getBlockEntity(host.pos().relative(dir)) instanceof AbstractFurnaceBlockEntity f ? f : null;
    }

    static RecipeType<?> cookingType(AbstractFurnaceBlockEntity furnace) {
        if (furnace instanceof BlastFurnaceBlockEntity) return RecipeType.BLASTING;
        if (furnace instanceof SmokerBlockEntity) return RecipeType.SMOKING;
        return RecipeType.SMELTING;
    }

    /** Faces to put an item in through, best first. */
    private Direction[] insertFaces(Direction dir, ItemResource res) {
        Direction touching = dir.getOpposite();
        AbstractFurnaceBlockEntity furnace = furnace(dir);
        if (furnace != null && furnace.getLevel() instanceof ServerLevel level) {
            // A furnace takes what it cooks in the top and fuel in a side. Logs are both: they go in the top.
            ItemStack stack = res.toStack();
            @SuppressWarnings("unchecked")
            RecipeType<net.minecraft.world.item.crafting.AbstractCookingRecipe> type =
                    (RecipeType<net.minecraft.world.item.crafting.AbstractCookingRecipe>) cookingType(furnace);
            boolean cooks = level.getServer().getRecipeManager().getRecipeFor(type, new SingleRecipeInput(stack), level).isPresent();
            boolean fuel = stack.getBurnTime(type, level.fuelValues()) > 0;
            if (fuel && !cooks) return new Direction[]{touching.getAxis().isHorizontal() ? touching : Direction.NORTH};
            return new Direction[]{Direction.UP};
        }
        return touchingFirst(touching);
    }

    /** Faces to take results out through: a furnace's bottom, otherwise the touching face and then the bottom. */
    private Direction[] extractFaces(Direction dir) {
        Direction touching = dir.getOpposite();
        if (furnace(dir) != null || touching == Direction.DOWN) return new Direction[]{Direction.DOWN};
        return new Direction[]{touching, Direction.DOWN};
    }

    private static Direction[] touchingFirst(Direction touching) {
        Direction[] faces = new Direction[6];
        faces[0] = touching;
        int n = 1;
        for (Direction d : FACE_ORDER) if (d != touching) faces[n++] = d;
        return faces;
    }

    /** Puts items into the machine on one side through the faces that suit them; returns how many went in. */
    private int insert(Direction dir, ItemResource res, int amount, TransactionContext tx) {
        int done = 0;
        for (Direction face : insertFaces(dir, res)) {
            ResourceHandler<ItemResource> handler = machine(dir, face);
            if (handler == null) continue;
            done += ResourceHandlerUtil.insertStacking(handler, res, amount - done, tx);
            if (done >= amount) break;
        }
        return done;
    }

    /** Puts fluid into the machine on one side, touching face first; returns how much went in. */
    private int insertFluid(Direction dir, FluidResource fluid, int amount, TransactionContext tx) {
        int done = 0;
        for (Direction face : touchingFirst(dir.getOpposite())) {
            ResourceHandler<FluidResource> handler = tank(dir, face);
            if (handler == null) continue;
            done += handler.insert(fluid, amount - done, tx);
            if (done >= amount) break;
        }
        return done;
    }

    public boolean blocking() {
        return blocking;
    }

    public void setBlocking(boolean blocking) {
        if (this.blocking == blocking) return;
        this.blocking = blocking;
        host.markChanged();
    }

    /** Whether each delivery is followed by a redstone pulse into the block it went to. */
    public boolean redstonePulse() {
        return pulse;
    }

    public void setRedstonePulse(boolean pulse) {
        if (this.pulse == pulse) return;
        this.pulse = pulse;
        if (!pulse) java.util.Arrays.fill(pulsesWaiting, 0);
        host.markChanged();
    }

    /** Redstone power toward one side: 15 while a pulse is on there. */
    public int signal(Direction side) {
        return pulseTimer[side.ordinal()] > 0 ? 15 : 0;
    }

    /** Whether a block takes a pattern's inputs by position (input {@code i} into slot {@code i}). */
    public static boolean keepsLayout(BlockState state) {
        return state.is(KEEPS_PATTERN_LAYOUT) || testLayoutBlock != null && state.is(testLayoutBlock);
    }

    /** Starts the next pulse toward a side, if one is waiting and the last one has ended. */
    private void startPulse(Direction side) {
        int d = side.ordinal();
        if (pulseTimer[d] != 0 || pulsesWaiting[d] <= 0) return;
        pulsesWaiting[d]--;
        pulseTimer[d] = PULSE_TICKS;
        host.markChanged();
        host.signalChanged(side);
    }

    /** Runs the pulses: on for {@link #PULSE_TICKS}, then off for as long before the next. Every tick, powered or not. */
    public void tickRedstone() {
        for (Direction side : Direction.values()) {
            int d = side.ordinal();
            if (pulseTimer[d] > 0) {
                if (--pulseTimer[d] == 0) {
                    pulseTimer[d] = -PULSE_TICKS;
                    host.markChanged();
                    host.signalChanged(side);
                }
            } else if (pulseTimer[d] < 0) {
                pulseTimer[d]++;
            }
            startPulse(side);
        }
    }

    /**
     * Blocking mode: whether the machine on one side is still busy with an earlier batch, i.e. holds any input of any
     * of this provider's patterns. For a furnace only what's cooking counts (leftover fuel doesn't hold it up).
     */
    private boolean busy(Direction dir) {
        AbstractFurnaceBlockEntity furnace = furnace(dir);
        if (furnace != null) return !furnace.getItem(0).isEmpty();
        java.util.Set<Resource> inputs = new java.util.HashSet<>();
        for (PatternData p : patternList()) inputs.addAll(p.ingredients().keySet());
        Direction face = dir.getOpposite();
        ResourceHandler<ItemResource> items = machine(dir, face);
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                if (items.getAmountAsLong(i) > 0 && inputs.contains(items.getResource(i))) return true;
            }
        }
        ResourceHandler<FluidResource> fluids = tank(dir, face);
        if (fluids != null) {
            for (int i = 0; i < fluids.size(); i++) {
                if (fluids.getAmountAsLong(i) > 0 && inputs.contains(fluids.getResource(i))) return true;
            }
        }
        Level level = host.level();
        dev.ironvault.storage.ChemicalHandler chemicals = level == null ? null : dev.ironvault.storage.Chemicals.block(level, host.pos().relative(dir), face);
        if (chemicals != null) {
            for (int i = 0; i < chemicals.tanks(); i++) {
                if (chemicals.amount(i) > 0 && inputs.contains(chemicals.resource(i))) return true;
            }
        }
        return false;
    }

    /** Whether there is something on that side to feed: an inventory, a tank or a furnace. */
    private boolean isMachine(Direction dir) {
        Direction face = dir.getOpposite();
        if (machine(dir, face) != null || tank(dir, face) != null || furnace(dir) != null) return true;
        Level level = host.level();
        return level != null && dev.ironvault.storage.Chemicals.block(level, host.pos().relative(dir), face) != null;
    }

    /**
     * Pushes one batch of a pattern's inputs (items and fluids) into a machine that takes all of them.
     * Machines take turns. Returns where the machine is, or null if none had room.
     */
    public @Nullable GlobalPos push(PatternData pattern) {
        Direction[] sides = host.machineSides();
        for (int i = 0; i < sides.length; i++) {
            int index = (nextSide + i) % sides.length;
            Direction dir = sides[index];
            if (!isMachine(dir) || blocking && busy(dir)) continue;
            pendingChemicals.clear();
            try (Transaction tx = Transaction.openRoot()) {
                boolean all = keepsLayout(dir) ? insertInPlace(dir, pattern, tx)
                        : followsFaces && pattern.hasFaces() ? insertByFace(dir, pattern, tx) : insertAll(dir, pattern, tx);
                if (!all) continue;
                tx.commit();
            }
            // Chemicals don't take part in the transaction: they go in once the rest has
            for (Runnable put : pendingChemicals) put.run();
            pendingChemicals.clear();
            if (pulse) {
                pulsesWaiting[dir.ordinal()]++;
                host.markChanged();
                startPulse(dir);
            }
            nextSide = (index + 1) % sides.length;
            if ((fedSides & (1 << dir.ordinal())) == 0) {
                fedSides |= 1 << dir.ordinal();
                host.markChanged();
            }
            Level level = host.level();
            return level == null ? null : GlobalPos.of(level.dimension(), host.pos().relative(dir));
        }
        return null;
    }

    /** Whether the block on one side takes a pattern's inputs by position. */
    private boolean keepsLayout(Direction dir) {
        Level level = host.level();
        return level != null && keepsLayout(level.getBlockState(host.pos().relative(dir)));
    }

    /** Puts all of a batch's items and fluids into the machine on one side, each where it fits; false if any didn't fit. */
    private boolean insertAll(Direction dir, PatternData pattern, TransactionContext tx) {
        for (Map.Entry<Resource, Long> in : pattern.ingredients().entrySet()) {
            if (in.getKey() instanceof dev.ironvault.storage.ChemicalResource chemical) {
                if (!queueChemical(dir, null, chemical, in.getValue())) return false;
                continue;
            }
            int amount = (int) Math.min(Integer.MAX_VALUE, in.getValue());
            int done = in.getKey() instanceof FluidResource fluid ? insertFluid(dir, fluid, amount, tx)
                    : insert(dir, (ItemResource) in.getKey(), amount, tx);
            if (done < amount) return false;
        }
        return true;
    }

    /**
     * For a pattern that names faces (Advanced Pattern Provider): each input with a face goes into the machine through
     * that face only, the rest wherever they fit, as usual. False if any input didn't fit.
     */
    private boolean insertByFace(Direction dir, PatternData pattern, TransactionContext tx) {
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack item = pattern.inputs().get(i);
            FluidStack fluid = pattern.fluidInputs().get(i);
            if (item.isEmpty() && fluid.isEmpty()) continue;
            Direction face = pattern.face(i);
            if (GhostChemical.isChemical(item)) {
                if (!queueChemical(dir, face, GhostChemical.resource(item), GhostChemical.amount(item))) return false;
                continue;
            }
            int amount = item.isEmpty() ? fluid.getAmount() : item.getCount();
            int done;
            if (face == null) {
                done = item.isEmpty() ? insertFluid(dir, FluidResource.of(fluid), amount, tx) : insert(dir, ItemResource.of(item), amount, tx);
            } else if (item.isEmpty()) {
                ResourceHandler<FluidResource> tank = tank(dir, face);
                done = tank == null ? 0 : tank.insert(FluidResource.of(fluid), amount, tx);
            } else {
                ResourceHandler<ItemResource> handler = machine(dir, face);
                done = handler == null ? 0 : ResourceHandlerUtil.insertStacking(handler, ItemResource.of(item), amount, tx);
            }
            if (done < amount) return false;
        }
        return true;
    }

    /**
     * For a block that keeps the pattern's layout: input {@code i}, its whole count, into slot {@code i} of the face
     * the provider touches, and fluids as usual. False if any slot takes less: nothing is ever put anywhere else,
     * since an item in the wrong slot of a crafting grid makes nothing.
     */
    private boolean insertInPlace(Direction dir, PatternData pattern, TransactionContext tx) {
        ResourceHandler<ItemResource> handler = machine(dir, dir.getOpposite());
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack in = pattern.inputs().get(i);
            if (in.isEmpty()) continue;
            if (GhostChemical.isChemical(in)) {
                if (!queueChemical(dir, null, GhostChemical.resource(in), GhostChemical.amount(in))) return false;
                continue;
            }
            if (handler == null || i >= handler.size() || handler.insert(i, ItemResource.of(in), in.getCount(), tx) != in.getCount()) {
                return false;
            }
        }
        for (FluidStack f : pattern.fluidInputs()) {
            if (!f.isEmpty() && insertFluid(dir, FluidResource.of(f), f.getAmount(), tx) < f.getAmount()) return false;
        }
        return true;
    }

    /** Passes on what was pushed in and, every few ticks, collects awaited outputs from fed machines. */
    public void serverTick(StorageNetwork network) {
        if (!(host.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < returns.size(); i++) {
            ItemResource res = returns.getResource(i);
            if (res.isEmpty()) continue;
            int amount = returns.getAmountAsInt(i);
            long accepted = network.insert(res, amount, true);
            if (accepted <= 0) continue;
            int taken;
            try (Transaction tx = Transaction.openRoot()) {
                taken = returns.extract(i, res, (int) accepted, tx);
                tx.commit();
            }
            long stored = network.insert(res, taken, false);
            if (stored < taken) {
                try (Transaction tx = Transaction.openRoot()) {
                    returns.insert(i, res, (int) (taken - stored), tx);
                    tx.commit();
                }
            }
        }
        for (int i = 0; i < fluidReturns.size(); i++) {
            FluidResource res = fluidReturns.getResource(i);
            if (res.isEmpty()) continue;
            int amount = fluidReturns.getAmountAsInt(i);
            long accepted = network.insertFluid(res, amount, true);
            if (accepted <= 0) continue;
            int taken;
            try (Transaction tx = Transaction.openRoot()) {
                taken = fluidReturns.extract(i, res, (int) accepted, tx);
                tx.commit();
            }
            long stored = network.insertFluid(res, taken, false);
            if (stored < taken) {
                try (Transaction tx = Transaction.openRoot()) {
                    fluidReturns.insert(i, res, (int) (taken - stored), tx);
                    tx.commit();
                }
            }
        }
        // Spread by position, so a base's providers don't all look into their machines on the same tick
        if (Math.floorMod(level.getGameTime() + Long.hashCode(host.pos().asLong()), PULL_INTERVAL) == 0) pullResults(network);
    }

    /**
     * Takes outputs that jobs are waiting for out of the machines this provider has fed (where they allow it),
     * never out of other neighbouring inventories.
     */
    private void pullResults(StorageNetwork network) {
        if (fedSides == 0) return;
        Map<Resource, Long> awaited = network.awaitedOutputs();
        if (awaited.isEmpty()) return;
        for (Direction dir : host.machineSides()) {
            if ((fedSides & (1 << dir.ordinal())) == 0) continue;
            for (Direction face : extractFaces(dir)) {
                ResourceHandler<ItemResource> handler = machine(dir, face);
                if (handler != null) pullFrom(handler, network, awaited);
                ResourceHandler<FluidResource> tank = tank(dir, face);
                if (tank != null) drainFrom(tank, network, awaited);
                dev.ironvault.storage.ChemicalHandler chemicals = dev.ironvault.storage.Chemicals.block(host.level(), host.pos().relative(dir), face);
                if (chemicals != null) drainChemicals(chemicals, network, awaited);
            }
        }
    }

    /** Takes awaited chemicals out of a Mekanism machine into the network (only what the network has room for). */
    private void drainChemicals(dev.ironvault.storage.ChemicalHandler handler, StorageNetwork network, Map<Resource, Long> awaited) {
        for (int tank = 0; tank < handler.tanks(); tank++) {
            dev.ironvault.storage.ChemicalResource res = handler.resource(tank);
            long want = awaited.getOrDefault(res, 0L);
            if (res.isEmpty() || want <= 0) continue;
            long room = network.insertChemical(res, Math.min(want, handler.amount(tank)), true);
            if (room <= 0) continue;
            long got = handler.extract(res, room, false);
            if (got <= 0) continue;
            long stored = network.insertChemical(res, got, false);
            if (stored < got) handler.insert(res, got - stored, false);
            awaited.merge(res, -got, Long::sum);
        }
    }

    /** Drains awaited fluid out of a machine's tanks into the network (only what the network has room for). */
    private void drainFrom(ResourceHandler<FluidResource> handler, StorageNetwork network, Map<Resource, Long> awaited) {
        for (int slot = 0; slot < handler.size(); slot++) {
            FluidResource res = handler.getResource(slot);
            long want = awaited.getOrDefault(res, 0L);
            if (res.isEmpty() || want <= 0) continue;
            long room = network.insertFluid(res, want, true);
            if (room <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = handler.extract(slot, res, (int) Math.min(room, Integer.MAX_VALUE), tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insertFluid(res, got, false);
            if (stored < got) {
                try (Transaction tx = Transaction.openRoot()) {
                    int left = (int) (got - stored);
                    left -= fluidReturns.insert(res, left, tx);
                    if (left > 0) handler.insert(slot, res, left, tx);
                    tx.commit();
                }
            }
            awaited.merge(res, -(long) got, Long::sum);
        }
    }

    private void pullFrom(ResourceHandler<ItemResource> handler, StorageNetwork network, Map<Resource, Long> awaited) {
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource res = handler.getResource(slot);
            long want = awaited.getOrDefault(res, 0L);
            if (res.isEmpty() || want <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = handler.extract(slot, res, (int) Math.min(want, Integer.MAX_VALUE), tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insert(res, got, false);
            if (stored < got) {
                // No room in the network: hold the rest in the provider's buffer, or put it back
                int left = (int) (got - stored);
                try (Transaction tx = Transaction.openRoot()) {
                    left -= ResourceHandlerUtil.insertStacking(returns, res, left, tx);
                    if (left > 0) left -= handler.insert(slot, res, left, tx);
                    tx.commit();
                }
                if (left > 0) dropAt(res.toStack(left));
            }
            awaited.merge(res, -(long) got, Long::sum);
        }
    }

    private void dropAt(ItemStack stack) {
        Level level = host.level();
        if (level == null || stack.isEmpty()) return;
        BlockPos p = host.pos();
        net.minecraft.world.Containers.dropItemStack(level, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, stack);
    }

    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
        if (upgrades.getContainerSize() > 0) ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        returns.serialize(output.child("returns"));
        fluidReturns.serialize(output.child("fluid_returns"));
        output.putInt("machine_sides", fedSides);
        output.putBoolean("blocking", blocking);
        output.putBoolean("redstone_pulse", pulse);
        output.putIntArray("pulses_waiting", pulsesWaiting.clone());
        output.putIntArray("pulse_timer", pulseTimer.clone());
        energy.save(output);
        accelerator.save(output);
    }

    public void load(ValueInput input) {
        dev.ironvault.network.StorageNetwork.patternsChanged(host.level(), host.pos());
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        if (upgrades.getContainerSize() > 0) {
            upgrades.getItems().clear();
            ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
            dev.ironvault.item.UpgradeItem.spread(upgrades);
        }
        returns.deserialize(input.childOrEmpty("returns"));
        fluidReturns.deserialize(input.childOrEmpty("fluid_returns"));
        fedSides = input.getIntOr("machine_sides", 0);
        blocking = input.getBooleanOr("blocking", false);
        pulse = input.getBooleanOr("redstone_pulse", false);
        // A pulse that was on when the world saved stays on until it ends, so the block it powers sees it end.
        loadInts(input, "pulses_waiting", pulsesWaiting);
        loadInts(input, "pulse_timer", pulseTimer);
        energy.load(input);
        accelerator.load(input);
    }

    private static void loadInts(ValueInput input, String key, int[] into) {
        java.util.Arrays.fill(into, 0);
        input.getIntArray(key).ifPresent(a -> System.arraycopy(a, 0, into, 0, Math.min(a.length, into.length)));
    }

    /** Where a provider item's contents keep each part: patterns from 0, upgrade cards from 64, the FE Card at 72. */
    private static final int CONTENTS_UPGRADES = 64;
    private static final int CONTENTS_CARD = 72;
    private static final int CONTENTS_ACCELERATORS = 73;

    /** Its settings, for a broken provider's item: Blocking, the redstone pulse and its FE Card's priority (only those not as new). */
    public void saveSettings(net.minecraft.world.level.storage.ValueOutput output) {
        if (blocking) output.putBoolean("blocking", true);
        if (pulse) output.putBoolean("redstone_pulse", true);
        if (energy.priority() != 0) output.putInt("energy_priority", energy.priority());
    }

    public void loadSettings(net.minecraft.world.level.storage.ValueInput input) {
        setBlocking(input.getBooleanOr("blocking", false));
        setRedstonePulse(input.getBooleanOr("redstone_pulse", false));
        energy.setPriority(input.getIntOr("energy_priority", 0));
    }

    public boolean hasContents() {
        return !patterns.isEmpty() || !upgrades.isEmpty() || !energy.card().isEmpty() || !accelerator.cards().isEmpty();
    }

    /**
     * What a broken provider's item keeps: its patterns, upgrade cards and FE Card, at fixed places, so a Pattern Provider's
     * go into an Advanced one made from it as well.
     */
    public net.minecraft.world.item.component.ItemContainerContents contents() {
        List<ItemStack> all = new ArrayList<>(java.util.Collections.nCopies(CONTENTS_ACCELERATORS + dev.ironvault.power.Accelerator.SLOTS, ItemStack.EMPTY));
        for (int i = 0; i < patterns.getContainerSize(); i++) all.set(i, patterns.getItem(i).copy());
        for (int i = 0; i < upgrades.getContainerSize(); i++) all.set(CONTENTS_UPGRADES + i, upgrades.getItem(i).copy());
        all.set(CONTENTS_CARD, energy.card().getItem(0).copy());
        for (int i = 0; i < dev.ironvault.power.Accelerator.SLOTS; i++) all.set(CONTENTS_ACCELERATORS + i, accelerator.cards().getItem(i).copy());
        return net.minecraft.world.item.component.ItemContainerContents.fromItems(all);
    }

    /** Puts a provider item's contents back (when it's placed); returns what didn't fit, for dropping. */
    public List<ItemStack> loadContents(net.minecraft.world.item.component.ItemContainerContents contents) {
        net.minecraft.core.NonNullList<ItemStack> all = net.minecraft.core.NonNullList.withSize(CONTENTS_ACCELERATORS + dev.ironvault.power.Accelerator.SLOTS,
                ItemStack.EMPTY);
        contents.copyInto(all);
        List<ItemStack> left = new ArrayList<>();
        // Cards first: Stack Upgrades open the pattern rows
        for (int i = 0; i < CONTENTS_CARD - CONTENTS_UPGRADES; i++) {
            ItemStack s = all.get(CONTENTS_UPGRADES + i);
            if (s.isEmpty()) continue;
            if (i < upgrades.getContainerSize()) upgrades.setItem(i, s);
            else left.add(s);
        }
        for (int i = 0; i < CONTENTS_UPGRADES; i++) {
            ItemStack s = all.get(i);
            if (s.isEmpty()) continue;
            if (i < patterns.getContainerSize()) patterns.setItem(i, s);
            else left.add(s);
        }
        if (!all.get(CONTENTS_CARD).isEmpty()) energy.card().setItem(0, all.get(CONTENTS_CARD));
        for (int i = 0; i < dev.ironvault.power.Accelerator.SLOTS; i++) {
            ItemStack s = all.get(CONTENTS_ACCELERATORS + i);
            if (!s.isEmpty()) accelerator.cards().setItem(i, s);
        }
        return left;
    }

    /** Items on their way back from a machine, emptied out (dropped when the provider is broken; its patterns stay in it). */
    public List<ItemStack> takeReturns() {
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < returns.size(); i++) {
            ItemResource res = returns.getResource(i);
            int amount = returns.getAmountAsInt(i);
            while (!res.isEmpty() && amount > 0) {
                int n = Math.min(amount, res.getMaxStackSize());
                drops.add(res.toStack(n));
                amount -= n;
            }
            returns.set(i, ItemResource.EMPTY, 0);
        }
        return drops;
    }

    /** Patterns and buffered items, emptied out of the provider (for when it is broken). */
    public List<ItemStack> takeDrops() {
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < patterns.getContainerSize(); i++) {
            ItemStack s = patterns.removeItemNoUpdate(i);
            if (!s.isEmpty()) drops.add(s);
        }
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            ItemStack s = upgrades.removeItemNoUpdate(i);
            if (!s.isEmpty()) drops.add(s);
        }
        for (int i = 0; i < returns.size(); i++) {
            ItemResource res = returns.getResource(i);
            int amount = returns.getAmountAsInt(i);
            while (!res.isEmpty() && amount > 0) {
                int n = Math.min(amount, res.getMaxStackSize());
                drops.add(res.toStack(n));
                amount -= n;
            }
            returns.set(i, ItemResource.EMPTY, 0);
        }
        energy.takeDrops(drops);
        accelerator.takeDrops(drops);
        return drops;
    }
}
