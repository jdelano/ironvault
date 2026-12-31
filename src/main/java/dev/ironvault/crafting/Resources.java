package dev.ironvault.crafting;

import dev.ironvault.storage.ChemicalResource;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * Crafting works on items and fluids alike: plans, jobs and crafting memory are keyed by {@link Resource},
 * which is an {@link ItemResource} or a {@link FluidResource}. Fluid amounts are in millibuckets.
 */
public final class Resources {
    private Resources() {
    }

    private static final Codec<FluidResource> FLUID_CODEC = FluidResource.CODEC.fieldOf("fluid").codec();
    private static final Codec<ChemicalResource> CHEMICAL_CODEC = ChemicalResource.CODEC.fieldOf("chemical").codec();
    private static final Codec<Resource> NON_ITEM_CODEC = Codec.either(FLUID_CODEC, CHEMICAL_CODEC).xmap(
            either -> either.map(fluid -> (Resource) fluid, chemical -> chemical),
            resource -> resource instanceof FluidResource fluid ? Either.left(fluid) : Either.right((ChemicalResource) resource));

    /**
     * Items save as themselves, fluids as {@code {"fluid": ...}} and Mekanism chemicals as {@code {"chemical": id}}, so
     * jobs saved before fluids existed still load.
     */
    public static final Codec<Resource> CODEC = Codec.either(ItemResource.CODEC, NON_ITEM_CODEC).xmap(
            either -> either.map(item -> (Resource) item, other -> other),
            resource -> resource instanceof ItemResource item ? Either.left(item) : Either.right(resource));

    public static final StreamCodec<RegistryFriendlyByteBuf, Resource> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public Resource decode(RegistryFriendlyByteBuf buf) {
            return switch (buf.readByte()) {
                case 1 -> FluidResource.STREAM_CODEC.decode(buf);
                case 2 -> ChemicalResource.STREAM_CODEC.decode(buf);
                default -> ItemResource.STREAM_CODEC.decode(buf);
            };
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, Resource resource) {
            if (resource instanceof FluidResource fluid) {
                buf.writeByte(1);
                FluidResource.STREAM_CODEC.encode(buf, fluid);
            } else if (resource instanceof ChemicalResource chemical) {
                buf.writeByte(2);
                ChemicalResource.STREAM_CODEC.encode(buf, chemical);
            } else {
                buf.writeByte(0);
                ItemResource.STREAM_CODEC.encode(buf, (ItemResource) resource);
            }
        }
    };

    /** Items first, each kind by registry name. */
    public static final Comparator<Resource> ORDER = Comparator.comparingInt(Resources::kind)
            .thenComparing(Resources::id).thenComparingInt(Object::hashCode);

    /** 0 for items, 1 for fluids, 2 for chemicals. */
    public static int kind(Resource resource) {
        return resource instanceof FluidResource ? 1 : resource instanceof ChemicalResource ? 2 : 0;
    }

    /** Measured in millibuckets: a fluid or a Mekanism chemical. */
    public static boolean bucketed(Resource resource) {
        return resource instanceof FluidResource || resource instanceof ChemicalResource;
    }

    public static boolean isChemical(Resource resource) {
        return resource instanceof ChemicalResource;
    }

    public static String id(Resource resource) {
        if (resource instanceof FluidResource fluid) return BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
        if (resource instanceof ItemResource item) return BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        if (resource instanceof ChemicalResource chemical) return chemical.id().toString();
        return "";
    }

    public static Component name(Resource resource) {
        if (resource instanceof FluidResource fluid) return fluid.getHoverName();
        if (resource instanceof ItemResource item) return item.toStack().getHoverName();
        if (resource instanceof ChemicalResource chemical) return chemical.name();
        return Component.empty();
    }

    /** An item to show for it: the item itself, or a bucket for a fluid (only where no fluid can be drawn). */
    public static ItemStack icon(Resource resource) {
        if (resource instanceof ItemResource item) return item.toStack();
        if (resource instanceof FluidResource fluid) {
            ItemStack bucket = fluid.getFluid().getBucket().getDefaultInstance();
            return bucket.isEmpty() ? new ItemStack(Items.BUCKET) : bucket;
        }
        if (resource instanceof ChemicalResource chemical) return GhostChemical.stack(chemical, 1000);
        return ItemStack.EMPTY;
    }

    /** "1,234" for items; "250 mB", "1.5 B", "64 B" for fluids. */
    public static String amount(Resource resource, long amount) {
        if (!bucketed(resource)) return String.format(Locale.ROOT, "%,d", amount);
        return fluidAmount(amount);
    }

    public static String fluidAmount(long mB) {
        if (dev.ironvault.storage.InfiniteStorage.endless(mB)) return "\u221E";
        if (mB < 1_000) return mB + " mB";
        if (mB % 1_000 == 0 || mB >= 100_000) return String.format(Locale.ROOT, "%,d B", mB / 1_000);
        return String.format(Locale.ROOT, "%,.2f B", mB / 1_000.0).replaceAll("0+ B$", " B").replace(". B", " B");
    }

    /** "64 × Iron Ingot" or "1.5 B Water". */
    public static Component line(Resource resource, long amount) {
        String count = amount(resource, amount);
        return bucketed(resource) ? Component.literal(count + " ").append(name(resource))
                : Component.literal(count + " × ").append(name(resource));
    }
}
