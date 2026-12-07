package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Client to server: the player clicked in a terminal's grid with a fluid container on the cursor,
 * either on a fluid (fill the container from the network) or anywhere (empty it into the network).
 */
public record FluidActionPayload(int containerId, FluidResource resource, int action) implements CustomPacketPayload {
    public static final int FILL = 0;
    public static final int EMPTY = 1;

    public static final Type<FluidActionPayload> TYPE = new Type<>(Ironvault.id("fluid_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FluidActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FluidActionPayload::containerId,
            FluidResource.STREAM_CODEC, FluidActionPayload::resource,
            ByteBufCodecs.VAR_INT, FluidActionPayload::action,
            FluidActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FluidActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof GridMenu menu
                && menu.containerId == payload.containerId()
                && menu.stillValid(player)) {
            menu.handleFluidAction(player, payload.resource(), payload.action());
        }
    }
}
