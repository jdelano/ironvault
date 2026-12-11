package dev.ironvault.packet;

import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * One item in a terminal update. Each item gets a number the first time it is sent, with its full data; after that only
 * the number and the new amount travel, so a change to an item with a lot of data on it costs a few bytes. An amount of
 * 0 means the item is gone (and its number is forgotten).
 */
public record GridUpdate(int serial, Optional<ItemResource> resource, long amount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, GridUpdate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GridUpdate::serial,
            ByteBufCodecs.optional(ItemResource.STREAM_CODEC), GridUpdate::resource,
            ByteBufCodecs.VAR_LONG, GridUpdate::amount,
            GridUpdate::new);
}
