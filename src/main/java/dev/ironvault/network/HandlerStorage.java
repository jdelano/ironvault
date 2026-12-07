package dev.ironvault.network;

import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Exposes any block's item handler (chests, barrels, modded inventories...) as network storage. */
public class HandlerStorage extends ResourceHandlerStorage<ItemResource> implements ItemStorage {
    public HandlerStorage(Supplier<@Nullable ResourceHandler<ItemResource>> handler, int priority) {
        super(handler, priority);
    }
}
