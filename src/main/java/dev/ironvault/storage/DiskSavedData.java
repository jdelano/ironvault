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

/**
 * World-level store for disk contents. Disks themselves only carry an id, which keeps
 * item stacks small no matter how much a disk holds.
 */
public class DiskSavedData extends SavedData {
    public static final Codec<DiskSavedData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, DiskInventory.CODEC)
            .xmap(DiskSavedData::new, d -> d.disks);

    public static final SavedDataType<DiskSavedData> TYPE = new SavedDataType<>(
            Ironvault.id("disks"), DiskSavedData::new, CODEC);

    private final Map<UUID, DiskInventory> disks = new HashMap<>();

    public DiskSavedData() {
    }

    private DiskSavedData(Map<UUID, DiskInventory> loaded) {
        loaded.forEach((id, inv) -> {
            inv.setOnChange(this::setDirty);
            disks.put(id, inv);
        });
    }

    public static DiskSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public @org.jspecify.annotations.Nullable DiskInventory find(UUID id) {
        return disks.get(id);
    }

    /** Forgets an empty disk (used when a disk is taken apart). */
    public void remove(UUID id) {
        if (disks.remove(id) != null) setDirty();
    }

    public DiskInventory getOrCreate(UUID id) {
        return disks.computeIfAbsent(id, k -> {
            DiskInventory inv = new DiskInventory();
            inv.setOnChange(this::setDirty);
            setDirty();
            return inv;
        });
    }
}
