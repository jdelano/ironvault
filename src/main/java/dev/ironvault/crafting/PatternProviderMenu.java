package dev.ironvault.crafting;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/** Nine processing pattern slots and the player's inventory. */
public class PatternProviderMenu extends AbstractContainerMenu {
    public static final int PATTERN_X = 62;
    public static final int PATTERN_Y = 18;

    /** Server side: whether the provider (block or part) is still there and in reach. */
    private final @Nullable Predicate<Player> valid;

    public PatternProviderMenu(int id, Inventory inventory, Container patterns, @Nullable Predicate<Player> valid) {
        super(ModMenus.PATTERN_PROVIDER.get(), id);
        this.valid = valid;
        for (int i = 0; i < PatternProviderLogic.PATTERN_SLOTS; i++) {
            addSlot(new Slot(patterns, i, PATTERN_X + (i % 3) * 18, PATTERN_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return PatternProviderLogic.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, 84);
    }

    public static PatternProviderMenu client(int id, Inventory inventory) {
        return new PatternProviderMenu(id, inventory, new SimpleContainer(PatternProviderLogic.PATTERN_SLOTS), null);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        int playerStart = PatternProviderLogic.PATTERN_SLOTS;
        if (slotIndex < playerStart) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (PatternProviderLogic.accepts(stack)) {
            moveItemStackTo(stack, 0, playerStart, false);
        } else {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return valid == null || valid.test(player);
    }
}
