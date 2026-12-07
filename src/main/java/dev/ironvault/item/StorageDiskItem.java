package dev.ironvault.item;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskTier;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public class StorageDiskItem extends Item {
    private final DiskTier tier;

    public StorageDiskItem(Properties properties, DiskTier tier) {
        super(properties);
        this.tier = tier;
    }

    public DiskTier tier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        long used = usage == null ? 0 : usage.used();
        int types = usage == null ? 0 : usage.types();
        builder.accept(Component.translatable("tooltip.ironvault.disk.items", String.format("%,d", used), String.format("%,d", tier.capacity()))
                .withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.ironvault.disk.types", types, tier.maxTypes()).withStyle(ChatFormatting.GRAY));
    }
}
