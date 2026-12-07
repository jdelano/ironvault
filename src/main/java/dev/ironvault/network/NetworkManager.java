package dev.ironvault.network;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Finds and caches networks. Any change to a network block clears the cache for that
 * level; networks are then rebuilt lazily the next time something asks for them.
 */
public final class NetworkManager {
    /** Safety cap on how many blocks one network can span. */
    public static final int MAX_NETWORK_SIZE = 8192;

    private static final Map<Level, Map<BlockPos, StorageNetwork>> CACHE = new IdentityHashMap<>();

    private NetworkManager() {
    }

    public static @Nullable StorageNetwork get(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        Map<BlockPos, StorageNetwork> byPos = CACHE.computeIfAbsent(level, l -> new HashMap<>());
        StorageNetwork cached = byPos.get(pos);
        if (cached != null && cached.isValid()) return cached;
        if (!level.isLoaded(pos) || !(level.getBlockState(pos).getBlock() instanceof NetworkBlock)) return null;

        Set<BlockPos> members = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = pos.immutable();
        queue.add(start);
        members.add(start);
        while (!queue.isEmpty() && members.size() < MAX_NETWORK_SIZE) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (members.contains(next) || !level.isLoaded(next)) continue;
                if (level.getBlockState(next).getBlock() instanceof NetworkBlock) {
                    members.add(next);
                    queue.add(next);
                }
            }
        }
        StorageNetwork network = new StorageNetwork(serverLevel, members);
        for (BlockPos member : members) {
            StorageNetwork old = byPos.put(member, network);
            if (old != null && old != network) old.invalidate();
        }
        return network;
    }

    /** Called whenever a network block is placed or removed. */
    public static void invalidate(Level level) {
        if (level.isClientSide()) return;
        Map<BlockPos, StorageNetwork> byPos = CACHE.remove(level);
        if (byPos != null) byPos.values().forEach(StorageNetwork::invalidate);
    }

    public static void clearAll() {
        CACHE.values().forEach(m -> m.values().forEach(StorageNetwork::invalidate));
        CACHE.clear();
    }
}
