package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.PatternTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: upload the pattern in the encoded slot into the provider at {@code pos} (a slim one on {@code side}, else -1). */
public record UploadPickPayload(int containerId, BlockPos pos, int side) implements CustomPacketPayload {
    public static final Type<UploadPickPayload> TYPE = new Type<>(Ironvault.id("upload_pick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UploadPickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UploadPickPayload::containerId,
            BlockPos.STREAM_CODEC, UploadPickPayload::pos,
            ByteBufCodecs.VAR_INT, UploadPickPayload::side,
            UploadPickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UploadPickPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof PatternTerminalMenu menu
                && menu.containerId == payload.containerId() && menu.stillValid(player)) {
            menu.uploadTo(player, payload.pos(), payload.side());
        }
    }
}
