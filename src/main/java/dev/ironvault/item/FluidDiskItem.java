package dev.ironvault.item;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.DiskTier;
import dev.ironvault.storage.FluidDiskInventory;
import dev.ironvault.storage.FluidDiskSavedData;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A storage disk for fluids: a Fluid Disk Housing with a storage chip. It goes in Disk Drives and
 * Vault Chests like an item disk and holds one bucket for every item the matching item disk holds.
 */
public class FluidDiskItem extends StorageDiskItem {
    public FluidDiskItem(Properties properties, DiskTier tier, Supplier<? extends Item> chip) {
        super(properties, tier, chip);
    }

    @Override
    public dev.ironvault.storage.DiskKind kind() {
        return dev.ironvault.storage.DiskKind.FLUID;
    }

    @Override
    public long capacity() {
        return tier().fluidCapacity();
    }

    @Override
    public int maxTypes() {
        return tier().fluidTypes();
    }

    @Override
    protected Item housing() {
        return ModItems.FLUID_DISK_HOUSING.get();
    }

    @Override
    protected long storedTotal(MinecraftServer server, UUID id) {
        FluidDiskInventory inv = FluidDiskSavedData.get(server).find(id);
        return inv == null ? 0 : inv.total();
    }

    @Override
    protected void forget(MinecraftServer server, UUID id) {
        FluidDiskSavedData.get(server).remove(id);
    }

    @Override
    public void usageLines(ItemStack stack, Consumer<Component> builder) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        long used = usage == null ? 0 : usage.used();
        int types = usage == null ? 0 : usage.types();
        builder.accept(Component.translatable("tooltip.ironvault.disk.buckets", buckets(used), buckets(capacity())).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.ironvault.disk.fluid_types", types, maxTypes()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public long usedUnits(ItemStack stack) {
        return super.usedUnits(stack) / DiskTier.BUCKET;
    }

    /** Millibuckets as buckets: "12", "12.5", "1,024". */
    public static String buckets(long millibuckets) {
        if (millibuckets % DiskTier.BUCKET == 0) return String.format("%,d", millibuckets / DiskTier.BUCKET);
        return String.format("%,.1f", millibuckets / (double) DiskTier.BUCKET);
    }
}
