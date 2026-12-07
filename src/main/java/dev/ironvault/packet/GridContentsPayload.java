package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the full contents of the network an open terminal is attached to. */
public record GridContentsPayload(int containerId, boolean connected, boolean powered, List<GridEntry> entries) implements CustomPacketPayload {
    public static final Type<GridContentsPayload> TYPE = new Type<>(Ironvault.id("grid_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GridContentsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GridContentsPayload::containerId,
            ByteBufCodecs.BOOL, GridContentsPayload::connected,
            ByteBufCodecs.BOOL, GridContentsPayload::powered,
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::entries,
            GridContentsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GridContentsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof GridMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientEntries(payload.connected(), payload.powered(), payload.entries());
        }
    }
}
