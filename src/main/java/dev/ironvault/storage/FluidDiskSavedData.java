package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import dev.ironvault.Ironvault;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Fluid disk contents, one file per disk (see {@link DiskFiles}), apart from item disks. */
public class FluidDiskSavedData extends DiskFiles<FluidDiskInventory> {
    public static final Codec<FluidDiskSavedData> CODEC = legacyCodec(FluidDiskInventory.CODEC).xmap(FluidDiskSavedData::new, FluidDiskSavedData::legacy);

    /** The old single file, read so its disks can move to their own files. */
    public static final SavedDataType<FluidDiskSavedData> TYPE = new SavedDataType<>(Ironvault.id("fluid_disks"), FluidDiskSavedData::new, CODEC);

    public FluidDiskSavedData() {
        this(Map.of());
    }

    private FluidDiskSavedData(Map<UUID, FluidDiskInventory> legacy) {
        super("fluid_disks", FluidDiskInventory::new, FluidDiskInventory.CODEC, legacy);
    }

    public static FluidDiskSavedData get(MinecraftServer server) {
        return open(server.getDataStorage());
    }

    /** The disks kept in a saved-data store (the server's; a test may use its own). */
    public static FluidDiskSavedData open(net.minecraft.world.level.storage.SavedDataStorage storage) {
        return attach(storage.computeIfAbsent(TYPE), storage);
    }
}
