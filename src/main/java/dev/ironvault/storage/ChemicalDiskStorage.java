package dev.ironvault.storage;

import dev.ironvault.network.ChemicalStorage;

/** Network view of a chemical disk: it holds as much as a fluid disk of its tier. */
public class ChemicalDiskStorage extends InventoryStorage<ChemicalResource> implements ChemicalStorage {
    public ChemicalDiskStorage(ChemicalDiskInventory inventory, DiskTier tier, Runnable onChange) {
        super(inventory, tier.fluidCapacity(), tier.fluidTypes(), onChange);
    }
}
