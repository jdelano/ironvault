package dev.ironvault.menu;

import dev.ironvault.block.entity.TransferBlockEntity;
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
    public static final int BUTTON_TOGGLE_MODE = 0;
    public static final int BUTTON_CLEAR = 1;

    private final Container filter;
    private final ContainerData data;
    private final boolean importer;
    private final @Nullable TransferBlockEntity be;

    public TransferMenu(int id, Inventory inventory, Container filter, ContainerData data, boolean importer, @Nullable TransferBlockEntity be) {
        super(ModMenus.TRANSFER.get(), id);
        this.filter = filter;
        this.data = data;
        this.importer = importer;
        this.be = be;
        for (int i = 0; i < TransferBlockEntity.FILTER_SLOTS; i++) {
            addSlot(new GhostSlot(filter, i, FILTER_X + i * 18, FILTER_Y));
        }
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public static TransferMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new TransferMenu(id, inventory, new SimpleContainer(TransferBlockEntity.FILTER_SLOTS), new SimpleContainerData(1), buf.readBoolean(), null);
    }

    public boolean isImporter() {
        return importer;
    }

    public boolean isWhitelist() {
        return data.get(0) != 0;
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < TransferBlockEntity.FILTER_SLOTS) {
            ItemStack carried = getCarried();
            filter.setItem(slotIndex, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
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
        if (slotIndex < TransferBlockEntity.FILTER_SLOTS) return ItemStack.EMPTY;
        ItemStack stack = slots.get(slotIndex).getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int free = -1;
        for (int i = 0; i < TransferBlockEntity.FILTER_SLOTS; i++) {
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
