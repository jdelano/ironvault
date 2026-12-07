package dev.ironvault.menu;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class DiskDriveMenu extends AbstractContainerMenu {
    /** Item-area x of the first disk slot in each column; rows are 18 px apart starting at DISK_Y. */
    public static final int[] COLUMN_X = {15, 99};
    public static final int DISK_Y = 19;
    public static final int INVENTORY_Y = 125;
    private final Container disks;

    public DiskDriveMenu(int id, Inventory inventory, Container disks) {
        super(ModMenus.DISK_DRIVE.get(), id);
        this.disks = disks;
        for (int i = 0; i < DiskDriveBlockEntity.SLOTS; i++) {
            addSlot(new Slot(disks, i, COLUMN_X[i / 4], DISK_Y + (i % 4) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof StorageDiskItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
    }

    public static DiskDriveMenu client(int id, Inventory inventory) {
        return new DiskDriveMenu(id, inventory, new SimpleContainer(DiskDriveBlockEntity.SLOTS));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int drive = DiskDriveBlockEntity.SLOTS;
        if (slotIndex < drive) {
            if (!moveItemStackTo(stack, drive, drive + 36, true)) return ItemStack.EMPTY;
        } else if (!(stack.getItem() instanceof StorageDiskItem) || !moveItemStackTo(stack, 0, drive, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return disks.stillValid(player);
    }
}
