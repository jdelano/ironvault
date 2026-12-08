package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.iface.InterfaceMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: new amounts for one of an Advanced Interface's entries. */
public record InterfaceEditPayload(int containerId, int entry, int keep, int min, int limit) implements CustomPacketPayload {
    public static final Type<InterfaceEditPayload> TYPE = new Type<>(Ironvault.id("interface_edit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InterfaceEditPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InterfaceEditPayload::containerId,
            ByteBufCodecs.VAR_INT, InterfaceEditPayload::entry,
            ByteBufCodecs.VAR_INT, InterfaceEditPayload::keep,
            ByteBufCodecs.VAR_INT, InterfaceEditPayload::min,
            ByteBufCodecs.VAR_INT, InterfaceEditPayload::limit,
            InterfaceEditPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InterfaceEditPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof InterfaceMenu menu && menu.stillValid(player)) {
            menu.edit(payload.entry(), payload.keep(), payload.min(), payload.limit());
            menu.sync();
        }
    }
}
