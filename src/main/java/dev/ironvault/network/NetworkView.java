package dev.ironvault.network;

import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.PartType;
import dev.ironvault.wireless.WirelessClientBlockEntity;
import dev.ironvault.wireless.WirelessHubBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What the Network Visualizer draws: a network's cables (with the sides each one joins), devices, cable parts and Ferrite
 * Beads near the player, its Wireless Hubs' ranges and its wireless links, and counts for the whole network. Built on
 * the server, sent to the player holding the visualizer.
 */
public record NetworkView(BlockPos target, List<Cable> cables, List<Device> devices, List<Mark> parts, List<Link> links,
                          List<Ring> rings, int blocks, int deviceCount, int cableCount, int partCount, int outside) {
    /** How far from the player blocks are drawn. */
    public static final int RADIUS = 64;
    /** Most cables, devices or parts sent (each). */
    public static final int MAX = 6000;
    public static final int MAX_LINKS = 256;

    // What a device or part is, for its colour
    public static final byte STORAGE = 0, CRAFTING = 1, TERMINAL = 2, INTERFACE = 3, POWER = 4, WIRELESS = 5, IO = 6, OTHER = 7, BEAD = 8;
    // A wireless link's state
    public static final byte CONNECTED = 0, WAITING = 1, OUT_OF_RANGE = 2, UNLOADED = 3;

    public static final NetworkView EMPTY = new NetworkView(BlockPos.ZERO, List.of(), List.of(), List.of(), List.of(), List.of(), 0, 0, 0, 0, 0);

    /** A cable block and the sides it joins to the network ({@link Direction#get3DDataValue} bits). */
    public record Cable(BlockPos pos, byte joins) {
    }

    public record Device(BlockPos pos, byte kind) {
    }

    /** A part or bead on side {@code face} of the cable block at {@code pos}. */
    public record Mark(BlockPos pos, byte face, byte kind) {
    }

    /**
     * A Wireless Hub ({@code hub}) and a Client ({@code client}). One of them is in the player's dimension; {@code elsewhere}
     * names where the other is when it isn't ("" when both are here). {@code range} is how far the hub reaches (0 when
     * it isn't loaded, or reaches any distance).
     */
    public record Link(BlockPos hub, BlockPos client, byte state, boolean hubHere, String elsewhere, int range) {
    }

    /** A basic Wireless Hub's reach, for terminals and clients. */
    public record Ring(BlockPos hub, int range) {
    }

    public boolean isEmpty() {
        return blocks == 0;
    }

    /** Maps {@code network} for a player at {@code center} in {@code level}. */
    public static NetworkView build(StorageNetwork network, BlockPos target, ServerLevel level, Vec3 center) {
        List<Cable> cables = new ArrayList<>();
        List<Device> devices = new ArrayList<>();
        List<Mark> parts = new ArrayList<>();
        List<Link> links = new ArrayList<>();
        List<Ring> rings = new ArrayList<>();
        Set<String> seenLinks = new HashSet<>();
        int[] n = new int[5]; // blocks, devices, cables, parts, outside
        double r2 = (double) RADIUS * RADIUS;
        network.forEachMember((at, pos) -> {
            n[0]++;
            boolean near = at == level && pos.distToCenterSqr(center) <= r2;
            if (!at.isLoaded(pos)) {
                if (near) n[4]++;
                return;
            }
            BlockEntity be = at.getBlockEntity(pos);
            if (be instanceof CableBusBlockEntity bus) {
                if (bus.hasCore()) n[2]++;
                n[3] += bus.parts().size();
                if (near && cables.size() < MAX) {
                    int joins = 0;
                    for (Direction dir : Direction.values()) {
                        if (NetworkBlock.joined(at, pos, dir) && network.contains(at, pos.relative(dir))) joins |= 1 << dir.get3DDataValue();
                    }
                    if (bus.hasCore()) cables.add(new Cable(pos.immutable(), (byte) joins));
                    for (Map.Entry<Direction, Part> e : bus.parts().entrySet()) {
                        if (parts.size() < MAX) parts.add(new Mark(pos.immutable(), (byte) e.getKey().get3DDataValue(), kind(e.getValue().type())));
                    }
                } else if (!near) {
                    n[4]++;
                }
            } else {
                n[1]++;
                if (near && devices.size() < MAX) devices.add(new Device(pos.immutable(), kind(at.getBlockState(pos).getBlock())));
                else if (!near) n[4]++;
            }
            if (be instanceof WirelessHubBlockEntity hub) {
                if (near && !hub.isAdvanced()) rings.add(new Ring(pos.immutable(), hub.range()));
                GlobalPos self = GlobalPos.of(at.dimension(), pos.immutable());
                for (GlobalPos client : hub.clients()) link(level, self, client, links, seenLinks);
            }
            if (be instanceof WirelessClientBlockEntity client && client.hub() != null) {
                link(level, client.hub(), GlobalPos.of(at.dimension(), pos.immutable()), links, seenLinks);
            }
        });
        return new NetworkView(target.immutable(), cables, devices, parts, links, rings, n[0], n[1], n[2], n[3], n[4]);
    }

    /** Adds the link between a hub and a client once, if either end is in the player's dimension. */
    private static void link(ServerLevel level, GlobalPos hub, GlobalPos client, List<Link> links, Set<String> seen) {
        if (links.size() >= MAX_LINKS || !seen.add(hub + "|" + client)) return;
        boolean hubHere = hub.dimension().equals(level.dimension());
        boolean clientHere = client.dimension().equals(level.dimension());
        if (!hubHere && !clientHere) return;
        GlobalPos other = hubHere ? client : hub;
        String elsewhere = hubHere && clientHere ? ""
                : other.dimension().identifier() + " " + other.pos().getX() + ", " + other.pos().getY() + ", " + other.pos().getZ();
        ServerLevel hubLevel = level.getServer().getLevel(hub.dimension());
        int range = hubLevel != null && hubLevel.isLoaded(hub.pos()) && hubLevel.getBlockEntity(hub.pos()) instanceof WirelessHubBlockEntity h
                && !h.isAdvanced() ? h.range() : 0;
        links.add(new Link(hub.pos(), client.pos(), state(level, hub, client), hubHere, elsewhere, range));
    }

    /** Whether the client is joined to the hub, waiting for one of its places, out of its reach, or not loaded. */
    private static byte state(ServerLevel any, GlobalPos hubAt, GlobalPos clientAt) {
        ServerLevel hubLevel = any.getServer().getLevel(hubAt.dimension());
        ServerLevel clientLevel = any.getServer().getLevel(clientAt.dimension());
        if (hubLevel == null || clientLevel == null || !hubLevel.isLoaded(hubAt.pos()) || !clientLevel.isLoaded(clientAt.pos())) return UNLOADED;
        if (!(hubLevel.getBlockEntity(hubAt.pos()) instanceof WirelessHubBlockEntity hub)
                || !(clientLevel.getBlockEntity(clientAt.pos()) instanceof WirelessClientBlockEntity client)) return OUT_OF_RANGE;
        if (!hubAt.equals(client.hub()) || !hub.lists(clientAt)) return OUT_OF_RANGE;
        if (!hub.admits(clientAt)) return WAITING;
        return hub.reaches(client) ? CONNECTED : OUT_OF_RANGE;
    }

    /** What a device is, by its block. */
    public static byte kind(Block block) {
        String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (id.contains("wireless") || id.contains("antenna")) return WIRELESS;
        if (id.contains("terminal")) return TERMINAL;
        if (id.contains("drive") || id.contains("vault_chest") || id.contains("workbench")) return STORAGE;
        if (id.contains("autocrafter") || id.contains("pattern_provider") || id.contains("job_requester")) return CRAFTING;
        if (id.contains("interface")) return INTERFACE;
        if (id.contains("power_cell") || id.contains("generator") || id.contains("solar") || id.contains("battery")) return POWER;
        return OTHER;
    }

    /** What a cable part is. */
    public static byte kind(PartType type) {
        return switch (type) {
            case STORAGE_BUS, CHEST_LINK -> STORAGE;
            case IMPORTER, EXPORTER, BLOCK_BREAKER, BLOCK_PLACER, VACUUM -> IO;
            case TERMINAL, CRAFTING_TERMINAL, PATTERN_TERMINAL, CRAFTING_STATUS_TERMINAL, PATTERN_ACCESS_TERMINAL, UNIVERSAL_TERMINAL -> TERMINAL;
            case PATTERN_PROVIDER, ADVANCED_PATTERN_PROVIDER -> CRAFTING;
            case INTERFACE, ADVANCED_INTERFACE -> INTERFACE;
            case FERRITE_BEAD -> BEAD;
            default -> OTHER;
        };
    }

    // ------------------------------------------------------------------ network

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkView> STREAM_CODEC = StreamCodec.of((buf, v) -> v.write(buf), NetworkView::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(target);
        buf.writeVarInt(cables.size());
        for (Cable c : cables) {
            buf.writeBlockPos(c.pos());
            buf.writeByte(c.joins());
        }
        buf.writeVarInt(devices.size());
        for (Device d : devices) {
            buf.writeBlockPos(d.pos());
            buf.writeByte(d.kind());
        }
        buf.writeVarInt(parts.size());
        for (Mark m : parts) {
            buf.writeBlockPos(m.pos());
            buf.writeByte(m.face());
            buf.writeByte(m.kind());
        }
        buf.writeVarInt(links.size());
        for (Link l : links) {
            buf.writeBlockPos(l.hub());
            buf.writeBlockPos(l.client());
            buf.writeByte(l.state());
            buf.writeBoolean(l.hubHere());
            buf.writeUtf(l.elsewhere(), 128);
            buf.writeVarInt(l.range());
        }
        buf.writeVarInt(rings.size());
        for (Ring r : rings) {
            buf.writeBlockPos(r.hub());
            buf.writeVarInt(r.range());
        }
        buf.writeVarInt(blocks);
        buf.writeVarInt(deviceCount);
        buf.writeVarInt(cableCount);
        buf.writeVarInt(partCount);
        buf.writeVarInt(outside);
    }

    private static NetworkView read(FriendlyByteBuf buf) {
        BlockPos target = buf.readBlockPos();
        List<Cable> cables = new ArrayList<>();
        for (int i = Math.min(buf.readVarInt(), MAX); i > 0; i--) cables.add(new Cable(buf.readBlockPos(), buf.readByte()));
        List<Device> devices = new ArrayList<>();
        for (int i = Math.min(buf.readVarInt(), MAX); i > 0; i--) devices.add(new Device(buf.readBlockPos(), buf.readByte()));
        List<Mark> parts = new ArrayList<>();
        for (int i = Math.min(buf.readVarInt(), MAX); i > 0; i--) parts.add(new Mark(buf.readBlockPos(), buf.readByte(), buf.readByte()));
        List<Link> links = new ArrayList<>();
        for (int i = Math.min(buf.readVarInt(), MAX_LINKS); i > 0; i--) {
            links.add(new Link(buf.readBlockPos(), buf.readBlockPos(), buf.readByte(), buf.readBoolean(), buf.readUtf(128), buf.readVarInt()));
        }
        List<Ring> rings = new ArrayList<>();
        for (int i = Math.min(buf.readVarInt(), MAX_LINKS); i > 0; i--) rings.add(new Ring(buf.readBlockPos(), buf.readVarInt()));
        return new NetworkView(target, cables, devices, parts, links, rings, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt());
    }
}
