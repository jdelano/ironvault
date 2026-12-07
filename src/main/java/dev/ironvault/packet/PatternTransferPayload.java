package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.menu.PatternTerminalMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: fill the Pattern Encoding Terminal's grid from a JEI recipe. */
public record PatternTransferPayload(int containerId, boolean processing, List<ItemStack> inputs, List<ItemStack> outputs)
        implements CustomPacketPayload {
    public static final Type<PatternTransferPayload> TYPE = new Type<>(Ironvault.id("pattern_transfer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternTransferPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternTransferPayload::containerId,
            ByteBufCodecs.BOOL, PatternTransferPayload::processing,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PatternData.INPUTS)), PatternTransferPayload::inputs,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PatternData.OUTPUTS)), PatternTransferPayload::outputs,
            PatternTransferPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternTransferPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof PatternTerminalMenu menu && menu.stillValid(player)) {
            menu.setRecipe(payload.processing(), payload.inputs(), payload.outputs());
        }
    }
}
