package dev.ironvault.packet;

import dev.ironvault.crafting.Resources;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.resource.Resource;

/** An item or fluid and an amount (millibuckets for fluids), for crafting previews, job lists and crafting memory. */
public record ResourceEntry(Resource resource, long amount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, ResourceEntry> STREAM_CODEC = StreamCodec.composite(
            Resources.STREAM_CODEC, ResourceEntry::resource,
            ByteBufCodecs.VAR_LONG, ResourceEntry::amount,
            ResourceEntry::new);
}
