package dev.ironvault.item;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.DiskTier;
import dev.ironvault.storage.EnergyDiskSavedData;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * An FE disk: an FE Disk Housing with a storage chip. In a Disk Drive it stores FE for the network: FE the Power Cells
 * can't take charges it, and Pattern Providers and Interfaces with an FE Card power their machines from it. Its charge
 * is kept by disk id (see {@link EnergyDiskSavedData}); the drive copies it onto the stack for the tooltip.
 */
public class EnergyDiskItem extends Item {
    private final DiskTier tier;
    private final Supplier<? extends Item> chip;

    public EnergyDiskItem(Properties properties, DiskTier tier, Supplier<? extends Item> chip) {
        super(properties);
        this.tier = tier;
        this.chip = chip;
    }

    public DiskTier tier() {
        return tier;
    }

    public long capacity() {
        return tier.energyCapacity();
    }

    /** FE on the disk as the drive last wrote it on the stack (what clients see). */
    public static long shownEnergy(ItemStack stack) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        return usage == null ? 0 : usage.used();
    }

    public static double fillFraction(ItemStack stack) {
        return stack.getItem() instanceof EnergyDiskItem disk ? (double) shownEnergy(stack) / disk.capacity() : 0;
    }

    /** "1.5M", "250k", "16G": FE amounts short enough for a drive window. */
    public static String shortFe(long fe) {
        if (fe >= 1_000_000_000L) return trim(fe / 1e9) + "G";
        if (fe >= 1_000_000L) return trim(fe / 1e6) + "M";
        if (fe >= 1_000L) return trim(fe / 1e3) + "k";
        return Long.toString(fe);
    }

    private static String trim(double v) {
        String s = v >= 100 ? String.format("%.0f", Math.floor(v)) : String.format("%.1f", Math.floor(v * 10) / 10);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.ironvault.disk.energy", String.format("%,d", shownEnergy(stack)),
                String.format("%,d", capacity())).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return shownEnergy(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * (float) Math.min(1, fillFraction(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xE6332A;
    }

    /** Sneak-use on a Disk Drive to put it straight in. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        InteractionResult result = QuickInsertTarget.use(context);
        return result != null ? result : InteractionResult.FAIL;
    }

    /** Sneak-use an empty disk in the air to take it apart into its housing and storage chip. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id != null) {
            EnergyDiskSavedData data = EnergyDiskSavedData.get(serverLevel.getServer());
            if (data.get(id) > 0) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.disk.not_empty").withStyle(ChatFormatting.YELLOW));
                return InteractionResult.FAIL;
            }
            data.remove(id);
        }
        player.setItemInHand(hand, new ItemStack(ModItems.ENERGY_DISK_HOUSING.get()));
        ItemStack chipStack = new ItemStack(chip.get());
        if (!player.getInventory().add(chipStack)) player.drop(chipStack, false);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);
        return InteractionResult.SUCCESS;
    }
}
