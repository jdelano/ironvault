package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import dev.ironvault.Ironvault;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

/**
 * The FE held on every FE disk in the world, by disk id, in one file. A disk only carries its id, so its charge stays
 * with it whichever drive it goes in. {@link DiskEnergy} is the handler the network moves FE through.
 */
public class EnergyDiskSavedData extends SavedData {
    private static final Codec<EnergyDiskSavedData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG)
            .xmap(EnergyDiskSavedData::new, d -> Map.copyOf(d.energy));

    public static final SavedDataType<EnergyDiskSavedData> TYPE = new SavedDataType<>(Ironvault.id("energy_disks"), EnergyDiskSavedData::new, CODEC);

    private final Map<UUID, Long> energy = new HashMap<>();
    /** One handler per disk, so every transaction that touches a disk sees the same journal. */
    private final Map<UUID, DiskEnergy> handlers = new HashMap<>();

    public EnergyDiskSavedData() {
    }

    private EnergyDiskSavedData(Map<UUID, Long> saved) {
        saved.forEach((id, fe) -> {
            if (fe > 0) energy.put(id, fe);
        });
    }

    public static EnergyDiskSavedData get(MinecraftServer server) {
        return open(server.getDataStorage());
    }

    public static EnergyDiskSavedData open(SavedDataStorage storage) {
        return storage.computeIfAbsent(TYPE);
    }

    /** FE on the disk with this id (0 for a disk never charged). */
    public long get(UUID id) {
        return energy.getOrDefault(id, 0L);
    }

    void put(UUID id, long fe) {
        if (fe <= 0) energy.remove(id);
        else energy.put(id, fe);
    }

    /** Sets a disk's charge outright (commands and tests). */
    public void set(UUID id, long fe) {
        put(id, fe);
        setDirty();
    }

    public void remove(UUID id) {
        energy.remove(id);
        handlers.remove(id);
        setDirty();
    }

    /** The handler for a disk holding at most {@code capacity} FE. */
    public DiskEnergy handler(UUID id, long capacity) {
        DiskEnergy handler = handlers.computeIfAbsent(id, i -> new DiskEnergy(this, i));
        handler.setCapacity(capacity);
        return handler;
    }

    void changed() {
        setDirty();
    }
}
