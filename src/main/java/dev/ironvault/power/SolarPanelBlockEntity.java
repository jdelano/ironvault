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

/** Makes a little FE in daylight under open sky and pushes it into adjacent blocks. */
public class SolarPanelBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4_000;
    public static final int MAX_OUTPUT = 100;

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, 0, MAX_OUTPUT) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_PANEL.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler() {
        return energy;
    }

    /** FE per tick being produced right now. */
    public int currentOutput() {
        if (level == null || !level.isBrightOutside() || !level.canSeeSky(worldPosition.above())) return 0;
        int output = Config.SOLAR_PANEL_OUTPUT.getAsInt();
        return level.isRainingAt(worldPosition.above()) || level.isThundering() ? Math.max(1, output / 2) : output;
    }

    public void serverTick() {
        if (level == null) return;
        int output = currentOutput();
        if (output > 0) energy.set(Math.min(CAPACITY, energy.getAmountAsInt() + output));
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
