package dev.ironvault.storage;

import dev.ironvault.network.ItemStorage;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Network view of an item storage disk. */
public class DiskStorage extends InventoryStorage<ItemResource> implements ItemStorage {
    public DiskStorage(DiskInventory inventory, DiskTier tier, Runnable onChange) {
        super(inventory, tier.capacity(), tier.maxTypes(), onChange);
    }
}
