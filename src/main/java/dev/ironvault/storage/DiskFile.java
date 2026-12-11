package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import net.minecraft.world.level.saveddata.SavedData;

/** One disk's contents, saved in a file of its own so a save writes only the disks that changed. */
public final class DiskFile<I extends ResourceInventory<?>> extends SavedData {
    private final I inventory;

    DiskFile(I inventory) {
        this.inventory = inventory;
        inventory.setOnChange(this::setDirty);
    }

    public I inventory() {
        return inventory;
    }

    /** Saved as {contents: [...]}: a saved-data file needs a compound at its root. */
    public static <I extends ResourceInventory<?>> Codec<DiskFile<I>> codec(Codec<I> inventoryCodec) {
        return inventoryCodec.fieldOf("contents").codec().xmap(DiskFile::new, DiskFile::inventory);
    }
}
