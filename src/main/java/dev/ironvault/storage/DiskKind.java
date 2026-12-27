package dev.ironvault.storage;

import net.minecraft.server.MinecraftServer;

/** What a storage disk holds: items, fluids (millibuckets) or Mekanism chemicals (millibuckets). */
public enum DiskKind {
    ITEM, FLUID, CHEMICAL;

    /** Where disks of this kind keep their contents. */
    public DiskFiles<? extends ResourceInventory<?>> files(MinecraftServer server) {
        return switch (this) {
            case ITEM -> DiskSavedData.get(server);
            case FLUID -> FluidDiskSavedData.get(server);
            case CHEMICAL -> ChemicalDiskSavedData.get(server);
        };
    }

    /** Amounts in millibuckets (fluids and chemicals) rather than items. */
    public boolean bucketed() {
        return this != ITEM;
    }
}
