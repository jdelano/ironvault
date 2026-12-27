package dev.ironvault.item;

import net.minecraft.world.item.context.UseOnContext;
import dev.ironvault.block.QuickInsertTarget;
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
import net.minecraft.server.MinecraftServer;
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

    /** What the disk stores: items, fluids or chemicals. */
    public dev.ironvault.storage.DiskKind kind() {
        return dev.ironvault.storage.DiskKind.ITEM;
    }

    /** Whether this disk stores fluids instead of items. */
    public final boolean isFluid() {
        return kind() == dev.ironvault.storage.DiskKind.FLUID;
    }

    /** Capacity in items (millibuckets for fluid disks). */
    public long capacity() {
        return tier.capacity();
    }

    public int maxTypes() {
        return tier.maxTypes();
    }

    /** The empty housing left when the disk is taken apart. */
    protected Item housing() {
        return ModItems.DISK_HOUSING.get();
    }

    /** Total stored on the disk with this id (0 if it has never been used). */
    protected long storedTotal(MinecraftServer server, UUID id) {
        DiskInventory inv = DiskSavedData.get(server).find(id);
        return inv == null ? 0 : inv.total();
    }

    /** Forgets an empty disk's contents record. */
    protected void forget(MinecraftServer server, UUID id) {
        DiskSavedData.get(server).remove(id);
    }

    /** Fraction of capacity used, from the summary the drive keeps on the stack. */
    public static double fillFraction(ItemStack stack) {
        if (!(stack.getItem() instanceof StorageDiskItem disk)) return 0;
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        if (usage == null) return 0;
        double amount = (double) usage.used() / disk.capacity();
        double types = (double) usage.types() / disk.maxTypes();
        return Math.max(amount, types);
    }

    /**
     * Sneak-use on a Disk Drive, Vault Chest or Autocrafter to put the disk straight in. On any other block it
     * does nothing, so a disk only comes apart when sneak-used in the air (see {@link #use}).
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        InteractionResult result = QuickInsertTarget.use(context);
        return result != null ? result : InteractionResult.FAIL;
    }

    /** Sneak-use an empty disk in the air (pointing at no block) to take it apart into its housing and storage chip. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id != null) {
            if (storedTotal(serverLevel.getServer(), id) > 0) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.disk.not_empty").withStyle(ChatFormatting.YELLOW));
                return InteractionResult.FAIL;
            }
            forget(serverLevel.getServer(), id);
        }
        player.setItemInHand(hand, new ItemStack(housing()));
        ItemStack chipStack = new ItemStack(chip.get());
        if (!player.getInventory().add(chipStack)) player.drop(chipStack, false);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        usageLines(stack, builder);
        filterLine(stack, builder);
    }

    /** "Filter: allows 3 items, #c:ores" when the disk has its own filter (set in a Disk Workbench). */
    public static void filterLine(ItemStack stack, Consumer<Component> builder) {
        dev.ironvault.storage.DiskFilter filter = dev.ironvault.storage.DiskFilter.of(stack);
        if (filter.isEmpty()) return;
        String key = filter.whitelist() ? "tooltip.ironvault.disk.filter.allow" : "tooltip.ironvault.disk.filter.block";
        Component what = filter.tagText().isBlank() ? Component.translatable("tooltip.ironvault.disk.filter.entries", filter.count())
                : Component.translatable("tooltip.ironvault.disk.filter.entries_tags", filter.count(), filter.tagText().trim());
        builder.accept(Component.translatable(key, what).withStyle(ChatFormatting.DARK_AQUA));
    }

    /** "Items: 120 / 1,024" and "Types: 3 / 63" (buckets and fluids for fluid disks), in gray. */
    public void usageLines(ItemStack stack, Consumer<Component> builder) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        long used = usage == null ? 0 : usage.used();
        int types = usage == null ? 0 : usage.types();
        builder.accept(Component.translatable("tooltip.ironvault.disk.items", String.format("%,d", used), String.format("%,d", tier.capacity()))
                .withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.ironvault.disk.types", types, tier.maxTypes()).withStyle(ChatFormatting.GRAY));
    }

    /** Used space in item units (a bucket of fluid counts as one item), for drive-wide totals. */
    public long usedUnits(ItemStack stack) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        return usage == null ? 0 : usage.used();
    }
}
