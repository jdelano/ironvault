package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.PatternTree;
import dev.ironvault.menu.PatternTerminalMenu;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Client to server: work out the pattern tree behind the Pattern Encoding Terminal's grid, with the player's changes to
 * its rows ({@code choices}); with {@code encode}, also encode it. The answer is a {@link PatternTreePayload}.
 */
public record PatternTreeRequestPayload(int containerId, List<Entry> choices, boolean encode) implements CustomPacketPayload {
    /** A change to one row: tick (1) or untick (2) it, and which recipe (-1: the rules'). */
    public record Entry(ItemStack item, int include, int recipe) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Entry::item,
                ByteBufCodecs.VAR_INT, Entry::include,
                ByteBufCodecs.VAR_INT, Entry::recipe,
                Entry::new);
    }

    public static final int MAX_CHOICES = 256;
    public static final Type<PatternTreeRequestPayload> TYPE = new Type<>(Ironvault.id("pattern_tree_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternTreeRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternTreeRequestPayload::containerId,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CHOICES)), PatternTreeRequestPayload::choices,
            ByteBufCodecs.BOOL, PatternTreeRequestPayload::encode,
            PatternTreeRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternTreeRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (!(player.containerMenu instanceof PatternTerminalMenu menu) || !menu.stillValid(player)) return;
        Map<ItemResource, PatternTree.Choice> choices = new LinkedHashMap<>();
        for (Entry e : payload.choices()) {
            if (!e.item().isEmpty()) choices.put(ItemResource.of(e.item()), new PatternTree.Choice(e.include(), e.recipe()));
        }
        PacketDistributor.sendToPlayer(player, menu.tree(player, choices, payload.encode()));
    }
}
