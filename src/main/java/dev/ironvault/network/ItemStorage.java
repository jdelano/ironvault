package dev.ironvault.network;

import java.util.Map;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * A single source of items inside a network (a storage disk, a linked chest, ...).
 */
public interface ItemStorage {
    /** Adds every stored resource and its amount to {@code out}. */
    void collect(Map<ItemResource, Long> out);

    /** @return how many items were (or would be) accepted. */
    long insert(ItemResource resource, long amount, boolean simulate);

    /** @return how many items were (or would be) removed. */
    long extract(ItemResource resource, long amount, boolean simulate);

    /** @return whether this storage already holds at least one of {@code resource}. */
    boolean contains(ItemResource resource);

    /** Storages with a higher priority are filled first. */
    default int priority() {
        return 0;
    }
}
