package dev.ironvault.storage;

import dev.ironvault.network.ResourceStorage;
import java.util.Map;
import net.neoforged.neoforge.transfer.resource.Resource;

/** Network view of a disk sitting in a Disk Drive or Vault Chest. */
public abstract class InventoryStorage<R extends Resource> implements ResourceStorage<R> {
    private final ResourceInventory<R> inventory;
    private final long capacity;
    private final int maxTypes;
    private final Runnable onChange;

    protected InventoryStorage(ResourceInventory<R> inventory, long capacity, int maxTypes, Runnable onChange) {
        this.inventory = inventory;
        this.capacity = capacity;
        this.maxTypes = maxTypes;
        this.onChange = onChange;
    }

    /** The disk's contents; two storages with the same contents are the same disk (a creative copy). */
    public ResourceInventory<R> inventory() {
        return inventory;
    }

    @Override
    public void collect(Map<R, Long> out) {
        inventory.contents().forEach((r, a) -> out.merge(r, a, Long::sum));
    }

    @Override
    public long insert(R resource, long amount, boolean simulate) {
        long n = inventory.insert(resource, amount, capacity, maxTypes, simulate);
        if (n > 0 && !simulate) onChange.run();
        return n;
    }

    @Override
    public long extract(R resource, long amount, boolean simulate) {
        long n = inventory.extract(resource, amount, simulate);
        if (n > 0 && !simulate) onChange.run();
        return n;
    }

    @Override
    public boolean contains(R resource) {
        return inventory.contents().containsKey(resource);
    }

    /** Disks fill before linked chests. */
    @Override
    public int priority() {
        return 10;
    }
}
