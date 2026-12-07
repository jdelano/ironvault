package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.PatternTerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: set a ghost slot of the Pattern Encoding Terminal (JEI drag, scroll wheel). */
public record SetPatternSlotPayload(int containerId, int slot, ItemStack stack) implements CustomPacketPayload {
    public static final Type<SetPatternSlotPayload> TYPE = new Type<>(Ironvault.id("set_pattern_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetPatternSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetPatternSlotPayload::containerId,
            ByteBufCodecs.VAR_INT, SetPatternSlotPayload::slot,
            ItemStack.OPTIONAL_STREAM_CODEC, SetPatternSlotPayload::stack,
            SetPatternSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetPatternSlotPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof PatternTerminalMenu menu && menu.stillValid(player)) menu.setGhost(payload.slot(), payload.stack());
    }
}
