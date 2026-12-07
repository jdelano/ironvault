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

/** Client to server: preview (start = false) or start (start = true) crafting an amount of an item. */
public record CraftRequestPayload(int containerId, ItemResource resource, int amount, boolean start) implements CustomPacketPayload {
    public static final Type<CraftRequestPayload> TYPE = new Type<>(Ironvault.id("craft_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftRequestPayload::containerId,
            ItemResource.STREAM_CODEC, CraftRequestPayload::resource,
            ByteBufCodecs.VAR_INT, CraftRequestPayload::amount,
            ByteBufCodecs.BOOL, CraftRequestPayload::start,
            CraftRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GridMenu menu
                && menu.containerId == payload.containerId() && menu.stillValid(player)
                && payload.amount() > 0 && payload.amount() <= 100_000 && !payload.resource().isEmpty()) {
            menu.handleCraftRequest(player, payload.resource(), payload.amount(), payload.start());
        }
    }
}
