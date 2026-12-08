package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.security.NetworkLockMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the trusted players and their roles, after a Network Lock's list changed. */
public record LockStatePayload(int containerId, List<NetworkLockMenu.Entry> trusted) implements CustomPacketPayload {
    public static final Type<LockStatePayload> TYPE = new Type<>(Ironvault.id("lock_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LockStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LockStatePayload::containerId,
            NetworkLockMenu.Entry.LIST_CODEC, LockStatePayload::trusted,
            LockStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LockStatePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof NetworkLockMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientTrusted(payload.trusted());
        }
    }
}
