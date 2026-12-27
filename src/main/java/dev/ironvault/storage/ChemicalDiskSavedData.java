package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import dev.ironvault.Ironvault;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Chemical disk contents, one file per disk under {@code data/ironvault/chemical_disks/} (see {@link DiskFiles}). */
public class ChemicalDiskSavedData extends DiskFiles<ChemicalDiskInventory> {
    public static final Codec<ChemicalDiskSavedData> CODEC = legacyCodec(ChemicalDiskInventory.CODEC).xmap(ChemicalDiskSavedData::new, ChemicalDiskSavedData::legacy);

    public static final SavedDataType<ChemicalDiskSavedData> TYPE = new SavedDataType<>(Ironvault.id("chemical_disks"), ChemicalDiskSavedData::new, CODEC);

    public ChemicalDiskSavedData() {
        this(Map.of());
    }

    private ChemicalDiskSavedData(Map<UUID, ChemicalDiskInventory> legacy) {
        super("chemical_disks", ChemicalDiskInventory::new, ChemicalDiskInventory.CODEC, legacy);
    }

    public static ChemicalDiskSavedData get(MinecraftServer server) {
        return open(server.getDataStorage());
    }

    public static ChemicalDiskSavedData open(net.minecraft.world.level.storage.SavedDataStorage storage) {
        return attach(storage.computeIfAbsent(TYPE), storage);
    }
}
