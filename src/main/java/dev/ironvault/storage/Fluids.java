package dev.ironvault.storage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/** Fluid helpers shared by filters, buses and terminals. */
public final class Fluids {
    private Fluids() {
    }

    /** The fluid inside a container item (a water bucket, a modded tank item), or empty. */
    public static FluidResource contained(ItemStack stack) {
        if (stack.isEmpty()) return FluidResource.EMPTY;
        FluidStack fluid = FluidUtil.getFirstStackContained(stack);
        return fluid.isEmpty() ? FluidResource.EMPTY : FluidResource.of(fluid);
    }

    /** Whether an item can hold fluid (an empty or filled bucket, a tank item). */
    public static boolean isContainer(ItemStack stack) {
        return !stack.isEmpty() && ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM) != null;
    }

    /** Whether a filter slot holding {@code filter} (e.g. a lava bucket) lists {@code fluid}. */
    public static boolean filterMatches(ItemStack filter, FluidResource fluid) {
        FluidResource listed = contained(filter);
        return !listed.isEmpty() && listed.getFluid().isSame(fluid.getFluid());
    }
}
