package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.JobRequesterMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: new batch size, stop level and amount to keep for one of a Job Requester's jobs. */
public record JobRequesterEditPayload(int containerId, int job, int batch, int max, int keep) implements CustomPacketPayload {
    public static final Type<JobRequesterEditPayload> TYPE = new Type<>(Ironvault.id("job_requester_edit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JobRequesterEditPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JobRequesterEditPayload::containerId,
            ByteBufCodecs.VAR_INT, JobRequesterEditPayload::job,
            ByteBufCodecs.VAR_INT, JobRequesterEditPayload::batch,
            ByteBufCodecs.VAR_INT, JobRequesterEditPayload::max,
            ByteBufCodecs.VAR_INT, JobRequesterEditPayload::keep,
            JobRequesterEditPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(JobRequesterEditPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof JobRequesterMenu menu && menu.stillValid(player)) {
            menu.edit(payload.job(), payload.batch(), payload.max(), payload.keep());
            menu.sync();
        }
    }
}
