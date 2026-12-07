package dev.ironvault.storage;

import dev.ironvault.network.ItemStorage;
import java.util.Map;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Network view of a storage disk sitting in a Disk Drive. */
public class DiskStorage implements ItemStorage {
    private final DiskInventory inventory;
    private final DiskTier tier;
    private final Runnable onChange;

    public DiskStorage(DiskInventory inventory, DiskTier tier, Runnable onChange) {
        this.inventory = inventory;
        this.tier = tier;
        this.onChange = onChange;
    }

    public DiskInventory inventory() {
        return inventory;
    }

    @Override
    public void collect(Map<ItemResource, Long> out) {
        inventory.items().forEach((r, a) -> out.merge(r, a, Long::sum));
    }

    @Override
    public long insert(ItemResource resource, long amount, boolean simulate) {
        long n = inventory.insert(resource, amount, tier.capacity(), tier.maxTypes(), simulate);
        if (n > 0 && !simulate) onChange.run();
        return n;
    }

    @Override
    public long extract(ItemResource resource, long amount, boolean simulate) {
        long n = inventory.extract(resource, amount, simulate);
        if (n > 0 && !simulate) onChange.run();
        return n;
    }

    @Override
    public boolean contains(ItemResource resource) {
        return inventory.items().containsKey(resource);
    }

    /** Disks fill before linked chests. */
    @Override
    public int priority() {
        return 10;
    }
}
