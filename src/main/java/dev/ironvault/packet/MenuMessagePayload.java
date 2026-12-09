package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: a line of text for an open window to show, such as how a Disk Workbench move went. */
public record MenuMessagePayload(int containerId, Component message) implements CustomPacketPayload {
    public static final Type<MenuMessagePayload> TYPE = new Type<>(Ironvault.id("menu_message"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MenuMessagePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MenuMessagePayload::containerId,
            ComponentSerialization.STREAM_CODEC, MenuMessagePayload::message,
            MenuMessagePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MenuMessagePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof dev.ironvault.workbench.DiskWorkbenchMenu menu && menu.containerId == payload.containerId()) {
            menu.setMessage(payload.message());
        }
    }
}
