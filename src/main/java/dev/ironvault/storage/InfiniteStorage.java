package dev.ironvault.storage;

import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.ResourceStorage;
import java.util.Map;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * An Infinite Disk in a Disk Drive: an endless supply of one resource (cobblestone, water). Taking from it never runs
 * out, and what's put away of that resource goes into it and is gone, so it never fills the other disks.
 *
 * <p>It comes first for its resource whatever the drive's priority: what's put away goes to it before other storage,
 * and what's taken comes from other storage first, so cobblestone stored before the disk went in gets used up.
 */
public abstract class InfiniteStorage<R extends Resource> implements ResourceStorage<R> {
    /** What it says it holds: more than any job asks for, and small enough that adding up many never overflows. */
    public static final long AMOUNT = 1L << 40;
    /** Amounts this big show as "∞": an Infinite Disk's, less what was taken since the network last looked. */
    public static final long SHOWN_ENDLESS = 1L << 39;

    private final R resource;

    protected InfiniteStorage(R resource) {
        this.resource = resource;
    }

    public static boolean endless(long amount) {
        return amount >= SHOWN_ENDLESS;
    }

    @Override
    public void collect(Map<R, Long> out) {
        out.merge(resource, AMOUNT, Long::sum);
    }

    @Override
    public long insert(R resource, long amount, boolean simulate) {
        return amount > 0 && this.resource.equals(resource) ? amount : 0;
    }

    @Override
    public long extract(R resource, long amount, boolean simulate) {
        return amount > 0 && this.resource.equals(resource) ? amount : 0;
    }

    @Override
    public boolean contains(R resource) {
        return this.resource.equals(resource);
    }

    @Override
    public long amount(R resource) {
        return contains(resource) ? AMOUNT : 0;
    }

    @Override
    public boolean holdsWhatItTakes() {
        return false;
    }

    @Override
    public int priority() {
        return Integer.MAX_VALUE;
    }

    public static final class ForItems extends InfiniteStorage<ItemResource> implements ItemStorage {
        public ForItems(ItemResource resource) {
            super(resource);
        }
    }

    public static final class ForFluids extends InfiniteStorage<FluidResource> implements FluidStorage {
        public ForFluids(FluidResource resource) {
            super(resource);
        }
    }
}
