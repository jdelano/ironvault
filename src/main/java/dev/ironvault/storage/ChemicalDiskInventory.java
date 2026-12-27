package dev.ironvault.storage;

import com.mojang.serialization.Codec;

/** The contents of one chemical disk, in millibuckets. Lives in {@link ChemicalDiskSavedData}, keyed by the disk's id. */
public class ChemicalDiskInventory extends ResourceInventory<ChemicalResource> {
    public static final Codec<ChemicalDiskInventory> CODEC = codec(ChemicalResource.CODEC, ChemicalDiskInventory::new);
}
