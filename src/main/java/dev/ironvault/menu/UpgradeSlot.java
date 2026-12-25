package dev.ironvault.menu;

import dev.ironvault.item.UpgradeItem;
import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Holds one upgrade card of an accepted type. */
public class UpgradeSlot extends Slot {
    private final Predicate<UpgradeItem.Type> accepts;

    public UpgradeSlot(Container container, int index, int x, int y, Predicate<UpgradeItem.Type> accepts) {
        super(container, index, x, y);
        this.accepts = accepts;
    }

    /**
     * Shift-click behaviour for upgrade cards: puts one card into every free slot that accepts it,
     * until the stack runs out. The caller must not send leftover cards anywhere else.
     */
    public static void distribute(ItemStack stack, java.util.List<net.minecraft.world.inventory.Slot> slots, int from, int to) {
        for (int i = from; i < to && !stack.isEmpty(); i++) {
            net.minecraft.world.inventory.Slot slot = slots.get(i);
            if (slot instanceof UpgradeSlot && !slot.hasItem() && slot.mayPlace(stack)) {
                slot.setByPlayer(stack.split(1));
            }
        }
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        // The device's own container has the last word (how many of a card it can use)
        return stack.getItem() instanceof UpgradeItem u && accepts.test(u.type()) && UpgradeItem.roomFor(container, getContainerSlot(), u.type())
                && container.canPlaceItem(getContainerSlot(), stack);
    }

    /** The card types this slot takes, for the hints in an empty slot. */
    public boolean accepts(UpgradeItem.Type type) {
        return accepts.test(type);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
