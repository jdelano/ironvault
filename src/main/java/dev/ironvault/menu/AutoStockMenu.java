package dev.ironvault.menu;

import dev.ironvault.item.AutoStockList;
import dev.ironvault.item.TerminalSlot;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A wireless terminal's Auto-stock list: {@link AutoStockList#SIZE} ghost slots for the items to keep, each with its
 * amount (typed in the field under the grid, or changed with the mouse wheel), and whether what's over those amounts
 * goes back to the network. Everything is kept on the terminal, which stays put while this is open.
 */
public class AutoStockMenu extends AbstractContainerMenu implements TextMenu {
    public static final int WIDTH = 176;
    public static final int GRID_X = 8;
    public static final int GRID_Y = 30;
    public static final int COLUMNS = 9;
    public static final int AMOUNT_Y = 72;
    public static final int EXTRAS_Y = 88;
    public static final int INVENTORY_Y = 118;
    public static final int BUTTON_EXTRAS = 0;
    /** Mouse wheel on an entry: BUTTON_STEP + entry * 4 + (0: -1, 1: +1, 2: - a stack, 3: + a stack). */
    public static final int BUTTON_STEP = 100;

    private final @Nullable TerminalSlot slot;
    private final @Nullable WirelessTerminalItem item;
    /** The terminal's inventory slot, which can't be clicked while this is open (-1 if it isn't in the inventory). */
    private final int terminalSlot;
    private final SimpleContainer items = new SimpleContainer(AutoStockList.SIZE);
    private final int[] amounts = new int[AutoStockList.SIZE];
    private boolean returnExtras;
    private final Player player;

    public AutoStockMenu(int id, Inventory inventory, TerminalSlot slot, WirelessTerminalItem item) {
        this(id, inventory, slot, item, slot.inventorySlot());
        AutoStockList list = slot.stack(inventory.player).getOrDefault(ModComponents.AUTO_STOCK.get(), AutoStockList.EMPTY);
        List<ItemStack> stacks = list.itemList();
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            items.setItem(i, stacks.get(i));
            amounts[i] = list.amount(i);
        }
        returnExtras = list.returnExtras();
    }

    private AutoStockMenu(int id, Inventory inventory, @Nullable TerminalSlot slot, @Nullable WirelessTerminalItem item, int terminalSlot) {
        super(ModMenus.AUTO_STOCK.get(), id);
        this.slot = slot;
        this.item = item;
        this.terminalSlot = terminalSlot;
        this.player = inventory.player;
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            addSlot(new Slot(items, i, GRID_X + (i % COLUMNS) * 18, GRID_Y + (i / COLUMNS) * 18) {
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
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            int entry = i;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return amounts[entry];
                }

                @Override
                public void set(int value) {
                    amounts[entry] = value;
                }
            });
        }
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return returnExtras ? 1 : 0;
            }

            @Override
            public void set(int value) {
                returnExtras = value != 0;
            }
        });
    }

    /** Client side: the opener writes the terminal's inventory slot. */
    public static AutoStockMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new AutoStockMenu(id, inventory, null, null, buf.readVarInt());
    }

    public ItemStack entry(int i) {
        return items.getItem(i);
    }

    public int amount(int i) {
        return i >= 0 && i < amounts.length ? amounts[i] : 0;
    }

    public boolean returnExtras() {
        return returnExtras;
    }

    /** Lists an item in an entry, to keep {@code amount} of it (an empty stack clears the entry). */
    public void setEntry(int i, ItemStack stack, int amount) {
        if (i < 0 || i >= AutoStockList.SIZE) return;
        items.setItem(i, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        amounts[i] = stack.isEmpty() ? 0 : Math.clamp(amount, 0, AutoStockList.MAX_AMOUNT);
        save();
    }

    public void setAmount(int i, int amount) {
        if (i < 0 || i >= AutoStockList.SIZE || items.getItem(i).isEmpty()) return;
        amounts[i] = Math.clamp(amount, 0, AutoStockList.MAX_AMOUNT);
        save();
    }

    /** How many to keep of a stack put on the list: as many as the stack holds, or a full stack for a single item. */
    public static int startingAmount(ItemStack stack) {
        return stack.getCount() > 1 ? stack.getCount() : stack.getMaxStackSize();
    }

    /** Writes the list back to the terminal (server side). */
    private void save() {
        if (slot == null || player.level().isClientSide()) return;
        ItemStack terminal = slot.stack(player);
        if (terminal.getItem() != item) return;
        List<ItemStack> stacks = new ArrayList<>(AutoStockList.SIZE);
        for (int i = 0; i < AutoStockList.SIZE; i++) stacks.add(items.getItem(i));
        AutoStockList list = AutoStockList.of(stacks, amounts, returnExtras);
        if (list.isEmpty() && !returnExtras) terminal.remove(ModComponents.AUTO_STOCK.get());
        else terminal.set(ModComponents.AUTO_STOCK.get(), list);
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (field < 0 || field >= AutoStockList.SIZE) return;
        try {
            setAmount(field, value.isEmpty() ? 0 : Integer.parseInt(value));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_EXTRAS) {
            returnExtras = !returnExtras;
            save();
            return true;
        }
        int step = id - BUTTON_STEP;
        if (step >= 0 && step < AutoStockList.SIZE * 4) {
            int entry = step / 4;
            ItemStack stack = items.getItem(entry);
            if (stack.isEmpty()) return false;
            int by = switch (step % 4) {
                case 0 -> -1;
                case 1 -> 1;
                case 2 -> -stack.getMaxStackSize();
                default -> stack.getMaxStackSize();
            };
            setAmount(entry, amounts[entry] + by);
            return true;
        }
        return false;
    }

    /**
     * On an entry: with an item, lists it (as many as held, or a full stack for one); right-click or shift-click with an
     * empty hand clears it. The terminal's own slot can't be clicked (its list is kept on it).
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < AutoStockList.SIZE) {
            ItemStack carried = getCarried();
            if (!carried.isEmpty() && input != ContainerInput.QUICK_MOVE) setEntry(slotIndex, carried, startingAmount(carried));
            else if (carried.isEmpty() && (button == 1 || input == ContainerInput.QUICK_MOVE)) setEntry(slotIndex, ItemStack.EMPTY, 0);
            return;
        }
        if (terminalSlot >= 0) {
            if (input == ContainerInput.SWAP && button == terminalSlot) return;
            if (slotIndex >= 0 && slotIndex < slots.size()) {
                Slot s = slots.get(slotIndex);
                if (s.container == player.getInventory() && s.getContainerSlot() == terminalSlot) return;
            }
        }
        super.clicked(slotIndex, button, input, player);
    }

    /** Shift-click in the inventory lists the item in the first free entry (if it isn't listed yet). */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < AutoStockList.SIZE) return ItemStack.EMPTY;
        ItemStack stack = slots.get(slotIndex).getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int free = -1;
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            ItemStack e = items.getItem(i);
            if (ItemStack.isSameItemSameComponents(e, stack)) return ItemStack.EMPTY;
            if (e.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) setEntry(free, stack, startingAmount(stack));
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return slot == null || slot.stack(player).getItem() == item;
    }
}
