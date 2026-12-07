package dev.ironvault.menu;

import dev.ironvault.bus.TransferPart;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.setup.ModMenus;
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

/** Filter screen for the Importer and Exporter. Filter slots hold "ghost" copies: nothing is consumed. */
public class TransferMenu extends AbstractContainerMenu {
    public static final int FILTER_X = 8;
    public static final int FILTER_Y = 40;
    /** Upgrade slots sit in a side panel to the right of the main window. */
    public static final int UPGRADE_X = 184;
    public static final int UPGRADE_Y = 8;
    public static final int UPGRADE_START = TransferPart.FILTER_SLOTS;
    public static final int PLAYER_START = UPGRADE_START + UpgradeItem.SLOTS;
    public static final int BUTTON_TOGGLE_MODE = 0;
    public static final int BUTTON_CLEAR = 1;

    private final Container filter;
    private final ContainerData data;
    private final boolean importer;
    private final @Nullable TransferPart be;

    public TransferMenu(int id, Inventory inventory, Container filter, Container upgrades, ContainerData data, boolean importer, @Nullable TransferPart be) {
        super(ModMenus.TRANSFER.get(), id);
        this.filter = filter;
        this.data = data;
        this.importer = importer;
        this.be = be;
        for (int i = 0; i < TransferPart.FILTER_SLOTS; i++) {
            addSlot(new GhostSlot(filter, i, FILTER_X + i * 18, FILTER_Y));
        }
        for (int i = 0; i < UpgradeItem.SLOTS; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18, t -> !t.forWireless()));
        }
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public static TransferMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new TransferMenu(id, inventory, new SimpleContainer(TransferPart.FILTER_SLOTS), new SimpleContainer(UpgradeItem.SLOTS),
                new SimpleContainerData(2), buf.readBoolean(), null);
    }

    public boolean isImporter() {
        return importer;
    }

    public int status() {
        return data.get(1);
    }

    public boolean isWhitelist() {
        return data.get(0) != 0;
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < TransferPart.FILTER_SLOTS) {
            ItemStack carried = getCarried();
            filter.setItem(slotIndex, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    /** Sets a filter slot to a one-item copy of {@code stack} (or clears it). */
    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= TransferPart.FILTER_SLOTS) return;
        filter.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_MODE && importer) {
            data.set(0, isWhitelist() ? 0 : 1);
            return true;
        }
        if (id == BUTTON_CLEAR) {
            for (int i = 0; i < filter.getContainerSize(); i++) filter.setItem(i, ItemStack.EMPTY);
            return true;
        }
        return false;
    }

    /** Shift-clicking an inventory item adds it to the filter. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < TransferPart.FILTER_SLOTS) return ItemStack.EMPTY;
        Slot clicked = slots.get(slotIndex);
        ItemStack stack = clicked.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (slotIndex < PLAYER_START) {
            // Upgrade card back to the inventory
            moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true);
            clicked.setChanged();
            return ItemStack.EMPTY;
        }
        if (stack.getItem() instanceof UpgradeItem) {
            // Cards fill every free compatible upgrade slot; they never become filter entries.
            UpgradeSlot.distribute(stack, slots, UPGRADE_START, PLAYER_START);
            clicked.setChanged();
            return ItemStack.EMPTY;
        }
        int free = -1;
        for (int i = 0; i < TransferPart.FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (ItemStack.isSameItem(f, stack)) return ItemStack.EMPTY;
            if (f.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) filter.setItem(free, stack.copyWithCount(1));
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || be.stillValid(player);
    }

    private static class GhostSlot extends Slot {
        GhostSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
