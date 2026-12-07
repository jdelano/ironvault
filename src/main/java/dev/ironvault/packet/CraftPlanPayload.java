package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Server to client: the preview of a crafting request, or the outcome of starting one. */
public record CraftPlanPayload(ItemResource resource, int amount, int state, List<GridEntry> used, List<GridEntry> missing,
                               List<GridEntry> crafted, Memory memory) implements CustomPacketPayload {
    /**
     * Crafting memory: what the job needs (intermediates held at once, and their kinds) and the most any
     * Autocrafter on the network has.
     */
    public record Memory(long items, int types, long bestItems, int bestTypes) {
        public static final Memory NONE = new Memory(0, 0, 0, 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, Memory> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Memory::items,
                ByteBufCodecs.VAR_INT, Memory::types,
                ByteBufCodecs.VAR_LONG, Memory::bestItems,
                ByteBufCodecs.VAR_INT, Memory::bestTypes,
                Memory::new);

        public boolean fits() {
            return items <= bestItems && types <= bestTypes;
        }
    }

    public static final int OK = 0;
    public static final int MISSING = 1;
    public static final int STARTED = 2;
    public static final int NO_NETWORK = 3;
    public static final int NO_CRAFTER = 4;
    public static final int CHANGED = 5;
    /** No Autocrafter has enough crafting memory for the job. */
    public static final int NO_MEMORY = 6;

    public static final Type<CraftPlanPayload> TYPE = new Type<>(Ironvault.id("craft_plan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftPlanPayload> STREAM_CODEC = StreamCodec.composite(
            ItemResource.STREAM_CODEC, CraftPlanPayload::resource,
            ByteBufCodecs.VAR_INT, CraftPlanPayload::amount,
            ByteBufCodecs.VAR_INT, CraftPlanPayload::state,
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::used,
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::missing,
            GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::crafted,
            Memory.STREAM_CODEC, CraftPlanPayload::memory,
            CraftPlanPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Routed to the client screen through a hook so this class stays loadable on dedicated servers. */
    public static java.util.function.Consumer<CraftPlanPayload> clientHandler = p -> {};

    public static void handle(CraftPlanPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
