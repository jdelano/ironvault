package dev.ironvault.wireless;

import com.mojang.serialization.Codec;
import dev.ironvault.Config;
import dev.ironvault.Ironvault;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.common.world.chunk.TicketSet;

/**
 * Chunk loading for an Advanced Wireless Hub or Client. While linked, the device keeps its own chunk
 * loaded, then the chunks holding the rest of the network cabled to it (and the machines and storage
 * that network touches), nearest first, up to {@link Config#advancedWirelessChunks()}. Loaded chunks
 * run as if a player stood there, so a remote network and the farms around it keep working.
 *
 * <p>The tickets are saved with the world; the device remembers which chunks it holds, so it can let
 * them go when its network shrinks, it is unlinked, or it is broken.
 */
public final class WirelessChunkLoader {
    public static final TicketController CONTROLLER = new TicketController(Ironvault.id("advanced_wireless"), WirelessChunkLoader::validate);
    /** How often a device looks again at which chunks its network covers. */
    static final int UPDATE_INTERVAL = 100;
    private static final String KEY = "forced_chunks";

    private final LongSet forced = new LongOpenHashSet();
    private boolean dirty = true;

    public static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    /** How many chunks the device keeps loaded. */
    public int count() {
        return forced.size();
    }

    /** "Keeping N chunks loaded", for the hub's screen. */
    public static net.minecraft.network.chat.Component describe(int chunks) {
        return chunks == 1 ? net.minecraft.network.chat.Component.translatable("gui.ironvault.wireless_hub.chunks.one")
                : net.minecraft.network.chat.Component.translatable("gui.ironvault.wireless_hub.chunks", chunks);
    }

    /** Asks for the chunks to be worked out again on the next tick (after a link is made or dropped). */
    void markDirty() {
        dirty = true;
    }

    /**
     * Called every tick: every few seconds (or right after a change), loads the chunks wanted and lets the rest
     * go. Returns whether the set changed, so the device saves it.
     */
    boolean tick(ServerLevel level, BlockPos owner, boolean active) {
        if (!dirty && Math.floorMod(level.getGameTime() + owner.hashCode(), UPDATE_INTERVAL) != 0) return false;
        dirty = false;
        return update(level, owner, active ? wanted(level, owner, Config.advancedWirelessChunks()) : new LongOpenHashSet());
    }

    /** Releases every chunk (the device was broken). */
    void release(ServerLevel level, BlockPos owner) {
        update(level, owner, new LongOpenHashSet());
    }

    private boolean update(ServerLevel level, BlockPos owner, LongSet wanted) {
        if (wanted.equals(forced)) return false;
        for (long chunk : forced.toLongArray()) {
            if (!wanted.contains(chunk)) CONTROLLER.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
        }
        for (long chunk : wanted) {
            if (!forced.contains(chunk)) CONTROLLER.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, false);
        }
        forced.clear();
        forced.addAll(wanted);
        return true;
    }

    /**
     * The chunks a device at {@code origin} keeps loaded: its own, then those of every block cabled to it
     * (not following other wireless links) and of the block entities those blocks touch, nearest first.
     * Only loaded chunks can be looked at; the chunks already held are loaded, so the set stays steady.
     */
    static LongSet wanted(ServerLevel level, BlockPos origin, int limit) {
        LongSet chunks = new LongOpenHashSet();
        if (limit <= 0) return chunks;
        chunks.add(ChunkPos.pack(origin));
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && seen.size() < NetworkManager.MAX_NETWORK_SIZE) {
            BlockPos pos = queue.poll();
            chunks.add(ChunkPos.pack(pos));
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (seen.contains(next) || !level.isLoaded(next)) continue;
                if (level.getBlockState(next).getBlock() instanceof NetworkBlock) {
                    seen.add(next);
                    queue.add(next);
                } else if (level.getBlockEntity(next) != null) {
                    chunks.add(ChunkPos.pack(next));
                }
            }
        }
        if (chunks.size() <= limit) return chunks;
        ChunkPos home = ChunkPos.containing(origin);
        LongList sorted = new LongArrayList(chunks);
        sorted.sort((a, b) -> {
            int byDistance = Integer.compare(home.distanceSquared(a), home.distanceSquared(b));
            return byDistance != 0 ? byDistance : Long.compare(a, b);
        });
        return new LongOpenHashSet(sorted.subList(0, limit));
    }

    void save(ValueOutput output) {
        if (!forced.isEmpty()) output.store(KEY, Codec.LONG.listOf(), List.copyOf(forced));
    }

    void load(ValueInput input) {
        forced.clear();
        input.read(KEY, Codec.LONG.listOf()).ifPresent(forced::addAll);
        dirty = true;
    }

    boolean holds(long chunk) {
        return forced.contains(chunk);
    }

    /**
     * When a world loads: drops tickets whose owner is no longer an Advanced Wireless Hub or Client, or
     * that the device no longer remembers holding (it was broken or replaced while not loaded normally).
     */
    private static void validate(ServerLevel level, TicketHelper tickets) {
        for (Map.Entry<BlockPos, TicketSet> entry : tickets.getBlockTickets().entrySet()) {
            BlockPos owner = entry.getKey();
            WirelessChunkLoader loader = switch (level.getBlockEntity(owner)) {
                case WirelessHubBlockEntity hub when hub.isAdvanced() -> hub.chunkLoader();
                case WirelessClientBlockEntity client when client.isAdvanced() -> client.chunkLoader();
                case null, default -> null;
            };
            if (loader == null) {
                tickets.removeAllTickets(owner);
                continue;
            }
            for (long chunk : entry.getValue().normal().toLongArray()) {
                if (!loader.holds(chunk)) tickets.removeTicket(owner, chunk, false);
            }
            for (long chunk : entry.getValue().naturalSpawning().toLongArray()) {
                tickets.removeTicket(owner, chunk, true);
            }
        }
    }
}
