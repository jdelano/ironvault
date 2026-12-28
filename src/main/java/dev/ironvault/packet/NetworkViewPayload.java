package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.network.NetworkView;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the network the player's Network Visualizer shows, near them (empty: show nothing). */
public record NetworkViewPayload(NetworkView view) implements CustomPacketPayload {
    public static final Type<NetworkViewPayload> TYPE = new Type<>(Ironvault.id("network_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkViewPayload> STREAM_CODEC =
            NetworkView.STREAM_CODEC.map(NetworkViewPayload::new, NetworkViewPayload::view);

    /** Set by the client: hands the view to the overlay. */
    public static java.util.function.Consumer<NetworkView> clientHandler = v -> { };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(NetworkViewPayload payload, IPayloadContext context) {
        clientHandler.accept(payload.view());
    }
}
