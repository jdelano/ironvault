package dev.ironvault.storage;

import dev.ironvault.network.ResourceStorage;
import java.util.Map;
import java.util.function.Predicate;
import net.neoforged.neoforge.transfer.resource.Resource;

/** Network view of a disk sitting in a Disk Drive or Vault Chest. */
public abstract class InventoryStorage<R extends Resource> implements ResourceStorage<R> {
    /** Disks fill before linked chests (a Storage Bus defaults to 0). */
    public static final int DEFAULT_PRIORITY = 10;

    private final ResourceInventory<R> inventory;
    private final long capacity;
    private final int maxTypes;
    private final Runnable onChange;
    private Predicate<R> accepts = r -> true;
    private int priority = DEFAULT_PRIORITY;
    private DiskFilter diskFilter = DiskFilter.NONE;

    protected InventoryStorage(ResourceInventory<R> inventory, long capacity, int maxTypes, Runnable onChange) {
        this.inventory = inventory;
        this.capacity = capacity;
        this.maxTypes = maxTypes;
        this.onChange = onChange;
    }

    /** Whether a kind the disk doesn't hold yet could go in, by room alone (filters not checked); no lookups. */
    public boolean roomForNewKind() {
        return inventory.roomForNewKind(capacity, maxTypes);
    }

    /** Whether the disk has its own filter (set in a Disk Workbench) that may prefer some kinds. */
    public boolean hasDiskFilter() {
        return diskFilter != DiskFilter.NONE;
    }

    /** The disk's contents; two storages with the same contents are the same disk (a creative copy). */
    public ResourceInventory<R> inventory() {
        return inventory;
    }

    @Override
    public void collect(Map<R, Long> out) {
        inventory.contents().forEach((r, a) -> out.merge(r, a, Long::sum));
    }

    /** Lets in only what {@code accepts} allows (a Disk Drive's filter) and fills in {@code priority} order. */
    public InventoryStorage<R> configure(Predicate<R> accepts, int priority) {
        this.accepts = accepts;
        this.priority = priority;
        return this;
    }

    /** The disk's own filter (set in a Disk Workbench), on top of the drive's. */
    public InventoryStorage<R> withDiskFilter(DiskFilter filter) {
        this.diskFilter = filter;
        return this;
    }

    @Override
    public long insert(R resource, long amount, boolean simulate) {
        if (!accepts.test(resource) || !diskFilter.accepts(resource)) return 0;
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

    @Override
    public long amount(R resource) {
        Long amount = inventory.contents().get(resource);
        return amount == null ? 0 : amount;
    }

    /** Holds some already, or its own allow list names it (and the drive's filter lets it in). */
    @Override
    public boolean prefers(R resource) {
        return contains(resource) || diskFilter.prefers(resource) && accepts.test(resource);
    }

    @Override
    public int priority() {
        return priority;
    }
}
