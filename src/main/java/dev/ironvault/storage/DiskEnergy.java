package dev.ironvault.storage;

import java.util.UUID;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** One FE disk's charge, as an energy handler that takes part in transactions. No rate limit either way. */
public final class DiskEnergy extends SnapshotJournal<Long> implements EnergyHandler {
    private final EnergyDiskSavedData data;
    private final UUID id;
    private long capacity;

    DiskEnergy(EnergyDiskSavedData data, UUID id) {
        this.data = data;
        this.id = id;
    }

    void setCapacity(long capacity) {
        this.capacity = capacity;
    }

    public UUID id() {
        return id;
    }

    @Override
    public long getAmountAsLong() {
        return data.get(id);
    }

    @Override
    public long getCapacityAsLong() {
        return capacity;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        long stored = data.get(id);
        int n = (int) Math.max(0, Math.min(amount, capacity - stored));
        if (n > 0) {
            updateSnapshots(transaction);
            data.put(id, stored + n);
        }
        return n;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        long stored = data.get(id);
        int n = (int) Math.min(amount, stored);
        if (n > 0) {
            updateSnapshots(transaction);
            data.put(id, stored - n);
        }
        return n;
    }

    /** Takes up to {@code amount} outside any transaction (network upkeep). @return what it took. */
    public long drain(long amount) {
        long stored = data.get(id);
        long n = Math.min(amount, stored);
        if (n > 0) {
            data.put(id, stored - n);
            data.changed();
        }
        return n;
    }

    /** Charges it to capacity outside any transaction (a Creative Power Cell). */
    public void fill() {
        if (data.get(id) >= capacity) return;
        data.put(id, capacity);
        data.changed();
    }

    @Override
    protected Long createSnapshot() {
        return data.get(id);
    }

    @Override
    protected void revertToSnapshot(Long snapshot) {
        data.put(id, snapshot);
    }

    @Override
    protected void onRootCommit(Long original) {
        data.changed();
    }
}
