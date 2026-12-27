package dev.ironvault.workbench;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.menu.TextMenu;
import dev.ironvault.packet.MenuMessagePayload;
import dev.ironvault.setup.ModMenus;
import dev.ironvault.storage.DiskFilter;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The Disk Workbench window: the disk slot and the target slot, the player's inventory, then the filter's ghost slots
 * (a view of the disk's filter, or an AE2 cell's partition list, refreshed from the disk).
 */
public class DiskWorkbenchMenu extends AbstractContainerMenu implements TextMenu {
    public static final int DISK_X = 8;
    public static final int TARGET_X = 152;
    public static final int TOP_Y = 18;
    public static final int MODE_Y = 40;
    public static final int FILTER_X = 8;
    public static final int FILTER_Y = 59;
    public static final int TAGS_Y = 97;
    public static final int BUTTONS_Y = 113;
    public static final int MESSAGE_Y = 131;
    public static final int INVENTORY_Y = 155;

    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_EXACT = 1;
    public static final int BUTTON_FROM_CONTENTS = 2;
    public static final int BUTTON_CLEAR = 3;
    public static final int BUTTON_MOVE = 4;
    /** Cycle what it does with the top disk: move it to the disk beside it, empty it into the network, fill it from there. */
    public static final int BUTTON_IO = 5;

    /** The disk slot and the target slot come first; the filter slots start after the player's inventory. */
    public static final int FIRST_FILTER_SLOT = 2 + 36;

    private final Container media;
    private final SimpleContainer view = new SimpleContainer(DiskFilter.SLOTS);
    private final @Nullable DiskWorkbenchBlockEntity workbench;
    private Component message = Component.empty();
    /** The IO mode (0 move, 1 empty, 2 fill) and status, from the workbench. */
    private final net.minecraft.world.inventory.ContainerData data;

