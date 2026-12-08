package dev.ironvault.menu;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.setup.ModMenus;
import dev.ironvault.storage.StorageFilter;
import dev.ironvault.storage.TagFilter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The Disk Drive window shows its 10 disks with their fill bars, in two columns of five. The Advanced Disk Drive's
 * shows 20 in four columns, and has a second view with its settings (filter, exact match, void excess, priority).
 * Disk slots come first, then the player's inventory, then the nine filter ghost slots.
 */
public class DiskDriveMenu extends AbstractContainerMenu implements TextMenu {
    /** Item-area x of the first disk slot in each column; rows are 18 px apart starting at DISK_Y. */
    public static final int[] COLUMN_X = {15, 99};
    public static final int[] ADVANCED_COLUMN_X = {15, 55, 95, 135};
    public static final int ROWS = 5;
    public static final int DISK_Y = 19;
    public static final int FILTER_X = 8;
    public static final int FILTER_Y = 55;
    public static final int TAGS_Y = 75;
    public static final int INVENTORY_Y = 143;
    public static final int ADVANCED_INVENTORY_Y = 160;

    public static final int BUTTON_SHOW_DISKS = 0;
    public static final int BUTTON_SHOW_SETTINGS = 1;
    public static final int BUTTON_TOGGLE_MODE = 2;
    public static final int BUTTON_TOGGLE_EXACT = 3;
    public static final int BUTTON_TOGGLE_VOID = 4;
    public static final int BUTTON_PRIORITY_MINUS_10 = 5;
    public static final int BUTTON_PRIORITY_MINUS_1 = 6;
    public static final int BUTTON_PRIORITY_PLUS_1 = 7;
    public static final int BUTTON_PRIORITY_PLUS_10 = 8;
    public static final int BUTTON_CLEAR = 9;

    private final Container disks;
    private final Container filter;
    private final ContainerData data;
    private final @Nullable DiskDriveBlockEntity drive;
    private final boolean advanced;
    private final int diskSlots;
    private final int firstFilterSlot;
    private final String tags;
    /** Which view is showing; the server follows the client's choice so shift-clicks go to the right place. */
    private boolean settings;

    public DiskDriveMenu(int id, Inventory inventory, Container disks, Container filter, ContainerData data,
                         @Nullable DiskDriveBlockEntity drive, boolean advanced, String tags) {
        super(ModMenus.DISK_DRIVE.get(), id);
        this.disks = disks;
        this.filter = filter;
        this.data = data;
        this.drive = drive;
        this.advanced = advanced;
        this.tags = tags;
        diskSlots = advanced ? DiskDriveBlockEntity.ADVANCED_SLOTS : DiskDriveBlockEntity.SLOTS;
        firstFilterSlot = diskSlots + 36;
        for (int i = 0; i < diskSlots; i++) {
            addSlot(new Slot(disks, i, diskX(i, advanced), DISK_Y + diskRow(i, advanced) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof StorageDiskItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean isActive() {
                    return !settings;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, advanced ? ADVANCED_INVENTORY_Y : INVENTORY_Y);
        for (int i = 0; i < StorageFilter.SLOTS; i++) {
            addSlot(new Slot(filter, i, FILTER_X + i * 18, FILTER_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean isActive() {
                    return settings;
                }
            });
        }
        addDataSlots(data);
    }

    public static DiskDriveMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        boolean advanced = buf.readBoolean();
        return new DiskDriveMenu(id, inventory, new SimpleContainer(DiskDriveBlockEntity.ADVANCED_SLOTS), new SimpleContainer(StorageFilter.SLOTS),
                new SimpleContainerData(DiskDriveBlockEntity.DATA_COUNT), null, advanced, buf.readUtf(TagFilter.MAX_LENGTH));
    }

    /**
     * Where a disk slot sits. The window lines up with the front: a plain drive's slots run down the left column
     * then the right, like its bays; an advanced drive's go in pairs across two columns, each pair one bay.
     */
    private static int diskX(int slot, boolean advanced) {
        if (!advanced) return COLUMN_X[slot / ROWS];
        int bay = DiskDriveBlockEntity.bay(slot, true);
        return ADVANCED_COLUMN_X[(bay / ROWS) * 2 + slot % 2];
    }

    private static int diskRow(int slot, boolean advanced) {
        return DiskDriveBlockEntity.bay(slot, advanced) % ROWS;
    }

    public boolean isAdvanced() {
        return advanced;
    }

    /** How many disk slots the window has: 10, or 20 for the advanced drive. */
    public int diskSlots() {
        return diskSlots;
    }

    public int inventoryY() {
        return advanced ? ADVANCED_INVENTORY_Y : INVENTORY_Y;
    }

    public int firstFilterSlot() {
        return firstFilterSlot;
    }

    public boolean showsSettings() {
        return settings;
    }

    /** The tag and mod filter when the window opened. */
    public String tags() {
        return tags;
    }

    public boolean isWhitelist() {
        return data.get(0) != 0;
    }

    public int priority() {
        return data.get(1) - DiskDriveBlockEntity.MAX_PRIORITY;
    }

    public boolean isExact() {
        return data.get(2) != 0;
    }

    public boolean voidsExcess() {
        return data.get(3) != 0;
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (drive != null && field == 0) drive.filter().setTags(value);
    }

    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= StorageFilter.SLOTS) return;
        filter.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= firstFilterSlot && slotIndex < firstFilterSlot + StorageFilter.SLOTS) {
            if (settings) setFilter(slotIndex - firstFilterSlot, getCarried());
            return;
        }
        if (settings && slotIndex >= 0 && slotIndex < diskSlots) return;
        super.clicked(slotIndex, buttonNum, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!advanced) return false;
        if (id == BUTTON_SHOW_DISKS || id == BUTTON_SHOW_SETTINGS) {
            settings = id == BUTTON_SHOW_SETTINGS;
            return true;
        }
        if (drive == null) return id >= 0 && id <= BUTTON_CLEAR; // client: predicted, server applies
        switch (id) {
            case BUTTON_TOGGLE_MODE -> drive.filter().toggleWhitelist();
            case BUTTON_TOGGLE_EXACT -> drive.filter().toggleExact();
            case BUTTON_TOGGLE_VOID -> drive.filter().toggleVoid();
            case BUTTON_PRIORITY_MINUS_10 -> drive.addPriority(-10);
            case BUTTON_PRIORITY_MINUS_1 -> drive.addPriority(-1);
            case BUTTON_PRIORITY_PLUS_1 -> drive.addPriority(1);
            case BUTTON_PRIORITY_PLUS_10 -> drive.addPriority(10);
            case BUTTON_CLEAR -> drive.filter().clear();
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Disks view: shift-click moves disks in and out. Settings view: shift-clicking an inventory item lists it. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex >= firstFilterSlot) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        int drive = diskSlots;
        if (settings) {
            if (slotIndex < drive) return ItemStack.EMPTY;
            int free = -1;
            for (int i = 0; i < StorageFilter.SLOTS; i++) {
                ItemStack f = filter.getItem(i);
                if (ItemStack.isSameItemSameComponents(f, stack)) return ItemStack.EMPTY;
                if (f.isEmpty() && free < 0) free = i;
            }
            if (free >= 0) setFilter(free, stack);
            return ItemStack.EMPTY;
        }
        ItemStack original = stack.copy();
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
