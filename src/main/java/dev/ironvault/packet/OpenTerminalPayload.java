package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.item.WirelessTerminalItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the Open Wireless Terminal key was pressed. */
public record OpenTerminalPayload() implements CustomPacketPayload {
    public static final OpenTerminalPayload INSTANCE = new OpenTerminalPayload();
    public static final Type<OpenTerminalPayload> TYPE = new Type<>(Ironvault.id("open_terminal"));
    public static final StreamCodec<ByteBuf, OpenTerminalPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenTerminalPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) return;
        dev.ironvault.item.TerminalSlot slot = WirelessTerminalItem.findTerminal(player);
        if (slot == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.none").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (slot.stack(player).getItem() instanceof WirelessTerminalItem item) item.open(player, slot);
    }
}
