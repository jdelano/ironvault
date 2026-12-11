package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import dev.ironvault.Ironvault;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Item disk contents, one file per disk (see {@link DiskFiles}). */
public class DiskSavedData extends DiskFiles<DiskInventory> {
    public static final Codec<DiskSavedData> CODEC = legacyCodec(DiskInventory.CODEC).xmap(DiskSavedData::new, DiskSavedData::legacy);

    /** The old single file, read so its disks can move to their own files. */
    public static final SavedDataType<DiskSavedData> TYPE = new SavedDataType<>(Ironvault.id("disks"), DiskSavedData::new, CODEC);

    public DiskSavedData() {
        this(Map.of());
    }

    private DiskSavedData(Map<UUID, DiskInventory> legacy) {
        super("disks", DiskInventory::new, DiskInventory.CODEC, legacy);
    }

    public static DiskSavedData get(MinecraftServer server) {
        return open(server.getDataStorage());
    }

    /** The disks kept in a saved-data store (the server's; a test may use its own). */
    public static DiskSavedData open(net.minecraft.world.level.storage.SavedDataStorage storage) {
        return attach(storage.computeIfAbsent(TYPE), storage);
    }
}
