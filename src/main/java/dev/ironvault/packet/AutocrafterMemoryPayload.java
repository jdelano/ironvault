package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.AutocrafterMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import dev.ironvault.crafting.Resources;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * Server to client: what an Autocrafter screen shows besides its slots: the running job's result, the
 * crafting memory's contents and fill, and which memory disks can't come out right now.
 */
public record AutocrafterMemoryPayload(int containerId, State state) implements CustomPacketPayload {
    /**
     * @param target  what the running job makes (empty when idle; while helping, what the job it helps with makes)
     * @param needed  the crafting memory the running job was planned to need at most (items, then fluid in mB)
     * @param locked  bit i set: memory disk slot i can't be emptied right now
     * @param contents items first, then fluids
     * @param helpStep while helping another Autocrafter's job, what the step it works on makes (else empty)
     * @param helpAmount while helping, how many the job it helps with makes
     */
    public record State(Resource target, long used, long capacity, int types, int maxTypes, long needed, int locked,
                        long fluidUsed, long fluidCapacity, int fluidTypes, int fluidMaxTypes, long fluidNeeded,
                        List<ResourceEntry> contents, Resource helpStep, int helpAmount, List<Resource> reserved, long loops) {
        public static final State EMPTY = new State(ItemResource.EMPTY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), ItemResource.EMPTY, 0, List.of(), 0L);

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.of((buf, s) -> {
            Resources.STREAM_CODEC.encode(buf, s.target);
            buf.writeVarLong(s.used);
            buf.writeVarLong(s.capacity);
            buf.writeVarInt(s.types);
            buf.writeVarInt(s.maxTypes);
            buf.writeVarLong(s.needed);
            buf.writeVarInt(s.locked);
            buf.writeVarLong(s.fluidUsed);
            buf.writeVarLong(s.fluidCapacity);
            buf.writeVarInt(s.fluidTypes);
            buf.writeVarInt(s.fluidMaxTypes);
            buf.writeVarLong(s.fluidNeeded);
            ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(4096)).encode(buf, s.contents);
            Resources.STREAM_CODEC.encode(buf, s.helpStep);
            buf.writeVarInt(s.helpAmount);
            Resources.STREAM_CODEC.apply(ByteBufCodecs.list(16)).encode(buf, s.reserved);
            buf.writeLong(s.loops);
        }, buf -> new State(Resources.STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarLong(), ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(4096)).decode(buf),
                Resources.STREAM_CODEC.decode(buf), buf.readVarInt(), Resources.STREAM_CODEC.apply(ByteBufCodecs.list(16)).decode(buf),
                buf.readLong()));
    }

    public static final Type<AutocrafterMemoryPayload> TYPE = new Type<>(Ironvault.id("autocrafter_memory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AutocrafterMemoryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AutocrafterMemoryPayload::containerId,
            State.STREAM_CODEC, AutocrafterMemoryPayload::state,
            AutocrafterMemoryPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AutocrafterMemoryPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof AutocrafterMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientState(payload.state());
        }
    }
}
