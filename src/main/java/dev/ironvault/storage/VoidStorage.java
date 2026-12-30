package dev.ironvault.storage;

import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.ResourceStorage;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * The overflow of a Disk Drive set to void excess. It sits right after the drive's disks (same priority) and says it
 * holds every listed resource, so listed items come here before other storage does. It fills the drive's disks first
 * and destroys only what they cannot take.
 */
public abstract class VoidStorage<R extends Resource> implements ResourceStorage<R> {
    private final List<? extends ResourceStorage<R>> disks;
    private final Predicate<R> listed;
    private final int priority;

    protected VoidStorage(List<? extends ResourceStorage<R>> disks, Predicate<R> listed, int priority) {
        this.disks = disks;
        this.listed = listed;
        this.priority = priority;
    }

    @Override
    public void collect(Map<R, Long> out) {
    }

    @Override
    public long insert(R resource, long amount, boolean simulate) {
        if (amount <= 0 || !listed.test(resource)) return 0;
        long remaining = amount;
        for (ResourceStorage<R> disk : disks) {
            if (remaining <= 0) break;
            remaining -= disk.insert(resource, remaining, simulate);
        }
        return amount;
    }

    @Override
    public long extract(R resource, long amount, boolean simulate) {
        return 0;
    }

    @Override
    public boolean contains(R resource) {
        return listed.test(resource);
    }

    @Override
    public long amount(R resource) {
        return 0;
    }

    @Override
    public boolean mayPreferUnheld() {
        return true;
    }

    @Override
    public boolean holdsWhatItTakes() {
        return false;
    }

    @Override
    public int priority() {
        return priority;
    }

    public static final class ForItems extends VoidStorage<ItemResource> implements ItemStorage {
        public ForItems(List<? extends ResourceStorage<ItemResource>> disks, Predicate<ItemResource> listed, int priority) {
            super(disks, listed, priority);
        }
    }

    public static final class ForFluids extends VoidStorage<FluidResource> implements FluidStorage {
        public ForFluids(List<? extends ResourceStorage<FluidResource>> disks, Predicate<FluidResource> listed, int priority) {
            super(disks, listed, priority);
        }
    }

    public static final class ForChemicals extends VoidStorage<ChemicalResource> implements dev.ironvault.network.ChemicalStorage {
        public ForChemicals(List<? extends ResourceStorage<ChemicalResource>> disks, Predicate<ChemicalResource> listed, int priority) {
            super(disks, listed, priority);
        }
    }
}
