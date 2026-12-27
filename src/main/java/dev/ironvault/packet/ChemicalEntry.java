package dev.ironvault.packet;

import dev.ironvault.storage.ChemicalResource;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** One Mekanism chemical in a terminal's list and how many millibuckets the network holds. */
public record ChemicalEntry(ChemicalResource resource, long amount) {
    public static final StreamCodec<RegistryFriendlyByteBuf, ChemicalEntry> STREAM_CODEC = StreamCodec.composite(
            ChemicalResource.STREAM_CODEC.cast(), ChemicalEntry::resource,
            ByteBufCodecs.VAR_LONG, ChemicalEntry::amount,
            ChemicalEntry::new);
}
