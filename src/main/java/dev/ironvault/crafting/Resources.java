package dev.ironvault.crafting;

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

    /** Items save as themselves and fluids as {@code {"fluid": ...}}, so jobs saved before fluids existed still load. */
    public static final Codec<Resource> CODEC = Codec.either(ItemResource.CODEC, FLUID_CODEC).xmap(
            either -> either.map(item -> (Resource) item, fluid -> fluid),
            resource -> resource instanceof FluidResource fluid ? Either.right(fluid) : Either.left((ItemResource) resource));

    public static final StreamCodec<RegistryFriendlyByteBuf, Resource> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public Resource decode(RegistryFriendlyByteBuf buf) {
            return buf.readBoolean() ? FluidResource.STREAM_CODEC.decode(buf) : ItemResource.STREAM_CODEC.decode(buf);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, Resource resource) {
            boolean fluid = resource instanceof FluidResource;
            buf.writeBoolean(fluid);
            if (fluid) FluidResource.STREAM_CODEC.encode(buf, (FluidResource) resource);
            else ItemResource.STREAM_CODEC.encode(buf, (ItemResource) resource);
        }
    };

    /** Items first, each kind by registry name. */
    public static final Comparator<Resource> ORDER = Comparator.comparing(Resources::isFluid)
            .thenComparing(Resources::id).thenComparingInt(Object::hashCode);

    public static boolean isFluid(Resource resource) {
        return resource instanceof FluidResource;
    }

    public static String id(Resource resource) {
        if (resource instanceof FluidResource fluid) return BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
        if (resource instanceof ItemResource item) return BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        return "";
    }

    public static Component name(Resource resource) {
        if (resource instanceof FluidResource fluid) return fluid.getHoverName();
        if (resource instanceof ItemResource item) return item.toStack().getHoverName();
        return Component.empty();
    }

    /** An item to show for it: the item itself, or a bucket for a fluid (only where no fluid can be drawn). */
    public static ItemStack icon(Resource resource) {
        if (resource instanceof ItemResource item) return item.toStack();
        if (resource instanceof FluidResource fluid) {
            ItemStack bucket = fluid.getFluid().getBucket().getDefaultInstance();
            return bucket.isEmpty() ? new ItemStack(Items.BUCKET) : bucket;
        }
        return ItemStack.EMPTY;
    }

    /** "1,234" for items; "250 mB", "1.5 B", "64 B" for fluids. */
    public static String amount(Resource resource, long amount) {
        if (!isFluid(resource)) return String.format(Locale.ROOT, "%,d", amount);
        return fluidAmount(amount);
    }

    public static String fluidAmount(long mB) {
        if (mB < 1_000) return mB + " mB";
        if (mB % 1_000 == 0 || mB >= 100_000) return String.format(Locale.ROOT, "%,d B", mB / 1_000);
        return String.format(Locale.ROOT, "%,.2f B", mB / 1_000.0).replaceAll("0+ B$", " B").replace(". B", " B");
    }

    /** "64 × Iron Ingot" or "1.5 B Water". */
    public static Component line(Resource resource, long amount) {
        String count = amount(resource, amount);
        return isFluid(resource) ? Component.literal(count + " ").append(name(resource))
                : Component.literal(count + " × ").append(name(resource));
    }
}
