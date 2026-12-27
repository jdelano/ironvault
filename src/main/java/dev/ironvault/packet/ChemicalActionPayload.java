package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.storage.ChemicalResource;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the player clicked in a terminal's grid with a Mekanism chemical tank on the cursor, on a chemical
 * (fill the tank from the network) or anywhere (empty it into the network).
 */
public record ChemicalActionPayload(int containerId, ChemicalResource resource, int action) implements CustomPacketPayload {
    public static final int FILL = 0;
    public static final int EMPTY = 1;

    public static final Type<ChemicalActionPayload> TYPE = new Type<>(Ironvault.id("chemical_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChemicalActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChemicalActionPayload::containerId,
            ChemicalResource.STREAM_CODEC.cast(), ChemicalActionPayload::resource,
            ByteBufCodecs.VAR_INT, ChemicalActionPayload::action,
            ChemicalActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ChemicalActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof GridMenu menu
                && menu.containerId == payload.containerId()
                && menu.stillValid(player)) {
            menu.handleChemicalAction(player, payload.resource(), payload.action());
        }
    }
}
