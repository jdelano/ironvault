package dev.ironvault.network;

import java.util.Map;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * A single source of one kind of resource inside a network: items ({@link ItemStorage}) or fluids
 * ({@link FluidStorage}). Fluid amounts are in millibuckets.
 */
public interface ResourceStorage<R extends Resource> {
    /** Adds every stored resource and its amount to {@code out}. */
    void collect(Map<R, Long> out);

    /** @return how much was (or would be) accepted. */
    long insert(R resource, long amount, boolean simulate);

    /** @return how much was (or would be) removed. */
    long extract(R resource, long amount, boolean simulate);

    /** @return whether this storage already holds some of {@code resource}. */
    boolean contains(R resource);

    /** How much of {@code resource} this storage holds (what {@link #collect} would add for it). */
    default long amount(R resource) {
        if (!contains(resource)) return 0;
        Map<R, Long> tmp = new java.util.HashMap<>();
        collect(tmp);
        return tmp.getOrDefault(resource, 0L);
    }

    /**
     * Whether {@code resource} belongs here first: storages that prefer it are filled before the rest, whatever their
     * priority. By default, those already holding some; a disk whose own filter allows it also counts.
     */
    default boolean prefers(R resource) {
        return contains(resource);
    }

    /**
     * Whether {@link #prefers} can be true for a resource this storage holds none of (a void that takes listed overflow, a
     * cell partitioned to some items, an Autocrafter's input wanting its ingredients). The network asks such storages
     * about every resource it puts away; others only about what they hold.
     */
    default boolean mayPreferUnheld() {
        return false;
    }

    /**
     * Whether what this storage accepts stays in it: false for a void, or for something that passes items on. The
     * network's index counts what goes into such a storage only when it next looks.
     */
    default boolean holdsWhatItTakes() {
        return true;
    }

    /** Storages with a higher priority are filled first. */
    default int priority() {
        return 0;
    }
}
