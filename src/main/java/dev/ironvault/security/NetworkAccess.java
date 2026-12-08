package dev.ironvault.security;

import dev.ironvault.Config;
import dev.ironvault.Ironvault;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkLink;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Who may use a network. A network with no Network Lock is open to everyone, as before. A locked network
 * may only be used (its windows opened, wireless terminals linked to it, parts added) by the owners of
 * its locks and the players they trust, and only they can build onto it or break it. Server operators
 * may always use everything, and the {@code accessControl} setting turns all of this off.
 *
 * <p>Every network block remembers who placed it. Placing a block is refused if it would join a locked
 * network the player can't use, or would shut someone out of their own blocks: a lock can't be put on (or
 * cabled into) a network holding blocks of a player its owner doesn't trust. A player can always break
 * the blocks they placed.
 */
public final class NetworkAccess {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Ironvault.MODID);
    private static final UUID NOBODY = new UUID(0, 0);
    /** The player who placed a network block (blocks placed before 0.6, or by machines, have none). */
    public static final Supplier<AttachmentType<UUID>> OWNER = ATTACHMENTS.register("owner", () -> AttachmentType.builder(() -> NOBODY)
            .serialize(UUIDUtil.CODEC.fieldOf("owner"), id -> !id.equals(NOBODY)).build());

    private NetworkAccess() {
    }

    public static boolean enabled() {
        return Config.accessControl();
    }

    /** Operators (permission level 2) may use and break everything. */
    public static boolean isAdmin(Player player) {
        return player instanceof ServerPlayer sp && sp.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static @Nullable UUID owner(BlockEntity be) {
        UUID id = be.getData(OWNER);
        return id.equals(NOBODY) ? null : id;
    }

    public static void setOwner(BlockEntity be, @Nullable UUID owner) {
        if (owner == null) be.removeData(OWNER);
        else be.setData(OWNER, owner);
        be.setChanged();
    }

    /** The owners of the network's Network Locks (locks nobody placed don't lock anything). */
    public static Set<UUID> lockOwners(StorageNetwork network) {
        return lockOwners(network.blockEntities(), null);
    }

    private static Set<UUID> lockOwners(List<BlockEntity> entities, @Nullable BlockEntity skip) {
        Set<UUID> owners = new LinkedHashSet<>();
        for (BlockEntity be : entities) {
            if (be == skip || !(be instanceof NetworkLockBlockEntity)) continue;
            UUID owner = owner(be);
            if (owner != null) owners.add(owner);
        }
        return owners;
    }

    /** Whether {@code player} gets through these locks: no locks, or an owner, or trusted by one. */
    public static boolean allowed(MinecraftServer server, UUID player, Set<UUID> lockOwners) {
        if (lockOwners.isEmpty()) return true;
        TrustData trust = TrustData.get(server);
        for (UUID owner : lockOwners) if (trust.trusts(owner, player)) return true;
        return false;
    }

    /** Whether the player may use the network. */
    public static boolean canUse(Player player, @Nullable StorageNetwork network) {
        if (network == null || !enabled() || isAdmin(player) || !(player instanceof ServerPlayer sp)) return true;
        return allowed(sp.level().getServer(), player.getUUID(), lockOwners(network));
    }

    /** "Locked by Steve" (or "by Steve and 2 others"), for players who are turned away. */
    public static Component lockedMessage(MinecraftServer server, Set<UUID> lockOwners) {
        TrustData trust = TrustData.get(server);
        String first = lockOwners.isEmpty() ? "?" : trust.name(server, lockOwners.iterator().next());
        Component msg = lockOwners.size() > 1
                ? Component.translatable("message.ironvault.lock.locked_many", first, lockOwners.size() - 1)
                : Component.translatable("message.ironvault.lock.locked", first);
        return msg.copy().withStyle(ChatFormatting.RED);
    }

    // ------------------------------------------------------------------ events

    /** Remembers players' names for the Network Lock screen. */
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TrustData.get(player.level().getServer()).rememberName(player.getUUID(), player.getGameProfile().name());
        }
    }

    /** Locked networks only open for players who may use them (and only they can add parts or link to them). */
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(level.getBlockState(event.getPos()).getBlock() instanceof NetworkBlock)) return;
        StorageNetwork network = NetworkManager.get(level, event.getPos());
        if (canUse(player, network)) return;
        event.setUseBlock(TriState.FALSE);
        // Ironvault items (parts, facades, wireless links, disks) can't be used on it either; other items still can
        Identifier held = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (event.getItemStack().isEmpty() || held.getNamespace().equals(Ironvault.MODID)) event.setUseItem(TriState.FALSE);
        player.sendOverlayMessage(lockedMessage(level.getServer(), lockOwners(network)));
    }

    /** Whether the player may take this network block apart. */
    public static boolean canBreak(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!enabled() || isAdmin(player)) return true;
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && player.getUUID().equals(owner(be))) return true;
        return canUse(player, NetworkManager.get(level, pos));
    }

    public static void onBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getState().getBlock() instanceof NetworkBlock) || canBreak(player, level, event.getPos())) return;
        event.setCanceled(true);
        event.setNotifyClient(true);
        player.sendOverlayMessage(lockedMessage(level.getServer(), lockOwners(NetworkManager.get(level, event.getPos()))));
    }

    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPosition().orElse(null);
        if (pos == null || !(event.getState().getBlock() instanceof NetworkBlock)) return;
        if (!canBreak(player, level, pos)) event.setCanceled(true);
    }

    /** Records who placed a network block, and refuses placements that break into or shut people out of a locked network. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getPlacedBlock().getBlock() instanceof NetworkBlock)) return;
        BlockPos pos = event.getPos();
        BlockEntity placed = level.getBlockEntity(pos);
        TrustData.get(level.getServer()).rememberName(player.getUUID(), player.getGameProfile().name());
        if (placed != null) setOwner(placed, player.getUUID());
        if (!enabled() || isAdmin(player)) return;
        Component problem = placementProblem(level, pos, player.getUUID());
        if (problem == null) return;
        event.setCanceled(true);
        player.sendOverlayMessage(problem);
        // The block is put back after this returns; map the networks again then
        level.getServer().execute(() -> NetworkManager.invalidate(level));
    }

    /**
     * Why {@code placer} may not have placed the network block at {@code pos} (already there), or null if
     * they may. Looks at each network the block joins as it was before: the placer must be able to use every
     * locked one, and nobody who placed a block in any of them may lose access to it.
     */
    public static @Nullable Component placementProblem(ServerLevel level, BlockPos pos, UUID placer) {
        MinecraftServer server = level.getServer();
        BlockEntity placed = level.getBlockEntity(pos);
        List<List<BlockEntity>> parts = partsJoined(level, pos);
        Set<UUID> after = new LinkedHashSet<>();
        for (List<BlockEntity> part : parts) after.addAll(lockOwners(part, null));
        if (placed instanceof NetworkLockBlockEntity) after.add(placer);
        for (List<BlockEntity> part : parts) {
            Set<UUID> before = lockOwners(part, null);
            if (!allowed(server, placer, before)) return lockedMessage(server, before);
            if (before.equals(after)) continue;
            for (BlockEntity be : part) {
                UUID owner = owner(be);
                if (owner != null && allowed(server, owner, before) && !allowed(server, owner, after)) {
                    return Component.translatable("message.ironvault.lock.would_lock_out", TrustData.get(server).name(server, owner))
                            .withStyle(ChatFormatting.RED);
                }
            }
        }
        return null;
    }

    /**
     * The networks the block at {@code pos} joins, each as it is without that block: the networks of the
     * network blocks next to it and of the blocks it is wirelessly linked to.
     */
    private static List<List<BlockEntity>> partsJoined(ServerLevel level, BlockPos pos) {
        List<Member> seeds = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof NetworkBlock) seeds.add(new Member(level, next.immutable()));
        }
        if (level.getBlockEntity(pos) instanceof NetworkLink link) {
            link.linkedBlocks((otherLevel, other) -> seeds.add(new Member(otherLevel, other.immutable())));
        }
        Map<ServerLevel, Set<BlockPos>> seen = new IdentityHashMap<>();
        seen.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
        List<List<BlockEntity>> parts = new ArrayList<>();
        for (Member seed : seeds) {
            if (!seen.computeIfAbsent(seed.level(), l -> new HashSet<>()).add(seed.pos())) continue;
            parts.add(walk(seed, seen));
        }
        return parts;
    }

    /** The block entities of everything connected to {@code start}, not going through blocks in {@code seen}. */
    private static List<BlockEntity> walk(Member start, Map<ServerLevel, Set<BlockPos>> seen) {
        List<BlockEntity> found = new ArrayList<>();
        ArrayDeque<Member> queue = new ArrayDeque<>();
        queue.add(start);
        int size = 1;
        while (!queue.isEmpty()) {
            Member current = queue.poll();
            ServerLevel here = current.level();
            BlockEntity be = here.getBlockEntity(current.pos());
            if (be != null) found.add(be);
            if (size >= NetworkManager.MAX_NETWORK_SIZE) continue;
            Set<BlockPos> inLevel = seen.get(here);
            for (Direction dir : Direction.values()) {
                BlockPos next = current.pos().relative(dir);
                if (inLevel.contains(next) || !here.isLoaded(next) || !(here.getBlockState(next).getBlock() instanceof NetworkBlock)) continue;
                inLevel.add(next);
                size++;
                queue.add(new Member(here, next));
            }
            if (be instanceof NetworkLink link) {
                List<Member> linked = new ArrayList<>();
                link.linkedBlocks((otherLevel, other) -> linked.add(new Member(otherLevel, other.immutable())));
                for (Member m : linked) {
                    if (seen.computeIfAbsent(m.level(), l -> new HashSet<>()).add(m.pos())) {
                        size++;
                        queue.add(m);
                    }
                }
            }
        }
        return found;
    }

    private record Member(ServerLevel level, BlockPos pos) {
    }
}
