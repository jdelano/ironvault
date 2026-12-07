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

/** Stores energy for the network it is part of. Accepts FE from any side; only the network draws from it. */
public class PowerCellBlockEntity extends BlockEntity {
    public static final int CAPACITY = 100_000;
    public static final int MAX_INPUT = 1_000;

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, MAX_INPUT, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    public PowerCellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER_CELL.get(), pos, state);
    }

    /** The handler exposed to cables and generators: insert only. */
    public EnergyHandler getEnergyHandler() {
        return energy;
    }

    public int getEnergy() {
        return energy.getAmountAsInt();
    }

    public void setEnergy(int amount) {
        energy.set(Math.max(0, Math.min(CAPACITY, amount)));
    }

    /** Removes up to {@code amount} FE for network upkeep. @return the amount removed. */
    public int drain(int amount) {
        int taken = Math.min(amount, getEnergy());
        if (taken > 0) energy.set(getEnergy() - taken);
        return taken;
    }

    /** Charges the network's upkeep once per tick, even when nobody has a terminal open. */
    public void serverTick() {
        if (level == null) return;
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        if (network != null) network.updatePower();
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
