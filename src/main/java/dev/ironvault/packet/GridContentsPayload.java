package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Server to client: the full contents of the network an open terminal is attached to. */
public record GridContentsPayload(int containerId, boolean connected, boolean powered, boolean storage, List<GridEntry> entries, List<FluidEntry> fluids, List<ItemResource> craftables) implements CustomPacketPayload {
    public static final Type<GridContentsPayload> TYPE = new Type<>(Ironvault.id("grid_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GridContentsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GridContentsPayload::containerId,
            ByteBufCodecs.BOOL, GridContentsPayload::connected,
            ByteBufCodecs.BOOL, GridContentsPayload::powered,
            ByteBufCodecs.BOOL, GridContentsPayload::storage,
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::entries,
            FluidEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::fluids,
            ItemResource.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::craftables,
            GridContentsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GridContentsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof GridMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientEntries(payload.connected(), payload.powered(), payload.storage(), payload.entries(), payload.fluids(), payload.craftables());
        }
    }
}
