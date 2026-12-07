package dev.ironvault.crafting;

import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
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
 */
public class PatternProviderLogic {
    public static final int PATTERN_SLOTS = 9;
    private static final int PULL_INTERVAL = 10;

    /** Where the provider is and which sides it feeds. */
    public interface Host {
        @Nullable Level level();

        BlockPos pos();

        /** Sides with machines it may feed: all six for the block, its own side for the part. */
        Direction[] machineSides();

        void markChanged();
    }

    private final Host host;
    /** Blocking mode: don't feed a machine that still holds inputs of this provider's patterns. */
    private boolean blocking;

    private final SimpleContainer patterns = new SimpleContainer(PATTERN_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return accepts(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            host.markChanged();
        }
    };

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

    public PatternProviderLogic(Host host) {
        this.host = host;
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

    /** The insert-only handler machines hand fluid results back through. */
    public ResourceHandler<FluidResource> fluidHandler() {
        return fluidInsertOnly;
    }

    public List<PatternData> patternList() {
        List<PatternData> list = new ArrayList<>();
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            PatternData data = PatternItem.data(patterns.getItem(i));
            if (data != null && data.processing()) list.add(data);
        }
        return list;
    }

    public boolean hasPattern(PatternData pattern) {
        for (int i = 0; i < PATTERN_SLOTS; i++) {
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
        return false;
    }

    /** Whether there is something on that side to feed: an inventory, a tank or a furnace. */
    private boolean isMachine(Direction dir) {
        Direction face = dir.getOpposite();
        return machine(dir, face) != null || tank(dir, face) != null || furnace(dir) != null;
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
            try (Transaction tx = Transaction.openRoot()) {
                boolean all = true;
                for (Map.Entry<Resource, Long> in : pattern.ingredients().entrySet()) {
                    int amount = (int) Math.min(Integer.MAX_VALUE, in.getValue());
                    int done = in.getKey() instanceof FluidResource fluid ? insertFluid(dir, fluid, amount, tx)
                            : insert(dir, (ItemResource) in.getKey(), amount, tx);
                    if (done < amount) {
                        all = false;
                        break;
                    }
                }
                if (!all) continue;
                tx.commit();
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
        if (level.getGameTime() % PULL_INTERVAL == 0) pullResults(network);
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
            }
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
        returns.serialize(output.child("returns"));
        fluidReturns.serialize(output.child("fluid_returns"));
        output.putInt("machine_sides", fedSides);
        output.putBoolean("blocking", blocking);
    }

    public void load(ValueInput input) {
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        returns.deserialize(input.childOrEmpty("returns"));
        fluidReturns.deserialize(input.childOrEmpty("fluid_returns"));
        fedSides = input.getIntOr("machine_sides", 0);
        blocking = input.getBooleanOr("blocking", false);
    }

    /** Patterns and buffered items, emptied out of the provider (for when it is broken). */
    public List<ItemStack> takeDrops() {
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < patterns.getContainerSize(); i++) {
            ItemStack s = patterns.removeItemNoUpdate(i);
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
        return drops;
    }
}
