package dev.ironvault.power;

import dev.ironvault.Config;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/** Makes a steady trickle of FE, day and night, forever, and pushes it into adjacent blocks. */
public class PotatoBatteryBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1_000;
    public static final int MAX_OUTPUT = 100;

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, 0, MAX_OUTPUT) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    public PotatoBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POTATO_BATTERY.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler() {
        return energy;
    }

    /** FE per tick it makes (always). */
    public int output() {
        return Config.SPEC.isLoaded() ? Config.POTATO_BATTERY_OUTPUT.getAsInt() : 2;
    }

    public void serverTick() {
        if (level == null) return;
        energy.set(Math.min(CAPACITY, energy.getAmountAsInt() + output()));
        EnergyUtil.pushToNeighbors(level, worldPosition, energy, MAX_OUTPUT);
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
