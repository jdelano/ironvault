package dev.ironvault.network;

import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A network block joined to blocks it does not touch (a Wireless Hub and its Clients). When the network
 * is mapped, the blocks it reports count as if a cable ran between them, even in another dimension.
 */
public interface NetworkLink {
    /** Reports every block this one is joined to right now (loaded, in range, linked both ways). */
    void linkedBlocks(BiConsumer<ServerLevel, BlockPos> out);
}
