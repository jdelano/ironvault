package dev.ironvault.crafting;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Nine processing pattern slots and the player's inventory. */
public class PatternProviderMenu extends AbstractContainerMenu {
    public static final int PATTERN_X = 62;
    public static final int PATTERN_Y = 18;

    private final @Nullable PatternProviderBlockEntity be;

    public PatternProviderMenu(int id, Inventory inventory, Container patterns, @Nullable PatternProviderBlockEntity be) {
        super(ModMenus.PATTERN_PROVIDER.get(), id);
        this.be = be;
        for (int i = 0; i < PatternProviderBlockEntity.PATTERN_SLOTS; i++) {
            addSlot(new Slot(patterns, i, PATTERN_X + (i % 3) * 18, PATTERN_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return PatternProviderBlockEntity.accepts(stack);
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
        return new PatternProviderMenu(id, inventory, new SimpleContainer(PatternProviderBlockEntity.PATTERN_SLOTS), null);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        int playerStart = PatternProviderBlockEntity.PATTERN_SLOTS;
        if (slotIndex < playerStart) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (PatternProviderBlockEntity.accepts(stack)) {
            moveItemStackTo(stack, 0, playerStart, false);
        } else {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || be.stillValid(player);
    }
}
