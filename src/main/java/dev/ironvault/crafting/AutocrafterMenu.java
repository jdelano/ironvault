package dev.ironvault.crafting;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class AutocrafterMenu extends AbstractContainerMenu {
    public static final int PATTERN_X = 8;
    public static final int PATTERN_Y = 18;
    public static final int DISPLAY_X = 152;
    public static final int DISPLAY_Y = 18;
    public static final int BUTTON_CANCEL = 0;

    private final ContainerData data;
    private final @Nullable AutocrafterBlockEntity be;

    public AutocrafterMenu(int id, Inventory inventory, Container patterns, Container display, ContainerData data, @Nullable AutocrafterBlockEntity be) {
        super(ModMenus.AUTOCRAFTER.get(), id);
        this.data = data;
        this.be = be;
        for (int i = 0; i < AutocrafterBlockEntity.PATTERN_SLOTS; i++) {
            addSlot(new Slot(patterns, i, PATTERN_X + (i % 3) * 18, PATTERN_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AutocrafterBlockEntity.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addSlot(new Slot(display, 0, DISPLAY_X, DISPLAY_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public static AutocrafterMenu client(int id, Inventory inventory) {
        return new AutocrafterMenu(id, inventory, new SimpleContainer(AutocrafterBlockEntity.PATTERN_SLOTS), new SimpleContainer(1),
                new SimpleContainerData(7), null);
    }

    public boolean hasJob() {
        return data.get(0) >= 0;
    }

    public int amount() {
        return data.get(0);
    }

    public int step() {
        return data.get(1);
    }

    public int stepCount() {
        return data.get(2);
    }

    public int stepDone() {
        return data.get(3);
    }

    public int stepCrafts() {
        return data.get(4);
    }

    public int queueSize() {
        return data.get(5);
    }

    public int status() {
        return data.get(6);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_CANCEL) return false;
        if (be != null) be.cancelCurrent();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem() || slotIndex == AutocrafterBlockEntity.PATTERN_SLOTS) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        int playerStart = AutocrafterBlockEntity.PATTERN_SLOTS + 1;
        if (slotIndex < AutocrafterBlockEntity.PATTERN_SLOTS) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (AutocrafterBlockEntity.accepts(stack)) {
            moveItemStackTo(stack, 0, AutocrafterBlockEntity.PATTERN_SLOTS, false);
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
