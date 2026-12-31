package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.resource.Resource;

/** Client to server: preview (start = false) or start (start = true) crafting an amount of an item. */
public record CraftRequestPayload(int containerId, Resource resource, int amount, boolean start) implements CustomPacketPayload {
    public static final Type<CraftRequestPayload> TYPE = new Type<>(Ironvault.id("craft_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftRequestPayload::containerId,
            dev.ironvault.crafting.Resources.STREAM_CODEC, CraftRequestPayload::resource,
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
                && payload.amount() > 0 && payload.amount() <= GridMenu.maxRequest(payload.resource()) && !payload.resource().isEmpty()) {
            menu.handleCraftRequest(player, payload.resource(), payload.amount(), payload.start());
        }
    }
}
