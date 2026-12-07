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

    /** Storages with a higher priority are filled first. */
    default int priority() {
        return 0;
    }
}
