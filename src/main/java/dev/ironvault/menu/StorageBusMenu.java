package dev.ironvault.menu;

import dev.ironvault.bus.StorageBusPart;
import dev.ironvault.setup.ModMenus;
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

/** Settings for a Storage Bus: filter (ghost slots), filter mode, priority, access mode and limit. */
public class StorageBusMenu extends AbstractContainerMenu implements TextMenu {
    public static final int FILTER_X = 8;
    public static final int FILTER_Y = 58;
    public static final int BUTTON_TOGGLE_MODE = 0;
    public static final int BUTTON_CYCLE_ACCESS = 1;
    public static final int BUTTON_PRIORITY_MINUS_10 = 2;
    public static final int BUTTON_PRIORITY_MINUS_1 = 3;
    public static final int BUTTON_PRIORITY_PLUS_1 = 4;
    public static final int BUTTON_PRIORITY_PLUS_10 = 5;
    public static final int BUTTON_CLEAR = 6;
    public static final int TAGS_Y = 92;
    public static final int LIMIT_Y = 110;
    public static final int INVENTORY_Y = 142;
    public static final int FIELD_TAGS = 0;
    public static final int FIELD_LIMIT = 1;

    private final Container filter;
    private final ContainerData data;
    private final @Nullable StorageBusPart part;
    private final String tags;
    private final int limit;

    public StorageBusMenu(int id, Inventory inventory, Container filter, ContainerData data, @Nullable StorageBusPart part, String tags,
                          int limit) {
        super(ModMenus.STORAGE_BUS.get(), id);
        this.filter = filter;
        this.data = data;
        this.part = part;
        this.tags = tags;
        this.limit = limit;
        for (int i = 0; i < StorageBusPart.FILTER_SLOTS; i++) {
            addSlot(new Slot(filter, i, FILTER_X + i * 18, FILTER_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public static StorageBusMenu client(int id, Inventory inventory, net.minecraft.network.RegistryFriendlyByteBuf buf) {
        return new StorageBusMenu(id, inventory, new SimpleContainer(StorageBusPart.FILTER_SLOTS), new SimpleContainerData(3), null,
                buf.readUtf(dev.ironvault.storage.TagFilter.MAX_LENGTH), buf.readVarInt());
    }

    /** The tag and mod filter when the window opened. */
    public String tags() {
        return tags;
    }

    /** The limit when the window opened (0: none). */
    public int limit() {
        return limit;
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (part == null) return;
        if (field == FIELD_TAGS) part.setTags(value);
        if (field == FIELD_LIMIT) {
            int n;
            try {
                n = value.isBlank() ? 0 : Integer.parseInt(value.trim());
            } catch (NumberFormatException e) {
                n = StorageBusPart.MAX_LIMIT;
            }
            part.setLimit(n);
        }
    }

    public boolean isWhitelist() {
        return data.get(0) != 0;
    }

    public int priority() {
        return data.get(1) - StorageBusPart.MAX_PRIORITY;
    }

    public StorageBusPart.Access access() {
        return StorageBusPart.Access.values()[Math.floorMod(data.get(2), StorageBusPart.Access.values().length)];
    }

    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= StorageBusPart.FILTER_SLOTS) return;
        filter.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < StorageBusPart.FILTER_SLOTS) {
            setFilter(slotIndex, getCarried());
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (part == null) return id >= 0 && id <= BUTTON_CLEAR; // client: predicted, server applies
        switch (id) {
            case BUTTON_TOGGLE_MODE -> part.toggleWhitelist();
            case BUTTON_CYCLE_ACCESS -> part.cycleAccess();
            case BUTTON_PRIORITY_MINUS_10 -> part.addPriority(-10);
            case BUTTON_PRIORITY_MINUS_1 -> part.addPriority(-1);
            case BUTTON_PRIORITY_PLUS_1 -> part.addPriority(1);
            case BUTTON_PRIORITY_PLUS_10 -> part.addPriority(10);
            case BUTTON_CLEAR -> {
                for (int i = 0; i < filter.getContainerSize(); i++) filter.setItem(i, ItemStack.EMPTY);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Shift-clicking an inventory item adds it to the filter. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < StorageBusPart.FILTER_SLOTS) return ItemStack.EMPTY;
        ItemStack stack = slots.get(slotIndex).getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int free = -1;
        for (int i = 0; i < StorageBusPart.FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (ItemStack.isSameItem(f, stack)) return ItemStack.EMPTY;
            if (f.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) filter.setItem(free, stack.copyWithCount(1));
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return part == null || part.stillValid(player);
    }
}
