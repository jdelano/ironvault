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

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.getItem() instanceof UpgradeItem u && accepts.test(u.type());
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
