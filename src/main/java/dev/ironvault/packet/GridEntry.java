package dev.ironvault.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** One row of a terminal's item list: an item variant and how many the network holds. */
public record GridEntry(ItemResource resource, long amount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, GridEntry> STREAM_CODEC = StreamCodec.composite(
            ItemResource.STREAM_CODEC, GridEntry::resource,
            ByteBufCodecs.VAR_LONG, GridEntry::amount,
            GridEntry::new);
}
