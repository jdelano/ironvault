package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * An amount of fluid in a Pattern Encoding Terminal's ghost grid. The grid is a container of item stacks,
 * so a fluid travels as a hidden marker item ({@link Marker}) carrying this component; it never leaves the
 * grid.
 */
public record GhostFluid(FluidResource fluid, int amount) {
    /** Largest amount a slot can ask for: 99 buckets, matching the 99 items an item slot allows. */
    public static final int MAX_AMOUNT = 99_000;

    public static final Codec<GhostFluid> CODEC = RecordCodecBuilder.create(i -> i.group(
            FluidResource.CODEC.fieldOf("fluid").forGetter(GhostFluid::fluid),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(GhostFluid::amount)
    ).apply(i, GhostFluid::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GhostFluid> STREAM_CODEC = StreamCodec.composite(
            FluidResource.STREAM_CODEC, GhostFluid::fluid,
            ByteBufCodecs.VAR_INT, GhostFluid::amount,
            GhostFluid::new);

    /** A marker stack for {@code fluid}, or empty for no fluid. */
    public static ItemStack stack(FluidStack fluid) {
        if (fluid.isEmpty()) return ItemStack.EMPTY;
        return stack(FluidResource.of(fluid), fluid.getAmount());
    }

    public static ItemStack stack(FluidResource fluid, int amount) {
        if (fluid.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(ModItems.FLUID_GHOST.get());
        stack.set(ModComponents.GHOST_FLUID.get(), new GhostFluid(fluid, Math.min(amount, MAX_AMOUNT)));
        return stack;
    }

    /** The fluid a grid stack stands for, or empty when it holds an item (or nothing). */
    public static FluidStack fluid(ItemStack stack) {
        GhostFluid ghost = stack.get(ModComponents.GHOST_FLUID.get());
        return ghost == null ? FluidStack.EMPTY : ghost.fluid.toStack(ghost.amount);
    }

    public static boolean isFluid(ItemStack stack) {
        return stack.has(ModComponents.GHOST_FLUID.get());
    }

    /**
     * What a one-entry ghost slot shows when clicked with {@code carried}: with {@code fluid}, the fluid inside a
     * filled container (a bucket of lava lists lava); otherwise, or for an item that holds no fluid, the item.
     */
    public static ItemStack ghostFrom(ItemStack carried, boolean fluid) {
        if (carried.isEmpty()) return ItemStack.EMPTY;
        if (isFluid(carried) || GhostChemical.isChemical(carried)) return carried.copyWithCount(1);
        if (fluid) {
            // A Mekanism tank lists its chemical
            ItemStack chemical = GhostChemical.fromContainer(carried);
            if (!chemical.isEmpty()) return chemical;
            FluidResource contained = dev.ironvault.storage.Fluids.contained(carried);
            if (!contained.isEmpty()) return stack(contained, 1000);
        }
        return carried.copyWithCount(1);
    }

    /** The fluid a ghost stack lists, or empty. */
    public static FluidResource resource(ItemStack stack) {
        GhostFluid ghost = stack.get(ModComponents.GHOST_FLUID.get());
        return ghost == null ? FluidResource.EMPTY : ghost.fluid;
    }

    /** The marker item: named after its fluid, with the amount underneath. Never in the creative tab or JEI. */
    public static class Marker extends Item {
        public Marker(Properties properties) {
            super(properties);
        }

        @Override
        public Component getName(ItemStack stack) {
            GhostFluid ghost = stack.get(ModComponents.GHOST_FLUID.get());
            return ghost == null ? super.getName(stack) : ghost.fluid.getHoverName();
        }

        @Override
        @SuppressWarnings("deprecation")
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            GhostFluid ghost = stack.get(ModComponents.GHOST_FLUID.get());
            if (ghost != null) builder.accept(Component.literal(Resources.fluidAmount(ghost.amount)).withStyle(ChatFormatting.GRAY));
        }
    }
}
