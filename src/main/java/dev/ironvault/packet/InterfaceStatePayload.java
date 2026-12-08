package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.iface.InterfaceMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: every entry's amounts, for an open Interface window. */
public record InterfaceStatePayload(int containerId, List<InterfaceMenu.EntryView> entries) implements CustomPacketPayload {
    public static final Type<InterfaceStatePayload> TYPE = new Type<>(Ironvault.id("interface_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InterfaceStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InterfaceStatePayload::containerId,
            InterfaceMenu.EntryView.STREAM_CODEC.apply(ByteBufCodecs.list(InterfaceLogic.MAX_ENTRIES)), InterfaceStatePayload::entries,
            InterfaceStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InterfaceStatePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof InterfaceMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientEntries(payload.entries());
        }
    }
}
