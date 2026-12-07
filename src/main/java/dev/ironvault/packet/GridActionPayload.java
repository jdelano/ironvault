package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Client to server: the player clicked in a terminal's item grid. */
public record GridActionPayload(int containerId, ItemResource resource, int action) implements CustomPacketPayload {
    public static final int PICKUP_STACK = 0;
    public static final int PICKUP_HALF = 1;
    public static final int MOVE_TO_INVENTORY = 2;
    public static final int INSERT_CARRIED = 3;
    public static final int INSERT_ONE = 4;
    public static final int CLEAR_CRAFTING_GRID = 5;

    public static final Type<GridActionPayload> TYPE = new Type<>(Ironvault.id("grid_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GridActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GridActionPayload::containerId,
            ItemResource.STREAM_CODEC, GridActionPayload::resource,
            ByteBufCodecs.VAR_INT, GridActionPayload::action,
            GridActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GridActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof GridMenu menu
                && menu.containerId == payload.containerId()
                && menu.stillValid(player)) {
            menu.handleAction(player, payload.resource(), payload.action());
        }
    }
}
