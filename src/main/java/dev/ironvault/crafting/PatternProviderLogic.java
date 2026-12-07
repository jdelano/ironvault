package dev.ironvault.crafting;

import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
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

    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] machines = new BlockCapabilityCache[6];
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

    /** The item handler of the machine on one side, or null if there is none (other network blocks don't count). */
    private @Nullable ResourceHandler<ItemResource> machine(Direction dir) {
        if (!(host.level() instanceof ServerLevel level)) return null;
        BlockPos target = host.pos().relative(dir);
        if (!level.isLoaded(target) || level.getBlockState(target).getBlock() instanceof NetworkBlock) return null;
        BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache = machines[dir.ordinal()];
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, target, dir.getOpposite());
            machines[dir.ordinal()] = cache;
        }
        return cache.getCapability();
    }

    /**
     * Pushes one batch of a pattern's inputs into a machine that takes all of them. Machines take turns.
     * Returns false if none had room.
     */
    public boolean push(PatternData pattern) {
        Direction[] sides = host.machineSides();
        for (int i = 0; i < sides.length; i++) {
            int index = (nextSide + i) % sides.length;
            Direction dir = sides[index];
            ResourceHandler<ItemResource> handler = machine(dir);
            if (handler == null) continue;
            try (Transaction tx = Transaction.openRoot()) {
                boolean all = true;
                for (Map.Entry<ItemResource, Integer> in : pattern.inputCounts().entrySet()) {
                    if (ResourceHandlerUtil.insertStacking(handler, in.getKey(), in.getValue(), tx) < in.getValue()) {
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
            return true;
        }
        return false;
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
        if (level.getGameTime() % PULL_INTERVAL == 0) pullResults(network);
    }

    /**
     * Takes outputs that jobs are waiting for out of the machines this provider has fed (where they allow it),
     * never out of other neighbouring inventories.
     */
    private void pullResults(StorageNetwork network) {
        if (fedSides == 0) return;
        Map<ItemResource, Long> awaited = network.awaitedOutputs();
        if (awaited.isEmpty()) return;
        for (Direction dir : host.machineSides()) {
            if ((fedSides & (1 << dir.ordinal())) == 0) continue;
            ResourceHandler<ItemResource> handler = machine(dir);
            if (handler == null) continue;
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
        output.putInt("machine_sides", fedSides);
    }

    public void load(ValueInput input) {
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        returns.deserialize(input.childOrEmpty("returns"));
        fedSides = input.getIntOr("machine_sides", 0);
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
