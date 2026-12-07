package dev.ironvault.power;

import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * A cable's energy input: FE pushed into it (by a Solar Panel, a Coal Generator or another mod's machine)
 * charges the Power Cells of the cable's network. Nothing can be drawn out this way.
 */
public final class NetworkEnergyInput implements EnergyHandler {
    private final Level level;
    private final BlockPos pos;

    public NetworkEnergyInput(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    private @Nullable StorageNetwork network() {
        return NetworkManager.get(level, pos);
    }

    @Override
    public long getAmountAsLong() {
        StorageNetwork network = network();
        return network == null ? 0 : network.storedEnergy();
    }

    @Override
    public long getCapacityAsLong() {
        StorageNetwork network = network();
        return network == null ? 0 : network.energyCapacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        StorageNetwork network = network();
        if (network == null || amount == 0) return 0;
        int inserted = 0;
        for (PowerCellBlockEntity cell : network.powerCells()) {
            if (cell.isRemoved()) continue;
            inserted += cell.getEnergyHandler().insert(amount - inserted, transaction);
            if (inserted >= amount) break;
        }
        return inserted;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        return 0;
    }
}
