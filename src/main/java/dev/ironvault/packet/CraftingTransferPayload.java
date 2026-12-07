package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.CraftingTerminalMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: fill the Crafting Terminal's grid for a recipe (sent by JEI's "+" button).
 * One entry per grid slot, each listing the acceptable items for that slot.
 */
public record CraftingTransferPayload(int containerId, List<List<ItemStack>> slots) implements CustomPacketPayload {
    public static final Type<CraftingTransferPayload> TYPE = new Type<>(Ironvault.id("crafting_transfer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingTransferPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftingTransferPayload::containerId,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(64)).apply(ByteBufCodecs.list(9)), CraftingTransferPayload::slots,
            CraftingTransferPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftingTransferPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof CraftingTerminalMenu menu
                && menu.containerId == payload.containerId()
                && menu.stillValid(player)) {
            menu.fillGrid(player, payload.slots());
        }
    }
}
