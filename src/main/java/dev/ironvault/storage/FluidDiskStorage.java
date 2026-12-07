package dev.ironvault.storage;

import dev.ironvault.network.FluidStorage;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** Network view of a fluid disk. */
public class FluidDiskStorage extends InventoryStorage<FluidResource> implements FluidStorage {
    public FluidDiskStorage(FluidDiskInventory inventory, DiskTier tier, Runnable onChange) {
        super(inventory, tier.fluidCapacity(), tier.fluidTypes(), onChange);
    }
}
