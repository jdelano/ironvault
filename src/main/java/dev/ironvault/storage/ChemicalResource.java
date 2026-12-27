package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * A Mekanism chemical (a gas, an infusion type, a pigment, a slurry), kept by its registry id so Iron Vault can store
 * chemicals without loading Mekanism's classes. Amounts are in millibuckets, as Mekanism counts them. What needs
 * Mekanism itself (names it gives, tanks, pipes, icons) goes through {@link Chemicals}.
 */
public record ChemicalResource(Identifier id) implements Resource {
    public static final Identifier EMPTY_ID = Identifier.fromNamespaceAndPath("mekanism", "empty");
    public static final ChemicalResource EMPTY = new ChemicalResource(EMPTY_ID);

    public static final Codec<ChemicalResource> CODEC = Identifier.CODEC.xmap(ChemicalResource::of, ChemicalResource::id);
    public static final StreamCodec<ByteBuf, ChemicalResource> STREAM_CODEC = Identifier.STREAM_CODEC.map(ChemicalResource::of, ChemicalResource::id);

    public static ChemicalResource of(Identifier id) {
        return id.equals(EMPTY_ID) ? EMPTY : new ChemicalResource(id);
    }

    @Override
    public boolean isEmpty() {
        return id.equals(EMPTY_ID);
    }

    /** Its name: Mekanism's own when it is loaded, else from the translation key Mekanism uses. */
    public Component name() {
        return Chemicals.name(this);
    }

    @Override
    public String toString() {
        return "chemical:" + id;
    }
}
