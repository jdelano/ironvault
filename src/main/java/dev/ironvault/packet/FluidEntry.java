package dev.ironvault.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** One fluid in a terminal's list: a fluid variant and how many millibuckets the network holds. */
public record FluidEntry(FluidResource resource, long amount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, FluidEntry> STREAM_CODEC = StreamCodec.composite(
            FluidResource.STREAM_CODEC, FluidEntry::resource,
            ByteBufCodecs.VAR_LONG, FluidEntry::amount,
            FluidEntry::new);
}
