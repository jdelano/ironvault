package dev.ironvault.item;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.ChemicalDiskInventory;
import dev.ironvault.storage.ChemicalDiskSavedData;
import dev.ironvault.storage.Chemicals;
import dev.ironvault.storage.DiskKind;
import dev.ironvault.storage.DiskTier;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A storage disk for Mekanism chemicals (gases, infusion types, pigments, slurries): a Chemical Disk Housing with a
 * storage chip. It holds as many buckets of chemicals as a fluid disk of its tier holds of fluids.
 */
public class ChemicalDiskItem extends StorageDiskItem {
    public ChemicalDiskItem(Properties properties, DiskTier tier, Supplier<? extends Item> chip) {
        super(properties, tier, chip);
    }

    @Override
    public DiskKind kind() {
        return DiskKind.CHEMICAL;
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
        return ModItems.CHEMICAL_DISK_HOUSING.get();
    }

    @Override
    protected long storedTotal(MinecraftServer server, UUID id) {
        ChemicalDiskInventory inv = ChemicalDiskSavedData.get(server).find(id);
        return inv == null ? 0 : inv.total();
    }

    @Override
    protected void forget(MinecraftServer server, UUID id) {
        ChemicalDiskSavedData.get(server).remove(id);
    }

    @Override
    public void usageLines(ItemStack stack, Consumer<Component> builder) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        long used = usage == null ? 0 : usage.used();
        int types = usage == null ? 0 : usage.types();
        builder.accept(Component.translatable("tooltip.ironvault.disk.buckets", FluidDiskItem.buckets(used), FluidDiskItem.buckets(capacity()))
                .withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.ironvault.disk.chemical_types", types, maxTypes()).withStyle(ChatFormatting.GRAY));
        if (!Chemicals.available()) builder.accept(Component.translatable("tooltip.ironvault.disk.needs_mekanism").withStyle(ChatFormatting.RED));
    }

    @Override
    public long usedUnits(ItemStack stack) {
        return super.usedUnits(stack) / DiskTier.BUCKET;
    }
}
