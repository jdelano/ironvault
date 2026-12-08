package dev.ironvault.block;

import dev.ironvault.bus.CableBusBlock;
import dev.ironvault.bus.CableBusBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * A device a disk or upgrade card can be sneak-used on to put it straight in, without opening the device's
 * screen: Disk Drives and Vault Chests take disks, Autocrafters take memory disks (and, Advanced ones, Stack
 * and Speed Upgrades), Antennas, Wireless Hubs, Importers and Exporters take the cards their screens take.
 */
public interface QuickInsertTarget {
    /** What happened to a sneak-used item. */
    enum Result {
        /** One went in. */
        INSERTED,
        /** It goes here, but every slot it could go in is full. */
        FULL,
        /** This device doesn't take it. */
        REFUSED
    }

    /** Server side: puts one of {@code stack} in if it fits (taking it from the stack). */
    Result quickInsert(ItemStack stack, Player player);

    /** The device's name, for "no room" messages. */
    Component quickInsertName();

    /** A message for {@link Result#REFUSED}, if the device has something more useful to say than the default. */
    default @Nullable Component refusal(ItemStack stack) {
        return null;
    }

    /**
     * Puts one of {@code stack} into the first slot of {@code container} that takes it: a slot already holding
     * the same item with room to spare first, then an empty one. Respects the container's own per-slot rules.
     */
    static Result insertOne(Container container, ItemStack stack) {
        boolean anySlot = false;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (!container.canPlaceItem(i, stack)) continue;
            anySlot = true;
            ItemStack existing = container.getItem(i);
            int max = Math.min(container.getMaxStackSize(), stack.getMaxStackSize());
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < max) {
                existing.grow(1);
                stack.shrink(1);
                container.setChanged();
                return Result.INSERTED;
            }
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).isEmpty() && container.canPlaceItem(i, stack)) {
                container.setItem(i, stack.split(1));
                return Result.INSERTED;
            }
        }
        return anySlot ? Result.FULL : Result.REFUSED;
    }

    /** The target at a sneak-used position: the block entity, or for a cable the part that was clicked. */
    static @Nullable QuickInsertTarget at(UseOnContext context) {
        BlockEntity be = context.getLevel().getBlockEntity(context.getClickedPos());
        if (be instanceof CableBusBlockEntity bus) {
            var c = CableBusBlock.pick(bus, bus.getBlockState(), context.getClickLocation());
            if (c != null && c.kind() == CableBusBlock.Component.Kind.PART && c.side() != null
                    && bus.getPart(c.side()) instanceof QuickInsertTarget part) {
                return part;
            }
            return null;
        }
        return be instanceof QuickInsertTarget target ? target : null;
    }

    /**
     * Handles a sneak-use of a disk or card on a block: puts it in if the block (or clicked part) takes it,
     * saying why not otherwise. Returns null when there's no device there at all, so the caller decides.
     */
    public static @Nullable InteractionResult use(UseOnContext context) {
        QuickInsertTarget target = at(context);
        if (target == null) return null;
        Level level = context.getLevel();
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;
        ItemStack stack = context.getItemInHand();
        Result result = target.quickInsert(stack, player);
        switch (result) {
            case INSERTED -> level.playSound(null, context.getClickedPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.2f);
            case FULL -> player.sendOverlayMessage(Component.translatable("message.ironvault.quick_insert.full", target.quickInsertName())
                    .withStyle(ChatFormatting.YELLOW));
            case REFUSED -> {
                Component why = target.refusal(stack);
                player.sendOverlayMessage((why != null ? why : Component.translatable("message.ironvault.quick_insert.refused",
                        target.quickInsertName(), stack.getHoverName())).copy().withStyle(ChatFormatting.YELLOW));
            }
        }
        return result == Result.INSERTED ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
