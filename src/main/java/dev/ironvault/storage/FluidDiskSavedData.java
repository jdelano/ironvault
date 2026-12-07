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
 * World-level store for fluid disk contents, separate from item disks. Disks only carry an id, which keeps
 * item stacks small no matter how much a disk holds.
 */
public class FluidDiskSavedData extends SavedData {
    public static final Codec<FluidDiskSavedData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, FluidDiskInventory.CODEC)
            .xmap(FluidDiskSavedData::new, d -> d.disks);

    public static final SavedDataType<FluidDiskSavedData> TYPE = new SavedDataType<>(
            Ironvault.id("fluid_disks"), FluidDiskSavedData::new, CODEC);

    private final Map<UUID, FluidDiskInventory> disks = new HashMap<>();

    public FluidDiskSavedData() {
    }

    private FluidDiskSavedData(Map<UUID, FluidDiskInventory> loaded) {
        loaded.forEach((id, inv) -> {
            inv.setOnChange(this::setDirty);
            disks.put(id, inv);
        });
    }

    public static FluidDiskSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public @org.jspecify.annotations.Nullable FluidDiskInventory find(UUID id) {
        return disks.get(id);
    }

    /** Forgets an empty disk (used when a disk is taken apart). */
    public void remove(UUID id) {
        if (disks.remove(id) != null) setDirty();
    }

    public FluidDiskInventory getOrCreate(UUID id) {
        return disks.computeIfAbsent(id, k -> {
            FluidDiskInventory inv = new FluidDiskInventory();
            inv.setOnChange(this::setDirty);
            setDirty();
            return inv;
        });
    }
}
