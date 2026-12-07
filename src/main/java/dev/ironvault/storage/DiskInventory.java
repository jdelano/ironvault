package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import java.util.Map;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The contents of one storage disk. Lives in {@link DiskSavedData}, keyed by the disk's id. */
public class DiskInventory extends ResourceInventory<ItemResource> {
    public static final Codec<DiskInventory> CODEC = codec(ItemResource.CODEC, DiskInventory::new);

    public Map<ItemResource, Long> items() {
        return contents();
    }
}
