package dev.ironvault.item;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.DiskInventory;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.DiskTier;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class StorageDiskItem extends Item {
    private final DiskTier tier;
    private final Supplier<? extends Item> chip;

    public StorageDiskItem(Properties properties, DiskTier tier, Supplier<? extends Item> chip) {
        super(properties);
        this.tier = tier;
        this.chip = chip;
    }

    public DiskTier tier() {
        return tier;
    }

    /** Fraction of item capacity used, from the summary the drive keeps on the stack. */
    public static double fillFraction(ItemStack stack) {
        if (!(stack.getItem() instanceof StorageDiskItem disk)) return 0;
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        if (usage == null) return 0;
        double items = (double) usage.used() / disk.tier.capacity();
        double types = (double) usage.types() / disk.tier.maxTypes();
        return Math.max(items, types);
    }

    /** Sneak-use an empty disk to take it apart into its housing and storage chip. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id != null) {
            DiskInventory inv = DiskSavedData.get(serverLevel.getServer()).find(id);
            if (inv != null && inv.total() > 0) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.disk.not_empty").withStyle(ChatFormatting.YELLOW));
                return InteractionResult.FAIL;
            }
            DiskSavedData.get(serverLevel.getServer()).remove(id);
        }
        player.setItemInHand(hand, new ItemStack(ModItems.DISK_HOUSING.get()));
        ItemStack chipStack = new ItemStack(chip.get());
        if (!player.getInventory().add(chipStack)) player.drop(chipStack, false);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);
        return InteractionResult.SUCCESS;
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
