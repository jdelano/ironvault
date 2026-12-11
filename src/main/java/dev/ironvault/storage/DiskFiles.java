package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import dev.ironvault.Ironvault;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.jspecify.annotations.Nullable;

/**
 * Where disk contents live: one file per disk under {@code data/ironvault/<folder>/<id>.dat}, so an autosave encodes
 * and writes only the disks that changed, whatever the rest of the base holds. Disks themselves only carry an id,
 * which keeps item stacks small however full a disk is.
 *
 * <p>This object is itself the saved data of the old single file ({@code data/ironvault/<folder>.dat}), which held
 * every disk until 0.6.1. Its disks move into their own files the first time the world uses disks, and the old file
 * is then saved empty.
 */
public abstract class DiskFiles<I extends ResourceInventory<?>> extends SavedData {
    private final Map<UUID, I> legacy = new HashMap<>();
    private final Map<UUID, DiskFile<I>> open = new HashMap<>();
    private final String folder;
    private final Supplier<I> factory;
    private final Codec<DiskFile<I>> fileCodec;
    private @Nullable SavedDataStorage storage;

    protected DiskFiles(String folder, Supplier<I> factory, Codec<I> inventoryCodec, Map<UUID, I> legacy) {
        this.folder = folder;
        this.factory = factory;
        this.fileCodec = DiskFile.codec(inventoryCodec);
        this.legacy.putAll(legacy);
    }

    /** The disks still in the old single file (empty once they have moved to their own files). */
    protected Map<UUID, I> legacy() {
        return legacy;
    }

    /** Ties this to the saved data it lives in and moves any disks out of the old single file. */
    protected static <D extends DiskFiles<?>> D attach(D files, SavedDataStorage storage) {
        DiskFiles<?> self = files; // a type variable doesn't see private members
        if (self.storage == null) {
            self.storage = storage;
            self.moveLegacy();
        }
        return files;
    }

    private SavedDataType<DiskFile<I>> type(UUID id) {
        return new SavedDataType<>(Ironvault.id(folder + "/" + id), () -> new DiskFile<>(factory.get()), fileCodec);
    }

    private SavedDataStorage storage() {
        if (storage == null) throw new IllegalStateException("disk files used before being attached to a server");
        return storage;
    }

    private void moveLegacy() {
        if (legacy.isEmpty()) return;
        legacy.forEach((id, inventory) -> {
            // A disk that already has its own file keeps it
            if (storage().get(type(id)) == null) storage().set(type(id), new DiskFile<>(inventory));
        });
        Ironvault.LOGGER.info("Moved {} Iron Vault disks into their own save files", legacy.size());
        legacy.clear();
        setDirty();
    }

    /** The disk's file, or null if the disk has never been used. */
    public @Nullable DiskFile<I> file(UUID id) {
        DiskFile<I> file = open.get(id);
        if (file == null) {
            file = storage().get(type(id));
            if (file != null) open.put(id, file);
        }
        return file;
    }

    /** What is on the disk with this id, or null if it has never been used. */
    public @Nullable I find(UUID id) {
        DiskFile<I> file = file(id);
        return file == null ? null : file.inventory();
    }

    public I getOrCreate(UUID id) {
        DiskFile<I> file = file(id);
        if (file == null) {
            file = storage().computeIfAbsent(type(id));
            file.setDirty();
            open.put(id, file);
        }
        return file.inventory();
    }

    /** Forgets an empty disk (used when a disk is taken apart): its file is left empty. */
    public void remove(UUID id) {
        I inventory = find(id);
        if (inventory != null) inventory.clear();
    }

    /** The codec of the old single file: a map from disk id to contents. */
    protected static <I extends ResourceInventory<?>> Codec<Map<UUID, I>> legacyCodec(Codec<I> inventoryCodec) {
        return Codec.unboundedMap(net.minecraft.core.UUIDUtil.STRING_CODEC, inventoryCodec);
    }
}
