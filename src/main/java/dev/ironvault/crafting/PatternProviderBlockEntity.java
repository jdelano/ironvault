package dev.ironvault.crafting;

import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
import org.jspecify.annotations.Nullable;

/**
 * Holds processing patterns. When a crafting job reaches a processing step, the provider pushes one
 * batch of inputs into a machine next to it (all or nothing). Outputs come back into the network
 * however they get there: the machine (or a hopper) can push them into the provider, an Importer can
 * pull them, or the provider takes them out of the machine itself when the machine lets it.
 */
public class PatternProviderBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer {
    public static final int PATTERN_SLOTS = 9;
    private static final int PULL_INTERVAL = 10;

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
            PatternProviderBlockEntity.this.setChanged();
        }
    };

    /** Items pushed into the provider, on their way into the network. */
    private final ItemStacksResourceHandler returns = new ItemStacksResourceHandler(PATTERN_SLOTS) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    };
    /** What other blocks see: they can put items in but not take them out. */
    private final ResourceHandler<ItemResource> insertOnly = new DelegatingResourceHandler<>(returns) {
        @Override
        public int extract(int index, ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return 0;
        }
    };

    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] machines = new BlockCapabilityCache[6];
    private int nextSide;
    /** Sides this provider has pushed inputs into (bit per direction): the only ones it takes outputs back from. */
    private int machineSides;

    public PatternProviderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PATTERN_PROVIDER.get(), pos, state);
    }

    /** Only processing patterns: crafting patterns belong in an Autocrafter. */
    public static boolean accepts(ItemStack stack) {
        PatternData data = PatternItem.data(stack);
        return data != null && data.processing();
    }

    public SimpleContainer getPatterns() {
        return patterns;
    }

    public ResourceHandler<ItemResource> getItemHandler() {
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

    @Override
    public int energyUpkeep() {
        return 1;
    }

    /** The item handler of the machine on one side, or null if there is none (other network blocks don't count). */
    private @Nullable ResourceHandler<ItemResource> machine(Direction dir) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        BlockPos target = worldPosition.relative(dir);
        if (!serverLevel.isLoaded(target) || serverLevel.getBlockState(target).getBlock() instanceof NetworkBlock) return null;
        BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache = machines[dir.ordinal()];
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, serverLevel, target, dir.getOpposite());
            machines[dir.ordinal()] = cache;
        }
        return cache.getCapability();
    }

    /**
     * Pushes one batch of a pattern's inputs into a neighbouring machine that takes all of them.
     * Neighbours take turns. Returns false if no machine had room.
     */
    public boolean push(PatternData pattern) {
        for (int i = 0; i < 6; i++) {
            Direction dir = Direction.from3DDataValue((nextSide + i) % 6);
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
            nextSide = (dir.get3DDataValue() + 1) % 6;
            if ((machineSides & (1 << dir.ordinal())) == 0) {
                machineSides |= 1 << dir.ordinal();
                setChanged();
            }
            return true;
        }
        return false;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        StorageNetwork network = NetworkManager.get(serverLevel, worldPosition);
        if (network == null || !network.isPowered()) return;
        // Pass on whatever was pushed in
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
        if (serverLevel.getGameTime() % PULL_INTERVAL == 0) pullResults(network);
    }

    /**
     * Takes outputs that jobs are waiting for out of the machines this provider has fed (where they allow it),
     * never out of other neighbouring inventories.
     */
    private void pullResults(StorageNetwork network) {
        if (machineSides == 0) return;
        Map<ItemResource, Long> awaited = network.awaitedOutputs();
        if (awaited.isEmpty()) return;
        for (Direction dir : Direction.values()) {
            if ((machineSides & (1 << dir.ordinal())) == 0) continue;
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
                    try (Transaction tx = Transaction.openRoot()) {
                        int back = handler.insert(slot, res, (int) (got - stored), tx);
                        tx.commit();
                        if (back < got - stored) {
                            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5,
                                    res.toStack((int) (got - stored - back)));
                        }
                    }
                }
                awaited.merge(res, -(long) got, Long::sum);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
        returns.serialize(output.child("returns"));
        output.putInt("machine_sides", machineSides);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        returns.deserialize(input.childOrEmpty("returns"));
        machineSides = input.getIntOr("machine_sides", 0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        Containers.dropContents(level, pos, patterns);
        for (int i = 0; i < returns.size(); i++) {
            ItemResource res = returns.getResource(i);
            int amount = returns.getAmountAsInt(i);
            while (!res.isEmpty() && amount > 0) {
                int n = Math.min(amount, res.getMaxStackSize());
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, res.toStack(n));
                amount -= n;
            }
            returns.set(i, ItemResource.EMPTY, 0);
        }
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
        return new PatternProviderMenu(id, inventory, patterns, this);
    }
}
