package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.TerminalHost;
import dev.ironvault.menu.TerminalKind;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: show another tab of the Universal Terminal the player has open. */
public record SwitchTabPayload(int tab) implements CustomPacketPayload {
    public static final Type<SwitchTabPayload> TYPE = new Type<>(Ironvault.id("switch_tab"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwitchTabPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwitchTabPayload::tab,
            SwitchTabPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SwitchTabPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        TerminalKind[] kinds = TerminalKind.values();
        if (payload.tab() < 0 || payload.tab() >= kinds.length) return;
        TerminalHost.switchTab(player, kinds[payload.tab()]);
    }
}
