package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.CraftingStatusMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the crafting jobs a Crafting Status screen lists. */
public record JobListPayload(int containerId, List<CraftingStatusMenu.JobView> jobs) implements CustomPacketPayload {
    public static final Type<JobListPayload> TYPE = new Type<>(Ironvault.id("job_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JobListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JobListPayload::containerId,
            CraftingStatusMenu.JobView.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), JobListPayload::jobs,
            JobListPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(JobListPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof CraftingStatusMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientJobs(payload.jobs());
        }
    }
}
