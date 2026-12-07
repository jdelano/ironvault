package dev.ironvault.network;

import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

/** Exposes any block's fluid handler (tanks, cauldrons, modded machines...) as network storage. */
public class FluidHandlerStorage extends ResourceHandlerStorage<FluidResource> implements FluidStorage {
    public FluidHandlerStorage(Supplier<@Nullable ResourceHandler<FluidResource>> handler, int priority) {
        super(handler, priority);
    }
}
