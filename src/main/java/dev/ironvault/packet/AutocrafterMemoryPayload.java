package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.AutocrafterMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what an Autocrafter screen shows besides its slots: the running job's result, the
 * crafting memory's contents and fill, and which memory disks can't come out right now.
 */
public record AutocrafterMemoryPayload(int containerId, State state) implements CustomPacketPayload {
    /**
     * @param target  what the running job makes (empty when idle), with the job's amount as its count up to a stack
     * @param needed  the crafting memory the running job was planned to need at most
     * @param locked  bit i set: memory disk slot i can't be emptied right now
     */
    public record State(ItemStack target, long used, long capacity, int types, int maxTypes, long needed, int locked,
                        List<GridEntry> contents) {
        public static final State EMPTY = new State(ItemStack.EMPTY, 0, 0, 0, 0, 0, 0, List.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.of((buf, s) -> {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s.target);
            buf.writeVarLong(s.used);
            buf.writeVarLong(s.capacity);
            buf.writeVarInt(s.types);
            buf.writeVarInt(s.maxTypes);
            buf.writeVarLong(s.needed);
            buf.writeVarInt(s.locked);
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(4096)).encode(buf, s.contents);
        }, buf -> new State(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(4096)).decode(buf)));

        @Override
        public boolean equals(Object o) {
            return o instanceof State s && used == s.used && capacity == s.capacity && types == s.types && maxTypes == s.maxTypes
                    && needed == s.needed && locked == s.locked && ItemStack.matches(target, s.target) && contents.equals(s.contents);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(used, capacity, types, maxTypes, needed, locked, contents);
        }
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