    public DiskWorkbenchMenu(int id, Inventory inventory, Container slots, @Nullable DiskWorkbenchBlockEntity workbench) {
        super(ModMenus.DISK_WORKBENCH.get(), id);
        this.media = slots;
        this.workbench = workbench;
        this.data = workbench == null ? new net.minecraft.world.inventory.SimpleContainerData(2) : new net.minecraft.world.inventory.ContainerData() {
            @Override
            public int get(int id) {
                return id == 0 ? workbench.ioMode().ordinal() : workbench.ioStatus();
            }

            @Override
            public void set(int id, int value) {
            }

            @Override
            public int getCount() {
                return 2;
            }
        };
        addDataSlots(data);
        addSlot(media(DiskWorkbenchBlockEntity.DISK, DISK_X));
        addSlot(media(DiskWorkbenchBlockEntity.TARGET, TARGET_X));
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        for (int i = 0; i < DiskFilter.SLOTS; i++) {
            addSlot(new Slot(view, i, FILTER_X + (i % 9) * 18, FILTER_Y + (i / 9) * 18) {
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
                    return editable();
                }
            });
        }
        refreshView();
    }

    private Slot media(int index, int x) {
        return new Slot(media, index, x, TOP_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DiskDriveBlockEntity.isMedia(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
    }

    public static DiskWorkbenchMenu client(int id, Inventory inventory) {
        return new DiskWorkbenchMenu(id, inventory, new SimpleContainer(2), null);
    }

    public ItemStack disk() {
        return media.getItem(DiskWorkbenchBlockEntity.DISK);
    }

    public ItemStack target() {
        return media.getItem(DiskWorkbenchBlockEntity.TARGET);
    }

    public DiskWorkbenchBlockEntity.IoMode ioMode() {
        DiskWorkbenchBlockEntity.IoMode[] modes = DiskWorkbenchBlockEntity.IoMode.values();
        return modes[Math.floorMod(data.get(0), modes.length)];
    }

    public int ioStatus() {
        return data.get(1);
    }

    /** Whether the disk in the top slot has a filter to set. */
    public boolean editable() {
        return DiskWorkbenchBlockEntity.editable(disk());
    }

    /** An Iron Vault disk (all settings) rather than an AE2 cell (an allow list only). */
    public boolean ironvaultDisk() {
        return disk().getItem() instanceof StorageDiskItem;
    }

    /** Partition entries of an AE2 cell past the ones the window shows. */
    public int hiddenEntries() {
        if (ironvaultDisk()) return 0;
        List<ItemStack> listed = DiskWorkbenchBlockEntity.listed(disk());
        int n = 0;
        for (int i = DiskFilter.SLOTS; i < listed.size(); i++) if (!listed.get(i).isEmpty()) n++;
        return n;
    }

    /** The filter slots follow the disk in the top slot. */
    private void refreshView() {
        List<ItemStack> listed = DiskWorkbenchBlockEntity.listed(disk());
        for (int i = 0; i < DiskFilter.SLOTS; i++) {
            ItemStack want = i < listed.size() ? listed.get(i) : ItemStack.EMPTY;
            if (!ItemStack.matches(view.getItem(i), want)) view.setItem(i, want.copy());
        }
    }

    @Override
    public void broadcastChanges() {
        refreshView();
        super.broadcastChanges();
    }

    public Component message() {
        return message;
    }

    public void setMessage(Component message) {
        this.message = message;
    }

    /** Lists a ghost stack in one filter slot (a click with it, or one dragged in from a recipe viewer). */
    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= DiskFilter.SLOTS || !editable()) return;
        ItemStack one = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        view.setItem(slot, one);
        if (workbench != null) workbench.setFilterSlot(slot, one);
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (workbench != null && field == 0) workbench.setTags(value);
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= FIRST_FILTER_SLOT && slotIndex < FIRST_FILTER_SLOT + DiskFilter.SLOTS) {
            setFilter(slotIndex - FIRST_FILTER_SLOT, getCarried());
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_IO) {
            if (workbench != null) workbench.cycleIoMode();
            return true;
        }
        if (id < BUTTON_MODE || id > BUTTON_MOVE) return false;
        if (workbench == null) return true; // client: the server does the work
        switch (id) {
            case BUTTON_MODE -> workbench.toggleWhitelist();
            case BUTTON_EXACT -> workbench.toggleExact();
            case BUTTON_FROM_CONTENTS -> workbench.filterFromContents();
            case BUTTON_CLEAR -> workbench.clearFilter();
            default -> {
                message = describe(workbench.moveContents());
                if (player instanceof ServerPlayer serverPlayer) PacketDistributor.sendToPlayer(serverPlayer, new MenuMessagePayload(containerId, message));
            }
        }
        return true;
    }

    /** A move's result in a few words, for the line under the filter. */
    static Component describe(DiskWorkbenchBlockEntity.MoveResult r) {
        return switch (r.outcome()) {
            case NO_DISK -> Component.translatable("gui.ironvault.workbench.move.no_disk").withStyle(ChatFormatting.DARK_RED);
            case SAME_DISK -> Component.translatable("gui.ironvault.workbench.move.same").withStyle(ChatFormatting.DARK_RED);
            case KINDS_DIFFER -> Component.translatable("gui.ironvault.workbench.move.kinds").withStyle(ChatFormatting.DARK_RED);
            case EMPTY -> Component.translatable("gui.ironvault.workbench.move.empty");
            case NOTHING_FIT -> Component.translatable("gui.ironvault.workbench.move.nothing_fit").withStyle(ChatFormatting.DARK_RED);
            case MOVED -> Component.translatable("gui.ironvault.workbench.move.done", amounts(r.items(), r.fluid()));
            case PARTLY -> Component.translatable("gui.ironvault.workbench.move.partly", amounts(r.items(), r.fluid()),
                    amounts(r.itemsLeft(), r.fluidLeft()));
        };
    }

    /** "640 items", "3 buckets", or both. */
    private static Component amounts(long items, long fluid) {
        Component itemText = Component.translatable("gui.ironvault.workbench.items", String.format("%,d", items));
        Component fluidText = Component.translatable("gui.ironvault.workbench.buckets", dev.ironvault.item.FluidDiskItem.buckets(fluid));
        if (fluid == 0) return itemText;
        if (items == 0) return fluidText;
        return Component.translatable("gui.ironvault.workbench.both", itemText, fluidText);
    }

    /** Shift-click: a disk goes to the top slot (or beside it, once that's taken); the workbench's disks go back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex >= FIRST_FILTER_SLOT) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (slotIndex < 2) {
            if (!moveItemStackTo(stack, 2, FIRST_FILTER_SLOT, true)) return ItemStack.EMPTY;
        } else if (!DiskDriveBlockEntity.isMedia(stack) || !moveItemStackTo(stack, 0, 2, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return workbench == null || workbench.stillValid(player);
    }
}
