package dev.ironvault.item;

import dev.ironvault.storage.InfiniteStorage;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * An Infinite Disk: in a Disk Drive, an endless supply of one item or fluid (see {@link InfiniteStorage}). It has no
 * contents of its own, so it goes only in Disk Drives, not in a Vault Chest, an Autocrafter or the Disk Workbench.
 */
public class InfiniteDiskItem extends Item {
    private final Supplier<? extends Item> item;
    private final Supplier<? extends Fluid> fluid;

    private InfiniteDiskItem(Properties properties, Supplier<? extends Item> item, Supplier<? extends Fluid> fluid) {
        super(properties);
        this.item = item;
        this.fluid = fluid;
    }

    public static InfiniteDiskItem ofItem(Properties properties, Supplier<? extends Item> item) {
        return new InfiniteDiskItem(properties, item, null);
    }

    public static InfiniteDiskItem ofFluid(Properties properties, Supplier<? extends Fluid> fluid) {
        return new InfiniteDiskItem(properties, null, fluid);
    }

    public boolean isFluid() {
        return fluid != null;
    }

    /** What it supplies: an {@link ItemResource} or a {@link FluidResource}. */
    public Resource resource() {
        return isFluid() ? FluidResource.of(fluid.get()) : ItemResource.of(item.get());
    }

    /** The storage it gives the network from a Disk Drive. */
    public InfiniteStorage.ForItems itemStorage() {
        return isFluid() ? null : new InfiniteStorage.ForItems((ItemResource) resource());
    }

    public InfiniteStorage.ForFluids fluidStorage() {
        return isFluid() ? new InfiniteStorage.ForFluids((FluidResource) resource()) : null;
    }

    /** The name of what it supplies ("Cobblestone", "Water"). */
    public Component suppliedName() {
        return isFluid() ? ((FluidResource) resource()).toStack(1000).getHoverName() : new ItemStack(item.get()).getHoverName();
    }

    public void infoLines(Consumer<Component> out) {
        out.accept(Component.translatable("tooltip.ironvault.infinite_disk.supply", suppliedName()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        infoLines(builder);
    }
}
