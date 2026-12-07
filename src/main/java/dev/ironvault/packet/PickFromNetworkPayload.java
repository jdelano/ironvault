package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.item.WirelessCards;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: pick block found nothing in the inventory; take the block from the network (Pick Block Card). */
public record PickFromNetworkPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<PickFromNetworkPayload> TYPE = new Type<>(Ironvault.id("pick_from_network"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickFromNetworkPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PickFromNetworkPayload::pos,
            PickFromNetworkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PickFromNetworkPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) WirelessCards.pickFromNetwork(player, payload.pos());
    }
}
