package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.TextMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the text of one field of the open menu (a tag filter, an amount). */
public record MenuTextPayload(int containerId, int field, String value) implements CustomPacketPayload {
    public static final Type<MenuTextPayload> TYPE = new Type<>(Ironvault.id("menu_text"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MenuTextPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MenuTextPayload::containerId,
            ByteBufCodecs.VAR_INT, MenuTextPayload::field,
            ByteBufCodecs.stringUtf8(256), MenuTextPayload::value,
            MenuTextPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MenuTextPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof TextMenu menu && player.containerMenu.stillValid(player)) {
            menu.setText(player, payload.field(), payload.value());
        }
    }
}
