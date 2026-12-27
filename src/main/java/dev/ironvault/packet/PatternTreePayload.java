package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the pattern tree behind the Pattern Encoding Terminal's grid, one row per part (see
 * {@link dev.ironvault.crafting.PatternTree}), how many Blank Patterns encoding it takes and how many the player can get
 * at (carried, in the terminal and in storage). {@code done}: it was just encoded.
 */
public record PatternTreePayload(int containerId, List<Row> rows, int blanksNeeded, int blanksHave, boolean truncated, boolean done,
                                 boolean upload, int uploadFits, int craftingShort, int processingShort)
        implements CustomPacketPayload {
    /** Without upload (the counts all 0). */
    public PatternTreePayload(int containerId, List<Row> rows, int blanksNeeded, int blanksHave, boolean truncated, boolean done) {
        this(containerId, rows, blanksNeeded, blanksHave, truncated, done, false, 0, 0, 0);
    }

    /** Pattern kinds, for the row's icon. */
    public static final int CRAFTING = 0, PROCESSING = 1, STONECUTTING = 2, SMITHING = 3;

    /**
     * One row: the item, how deep it sits, its {@link dev.ironvault.crafting.PatternTree.Status} (by ordinal), which of
     * how many recipes, the kind of pattern, what that recipe takes, and how much of the item storage holds.
     */
    public record Row(ItemStack item, int depth, int status, int recipe, int recipes, int kind, List<ItemStack> inputs, long stored) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.of((buf, r) -> {
            ItemStack.STREAM_CODEC.encode(buf, r.item);
            buf.writeVarInt(r.depth);
            buf.writeVarInt(r.status);
            buf.writeVarInt(r.recipe);
            buf.writeVarInt(r.recipes);
            buf.writeVarInt(r.kind);
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)).encode(buf, r.inputs);
            buf.writeVarLong(r.stored);
        }, buf -> new Row(ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)).decode(buf), buf.readVarLong()));
    }

    public static final Type<PatternTreePayload> TYPE = new Type<>(Ironvault.id("pattern_tree"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternTreePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternTreePayload::containerId,
            Row.STREAM_CODEC.apply(ByteBufCodecs.list(dev.ironvault.crafting.PatternTree.MAX_ROWS)), PatternTreePayload::rows,
            ByteBufCodecs.VAR_INT, PatternTreePayload::blanksNeeded,
            ByteBufCodecs.VAR_INT, PatternTreePayload::blanksHave,
            ByteBufCodecs.BOOL, PatternTreePayload::truncated,
            ByteBufCodecs.BOOL, PatternTreePayload::done,
            ByteBufCodecs.BOOL, PatternTreePayload::upload,
            ByteBufCodecs.VAR_INT, PatternTreePayload::uploadFits,
            ByteBufCodecs.VAR_INT, PatternTreePayload::craftingShort,
            ByteBufCodecs.VAR_INT, PatternTreePayload::processingShort,
            PatternTreePayload::new);

    /** Set by the client: shows the tree in its screen. */
    public static java.util.function.Consumer<PatternTreePayload> clientHandler = p -> { };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternTreePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
