package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.PatternUpload;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: encode and upload couldn't tell which Pattern Provider a processing pattern belongs in, so the player
 * picks one of these (each with free slots). The pattern waits in the terminal's encoded slot meanwhile.
 */
public record UploadChoicesPayload(int containerId, List<PatternUpload.View> choices) implements CustomPacketPayload {
    public static final int MAX = 64;
    public static final Type<UploadChoicesPayload> TYPE = new Type<>(Ironvault.id("upload_choices"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UploadChoicesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UploadChoicesPayload::containerId,
            PatternUpload.View.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), UploadChoicesPayload::choices,
            UploadChoicesPayload::new);

    /** Set by the client: opens the picker. */
    public static java.util.function.Consumer<UploadChoicesPayload> clientHandler = p -> { };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UploadChoicesPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
