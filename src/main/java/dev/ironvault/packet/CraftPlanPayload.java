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
public record CraftPlanPayload(ItemResource resource, int amount, int state, List<ResourceEntry> used, List<ResourceEntry> missing,
                               List<ResourceEntry> crafted, Memory memory, List<TreeNode> tree) implements CustomPacketPayload {
    /** One node of the plan as a tree (see {@link dev.ironvault.crafting.PlanTree}). */
    public record TreeNode(net.neoforged.neoforge.transfer.resource.Resource resource, long amount, int depth, int kind) {
        public static final StreamCodec<RegistryFriendlyByteBuf, TreeNode> STREAM_CODEC = StreamCodec.composite(
                dev.ironvault.crafting.Resources.STREAM_CODEC, TreeNode::resource,
                ByteBufCodecs.VAR_LONG, TreeNode::amount,
                ByteBufCodecs.VAR_INT, TreeNode::depth,
                ByteBufCodecs.VAR_INT, TreeNode::kind,
                TreeNode::new);
    }

    /**
     * Crafting memory: what the job needs (intermediates held at once, and their kinds; the same for fluids,
     * in millibuckets) and the most any Autocrafter on the network has.
     */
    public record Memory(long items, int types, long bestItems, int bestTypes, long fluid, int fluidTypes, long bestFluid,
                         int bestFluidTypes) {
        public static final Memory NONE = new Memory(0, 0, 0, 0, 0, 0, 0, 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, Memory> STREAM_CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarLong(m.items);
                    buf.writeVarInt(m.types);
                    buf.writeVarLong(m.bestItems);
                    buf.writeVarInt(m.bestTypes);
                    buf.writeVarLong(m.fluid);
                    buf.writeVarInt(m.fluidTypes);
                    buf.writeVarLong(m.bestFluid);
                    buf.writeVarInt(m.bestFluidTypes);
                },
                buf -> new Memory(buf.readVarLong(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt(),
                        buf.readVarLong(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt()));

        public boolean fitsItems() {
            return items <= bestItems && types <= bestTypes;
        }

        public boolean fitsFluid() {
            return fluid <= bestFluid && fluidTypes <= bestFluidTypes;
        }

        public boolean fits() {
            return fitsItems() && fitsFluid();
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
    /** The network has no Autocrafter at all, so nothing can run the job. */
    public static final int NO_AUTOCRAFTER = 7;

    public static final Type<CraftPlanPayload> TYPE = new Type<>(Ironvault.id("craft_plan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftPlanPayload> STREAM_CODEC = StreamCodec.composite(
            ItemResource.STREAM_CODEC, CraftPlanPayload::resource,
            ByteBufCodecs.VAR_INT, CraftPlanPayload::amount,
            ByteBufCodecs.VAR_INT, CraftPlanPayload::state,
            ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::used,
            ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::missing,
            ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CraftPlanPayload::crafted,
            Memory.STREAM_CODEC, CraftPlanPayload::memory,
            TreeNode.STREAM_CODEC.apply(ByteBufCodecs.list(dev.ironvault.crafting.PlanTree.MAX_NODES)), CraftPlanPayload::tree,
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
