package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.JobRequesterMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: every job's settings and state, for an open Job Requester window. */
public record JobRequesterStatePayload(int containerId, List<JobRequesterMenu.JobView> jobs) implements CustomPacketPayload {
    public static final Type<JobRequesterStatePayload> TYPE = new Type<>(Ironvault.id("job_requester_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JobRequesterStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JobRequesterStatePayload::containerId,
            JobRequesterMenu.JobView.STREAM_CODEC.apply(ByteBufCodecs.list(64)), JobRequesterStatePayload::jobs,
            JobRequesterStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(JobRequesterStatePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof JobRequesterMenu menu && menu.containerId == payload.containerId()) {
            menu.setClientJobs(payload.jobs());
        }
    }
}
