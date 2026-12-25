package dev.ironvault.storage;

import java.util.List;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** A network's FE disks as one handler: FE goes into the first disk with room and comes out of the first that has some. */
public final class EnergyPool implements EnergyHandler {
    public static final EnergyPool EMPTY = new EnergyPool(List.of());

    private final List<DiskEnergy> disks;

    public EnergyPool(List<DiskEnergy> disks) {
        this.disks = disks;
    }

    public List<DiskEnergy> disks() {
        return disks;
    }

    public boolean isEmpty() {
        return disks.isEmpty();
    }

    @Override
    public long getAmountAsLong() {
        long total = 0;
        for (DiskEnergy disk : disks) total += disk.getAmountAsLong();
        return total;
    }

    @Override
    public long getCapacityAsLong() {
        long total = 0;
        for (DiskEnergy disk : disks) total += disk.getCapacityAsLong();
        return total;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int done = 0;
        for (DiskEnergy disk : disks) {
            if (done >= amount) break;
            done += disk.insert(amount - done, transaction);
        }
        return done;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int done = 0;
        for (DiskEnergy disk : disks) {
            if (done >= amount) break;
            done += disk.extract(amount - done, transaction);
        }
        return done;
    }

    /** Takes up to {@code amount} outside any transaction (network upkeep). @return what it took. */
    public long drain(long amount) {
        long done = 0;
        for (DiskEnergy disk : disks) {
            if (done >= amount) break;
            done += disk.drain(amount - done);
        }
        return done;
    }

    /** Charges every disk to capacity (a Creative Power Cell). */
    public void fill() {
        for (DiskEnergy disk : disks) disk.fill();
    }
}
