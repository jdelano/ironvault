package dev.ironvault.power;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import org.jspecify.annotations.Nullable;

/**
 * A Pattern Provider's or Interface's FE Card slot and power priority. With the card in, the network pushes FE from
 * its FE disks into the machines on the device's sides, as fast as they take it, once a tick: devices with a higher
 * priority first, so when the disks run low the most important machines keep running. Blocks of the network itself
 * never get any (so FE can't go round in a loop).
 */
public final class EnergySupply {
    /** Priorities run from -99 to 99 (they fit under the card in the upgrade panel). */
    public static final int MAX_PRIORITY = 99;
    /** Game tests only: energy handlers standing in for machines, by position (tests can't add blocks that take FE). */
    public static final Map<BlockPos, EnergyHandler> TEST_TARGETS = new HashMap<>();

    private final Supplier<@Nullable Level> level;
    private final Supplier<BlockPos> pos;
    private final Supplier<Direction[]> sides;
    private final Runnable changed;
    private final SimpleContainer card = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return UpgradeItem.is(stack, UpgradeItem.Type.ENERGY);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            changed.run();
        }
    };
    private int priority;
    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<EnergyHandler, @Nullable Direction>[] caches = new BlockCapabilityCache[6];
    /** FE given to machines in the last tick it supplied, for the window. */
    private long lastSupplied;

    public EnergySupply(Supplier<@Nullable Level> level, Supplier<BlockPos> pos, Supplier<Direction[]> sides, Runnable changed) {
        this.level = level;
        this.pos = pos;
        this.sides = sides;
        this.changed = changed;
    }

    public SimpleContainer card() {
        return card;
    }

    /** Whether the FE Card is in, so it supplies power. */
    public boolean active() {
        return UpgradeItem.is(card.getItem(0), UpgradeItem.Type.ENERGY);
    }

    public int priority() {
        return priority;
    }

    public void setPriority(int priority) {
        int clamped = Mth.clamp(priority, -MAX_PRIORITY, MAX_PRIORITY);
        if (clamped == this.priority) return;
        this.priority = clamped;
        changed.run();
    }

    public long lastSupplied() {
        return lastSupplied;
    }

    /**
     * Pushes FE from {@code pool} into the machines on its sides, each taking all it will.
     * @return the FE given out.
     */
    public long supply(EnergyHandler pool) {
        lastSupplied = 0;
        Level at = level.get();
        if (!(at instanceof ServerLevel serverLevel)) return 0;
        BlockPos here = pos.get();
        for (Direction dir : sides.get()) {
            long available = pool.getAmountAsLong();
            if (available <= 0) break;
            EnergyHandler target = target(serverLevel, here, dir);
            if (target == null) continue;
            lastSupplied += EnergyHandlerUtil.move(pool, target, (int) Math.min(Integer.MAX_VALUE, available), null);
        }
        return lastSupplied;
    }

    private @Nullable EnergyHandler target(ServerLevel level, BlockPos here, Direction dir) {
        BlockPos at = here.relative(dir);
        if (!TEST_TARGETS.isEmpty() && TEST_TARGETS.containsKey(at)) return TEST_TARGETS.get(at);
        if (!level.isLoaded(at) || level.getBlockState(at).getBlock() instanceof NetworkBlock) return null;
        BlockCapabilityCache<EnergyHandler, @Nullable Direction> cache = caches[dir.ordinal()];
        if (cache == null || !cache.pos().equals(at)) {
            cache = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, at, dir.getOpposite());
            caches[dir.ordinal()] = cache;
        }
        return cache.getCapability();
    }

    public void save(ValueOutput output) {
        if (!card.getItem(0).isEmpty()) ContainerHelper.saveAllItems(output.child("energy_card"), card.getItems());
        if (priority != 0) output.putInt("energy_priority", priority);
    }

    public void load(ValueInput input) {
        card.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("energy_card"), card.getItems());
        priority = Mth.clamp(input.getIntOr("energy_priority", 0), -MAX_PRIORITY, MAX_PRIORITY);
    }

    /** Takes the card out, for dropping when the device is broken. */
    public void takeDrops(List<ItemStack> out) {
        ItemStack stack = card.removeItemNoUpdate(0);
        if (!stack.isEmpty()) out.add(stack);
    }
}
