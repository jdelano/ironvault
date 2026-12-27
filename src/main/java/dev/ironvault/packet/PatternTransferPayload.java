package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.PatternTerminalMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: fill the Pattern Encoding Terminal's grid from a JEI recipe. For a crafting recipe, {@code alternatives}
 * has, per grid slot, the other items the viewer shows there; the server swaps them in when the items chosen first make
 * no recipe (a viewer can show an item the recipe doesn't take first, like a jetpack with no tier).
 */
public record PatternTransferPayload(int containerId, int mode, List<ItemStack> inputs, List<ItemStack> outputs,
                                     List<List<ItemStack>> alternatives, List<ItemStack> machines) implements CustomPacketPayload {
    /** Alternatives sent per slot, at most. */
    public static final int MAX_ALTERNATIVES = 16;
    /** Machines (a recipe viewer's crafting stations) sent at most. */
    public static final int MAX_MACHINES = 16;

    public PatternTransferPayload(int containerId, int mode, List<ItemStack> inputs, List<ItemStack> outputs, List<List<ItemStack>> alternatives) {
        this(containerId, mode, inputs, outputs, alternatives, List.of());
    }

    public PatternTransferPayload(int containerId, boolean processing, List<ItemStack> inputs, List<ItemStack> outputs,
                                  List<List<ItemStack>> alternatives) {
        this(containerId, (processing ? PatternEncoder.Mode.PROCESSING : PatternEncoder.Mode.CRAFTING).ordinal(), inputs, outputs, alternatives);
    }

    public PatternTransferPayload(int containerId, boolean processing, List<ItemStack> inputs, List<ItemStack> outputs) {
        this(containerId, processing, inputs, outputs, List.of());
    }

    /** A stonecutter or smithing recipe (or any mode): its inputs in their slots, and its result. */
    public PatternTransferPayload(int containerId, PatternEncoder.Mode mode, List<ItemStack> inputs, List<ItemStack> outputs) {
        this(containerId, mode.ordinal(), inputs, outputs, List.of());
    }

    public static final Type<PatternTransferPayload> TYPE = new Type<>(Ironvault.id("pattern_transfer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternTransferPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternTransferPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternTransferPayload::mode,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PatternData.INPUTS)), PatternTransferPayload::inputs,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PatternData.OUTPUTS)), PatternTransferPayload::outputs,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ALTERNATIVES)).apply(ByteBufCodecs.list(PatternData.INPUTS)),
            PatternTransferPayload::alternatives,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MACHINES)), PatternTransferPayload::machines,
            PatternTransferPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternTransferPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof PatternTerminalMenu menu && menu.stillValid(player)) {
            PatternEncoder.Mode[] modes = PatternEncoder.Mode.values();
            menu.setRecipe(modes[Math.clamp(payload.mode(), 0, modes.length - 1)], payload.inputs(), payload.outputs(), payload.alternatives());
            // Which machines the recipe is for: a processing pattern is uploaded to a provider beside one of them
            menu.encoder().setMachines(dev.ironvault.crafting.PatternUpload.machines(payload.machines()));
        }
    }
}
