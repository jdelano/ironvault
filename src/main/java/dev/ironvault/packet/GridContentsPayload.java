package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * Server to client: what changed in the network an open terminal is attached to. The first update of a terminal
 * ({@code full}) starts from nothing; later ones carry only items and fluids whose amount changed, an amount of 0 meaning
 * it is gone. Items travel as numbered {@link GridUpdate}s: their data only the first time. A large change arrives over
 * several updates of at most about 512 KB. {@code craftables} (items, fluids and chemicals the network's patterns make)
 * comes only when the list changed.
 */
public record GridContentsPayload(int containerId, boolean full, boolean connected, boolean powered, boolean storage,
                                  List<GridUpdate> entries, List<FluidEntry> fluids, List<ChemicalEntry> chemicals,
                                  Optional<List<Resource>> craftables)
        implements CustomPacketPayload {
    public static final Type<GridContentsPayload> TYPE = new Type<>(Ironvault.id("grid_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GridContentsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GridContentsPayload::containerId,
            ByteBufCodecs.BOOL, GridContentsPayload::full,
            ByteBufCodecs.BOOL, GridContentsPayload::connected,
            ByteBufCodecs.BOOL, GridContentsPayload::powered,
            ByteBufCodecs.BOOL, GridContentsPayload::storage,
            GridUpdate.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::entries,
            FluidEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::fluids,
            ChemicalEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), GridContentsPayload::chemicals,
            ByteBufCodecs.optional(dev.ironvault.crafting.Resources.STREAM_CODEC.apply(ByteBufCodecs.list())), GridContentsPayload::craftables,
            GridContentsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GridContentsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof GridMenu menu && menu.containerId == payload.containerId()) {
            menu.applyClientUpdate(payload);
        }
    }
}
