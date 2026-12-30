package dev.ironvault.network;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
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

        // Members by level: a Wireless Hub and its Clients join blocks in other places, even other dimensions.
        Map<ServerLevel, Set<BlockPos>> members = new IdentityHashMap<>();
        // Network blocks across a Ferrite Bead: not members, but the network shares power with theirs
        List<StorageNetwork.Link> beadLinks = new ArrayList<>();
        ArrayDeque<Member> queue = new ArrayDeque<>();
        int[] size = {1};
        BlockPos start = pos.immutable();
        members.computeIfAbsent(serverLevel, l -> new HashSet<>()).add(start);
        queue.add(new Member(serverLevel, start));
        while (!queue.isEmpty() && size[0] < MAX_NETWORK_SIZE) {
            Member current = queue.poll();
            ServerLevel here = current.level();
            Set<BlockPos> inLevel = members.get(here);
            for (Direction dir : Direction.values()) {
                BlockPos next = current.pos().relative(dir);
                if (inLevel.contains(next) || !here.isLoaded(next)) continue;
                if (NetworkBlock.joined(here, current.pos(), dir)) {
                    inLevel.add(next);
                    size[0]++;
                    queue.add(new Member(here, next));
                } else if (here.getBlockState(next).getBlock() instanceof NetworkBlock && dev.ironvault.bus.CableBusBlock.beadBetween(here, current.pos(), dir)) {
                    beadLinks.add(new StorageNetwork.Link(here, next.immutable()));
                }
            }
            if (here.getBlockEntity(current.pos()) instanceof NetworkLink link) {
                link.linkedBlocks((otherLevel, other) -> {
                    if (size[0] >= MAX_NETWORK_SIZE) return;
                    if (members.computeIfAbsent(otherLevel, l -> new HashSet<>()).add(other.immutable())) {
                        size[0]++;
                        queue.add(new Member(otherLevel, other.immutable()));
                    }
                });
            }
        }
        StorageNetwork network = new StorageNetwork(serverLevel, members, beadLinks);
        members.forEach((memberLevel, positions) -> {
            Map<BlockPos, StorageNetwork> cache = memberLevel == level ? byPos : CACHE.computeIfAbsent(memberLevel, l -> new HashMap<>());
            for (BlockPos member : positions) {
                StorageNetwork old = cache.put(member, network);
                if (old != null && old != network) old.invalidate();
            }
        });
        return network;
    }

    private record Member(ServerLevel level, BlockPos pos) {
    }

    /** The network at {@code pos} if one is built and still current, without building one. */
    public static @Nullable StorageNetwork cached(Level level, BlockPos pos) {
        Map<BlockPos, StorageNetwork> byPos = CACHE.get(level);
        StorageNetwork network = byPos == null ? null : byPos.get(pos);
        return network != null && network.isValid() ? network : null;
    }

    /**
     * Called whenever a network block is placed or removed, or a wireless link changes. Networks reaching
     * into this level from another (through a Wireless Hub) are cached here too, so they are cleared as well.
     */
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
