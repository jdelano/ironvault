package dev.ironvault.power;

import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Stores energy for the network it is part of. Accepts FE from any side; only the network draws from it.
 * The same block entity serves the Creative Power Cell, which always reads full and never drains.
 */
public class PowerCellBlockEntity extends BlockEntity {
    public static final int CAPACITY = 100_000;

    /** No limit on how fast it charges: the rate is whatever feeds it (it takes up to its free space at once). */
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, CAPACITY, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    /** What a Creative Power Cell shows to other mods: always full, takes nothing in, gives nothing out. */
    private static final EnergyHandler ALWAYS_FULL = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return CAPACITY;
        }

        @Override
        public long getCapacityAsLong() {
            return CAPACITY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }
    };

    /** Whether this cell's network was running last tick; outlives the network object when it is rebuilt. */
    private boolean networkRunning = true;

    public PowerCellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER_CELL.get(), pos, state);
    }

    /** Whether this is a Creative Power Cell: unlimited energy, never drained. */
    public boolean isCreative() {
        return getBlockState().getBlock() instanceof CreativePowerCellBlock;
    }

    /**
     * What generators and other mods' cables see: insert only (nothing at all for a creative cell). FE this cell
     * can't take goes on to the network (its other cells, then its FE disks).
     */
    private final EnergyHandler overflowing = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return energy.getAmountAsLong();
        }

        @Override
        public long getCapacityAsLong() {
            return energy.getCapacityAsLong();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            int inserted = energy.insert(amount, transaction);
            if (inserted < amount && level != null && !level.isClientSide()) {
                StorageNetwork network = NetworkManager.get(level, worldPosition);
                if (network != null) inserted += network.acceptEnergy(amount - inserted, transaction);
            }
            return inserted;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }
    };

    /** The handler exposed to cables and generators (see {@link #overflowing}). */
    public EnergyHandler getEnergyHandler() {
        return isCreative() ? ALWAYS_FULL : overflowing;
    }

    /** This cell's own store, with no overflow: what the network fills. */
    public EnergyHandler ownHandler() {
        return isCreative() ? ALWAYS_FULL : energy;
    }

    public int getEnergy() {
        return isCreative() ? CAPACITY : energy.getAmountAsInt();
    }

    public void setEnergy(int amount) {
        energy.set(Math.max(0, Math.min(CAPACITY, amount)));
    }

    public boolean networkRunning() {
        return networkRunning;
    }

    public void setNetworkRunning(boolean running) {
        networkRunning = running;
    }

    /** Removes up to {@code amount} FE for network upkeep. @return the amount removed. */
    public int drain(int amount) {
        if (isCreative()) return amount;
        int taken = Math.min(amount, getEnergy());
        if (taken > 0) energy.set(getEnergy() - taken);
        return taken;
    }

    /** Charges the network's upkeep once per tick, even when nobody has a terminal open. */
    public void serverTick() {
        if (level == null) return;
        if (level.getGameTime() % 10 == 0) updateGauge();
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        if (network != null) network.updatePower();
    }

    /** Updates the battery gauge on the block's sides (only when the level actually changes). */
    private void updateGauge() {
        int energy = getEnergy();
        int charge = energy <= 0 ? 0 : Math.max(1, (int) Math.ceil(4.0 * energy / CAPACITY));
        BlockState state = getBlockState();
        if (state.hasProperty(PowerCellBlock.CHARGE) && state.getValue(PowerCellBlock.CHARGE) != charge) {
            level.setBlock(worldPosition, state.setValue(PowerCellBlock.CHARGE, charge), 3);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energy.serialize(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.deserialize(input);
    }
}
