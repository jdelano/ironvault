package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import java.util.Map;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** The contents of one fluid disk, in millibuckets. Lives in {@link FluidDiskSavedData}, keyed by the disk's id. */
public class FluidDiskInventory extends ResourceInventory<FluidResource> {
    public static final Codec<FluidDiskInventory> CODEC = codec(FluidResource.CODEC, FluidDiskInventory::new);

    public Map<FluidResource, Long> fluids() {
        return contents();
    }
}
