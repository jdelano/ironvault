package dev.ironvault.menu;

import dev.ironvault.setup.ModMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The Pattern Access Terminal: the pattern slots of every Autocrafter and Pattern Provider on the network, above the
 * player's inventory. Each machine has its name over its slots; a machine with several rows of nine (an Advanced
 * Autocrafter) shows them as one grid, row under row, as the inventory does. Every holder's slots are real slots; the
 * screen scrolls a row at a time by showing as many rows as fit (the others are inactive), so the server never needs
 * to know the scroll position.
 */
public class PatternAccessMenu extends AbstractContainerMenu implements TerminalMenu {
    public static final int WIDTH = 214;
    public static final int HEIGHT = 243;
    /** Left edge of the holder icons and of the slot rows. */
    public static final int LIST_X = 8;
    public static final int SLOTS_X = 28;
    /** The search box's height, above the list. */
    public static final int SEARCH_H = 14;
    public static final int LIST_Y = 21 + SEARCH_H;
    public static final int ROW_H = 30;
    public static final int VISIBLE_ROWS = 4;
    /** The slots' y inside a row (below the holder's name). */
    public static final int ROW_SLOT_Y = 11;
    public static final int SCROLL_X = SLOTS_X + PatternHolder.SLOTS * 18 + 4;
    public static final int INVENTORY_Y = 160;

    private final @Nullable GridHost host;
    private final List<PatternHolder> holders;
    private final int playerStart;
    private @Nullable TerminalKind universalTab;
    /** Client layout: the list's height and how far the rows and inventory sit right of the default spot. */
    private int listHeight = VISIBLE_ROWS * ROW_H - SEARCH_H;
    /** The holders shown, in order (client: what the search keeps); positions in the list index into this. */
    private int[] order;
    private int dx;

    public PatternAccessMenu(int id, Inventory inventory, @Nullable GridHost host, List<PatternHolder> holders) {
        super(ModMenus.PATTERN_ACCESS.get(), id);
        this.host = host;
        this.holders = List.copyOf(holders);
        for (int h = 0; h < this.holders.size(); h++) {
            PatternHolder holder = this.holders.get(h);
            for (int i = 0; i < PatternHolder.SLOTS; i++) addSlot(new PatternSlot(holder, i));
        }
        playerStart = slots.size();
        order = new int[this.holders.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        addStandardInventorySlots(inventory, SLOTS_X, INVENTORY_Y);
    }

    /** Client-side constructor: the opener writes the wireless flag, the Universal Terminal tab and the holders. */
    public static PatternAccessMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        boolean wireless = buf.readBoolean();
        TerminalKind tab = TerminalKind.readTab(buf);
        PatternAccessMenu menu = new PatternAccessMenu(id, inventory, null, PatternHolder.read(buf));
        menu.setUniversalTab(tab);
        menu.setWireless(wireless);
        menu.showRows(0);
        return menu;
    }

    public List<PatternHolder> holders() {
        return holders;
    }

    /** The slot of a holder's pattern slot. */
    public Slot holderSlot(int holder, int index) {
        return slots.get(holder * PatternHolder.SLOTS + index);
    }

    /**
     * Fits the menu to a bigger window (a Universal Terminal's): the list's height, how far right the rows and the
     * inventory move, and the inventory's top. Only the client needs slot positions.
     */
    public void applyLayout(int listHeight, int dx, int inventoryY) {
        this.listHeight = listHeight;
        this.dx = dx;
        for (int i = 0; i < 36; i++) {
            Slot s = slots.get(playerStart + i);
            s.x = SLOTS_X + dx + (i % 9) * 18;
            s.y = i < 27 ? inventoryY + (i / 9) * 18 : inventoryY + 58;
        }
    }

    /**
     * Client: keeps only the holders {@code keep} accepts in the list (the search), in their order. Positions in the list
     * (as {@link #rowTops} and {@link #shown} count them) then go over these.
     */
    public void filter(java.util.function.IntPredicate keep) {
        order = java.util.stream.IntStream.range(0, holders.size()).filter(keep).toArray();
    }

    /** How many rows the list has (after the search). */
    public int shownCount() {
        return order.length;
    }

    /** The holder at a position in the list. */
    public PatternHolder shown(int pos) {
        return holders.get(order[pos]);
    }

    /** Whether row {@code pos} has the machine's name over it with the list starting at {@code first}: a machine's first row, or whichever row is at the top. */
    public boolean hasName(int pos, int first) {
        return pos == first || !shown(pos).continued();
    }

    /** A row's height: its name if it has one, its slots, and a 1 px gap after a machine's last row. */
    private int rowHeight(int pos, int first) {
        boolean ends = pos + 1 >= order.length || !shown(pos + 1).continued();
        return (hasName(pos, first) ? ROW_SLOT_Y : 0) + 18 + (ends ? 1 : 0);
    }

    /** Each row's top (below {@link #LIST_Y}) with the list starting at {@code first}, or -1 for a row that isn't shown. */
    public int[] rowTops(int first) {
        int[] tops = new int[order.length];
        java.util.Arrays.fill(tops, -1);
        int y = 0;
        for (int i = Math.max(0, first); i < order.length; i++) {
            int height = rowHeight(i, first);
            if (y + height > listHeight + 1) break; // the last gap may hang below
            tops[i] = y;
            y += height;
        }
        return tops;
    }

    /** The furthest the list scrolls: the first row from which every row to the end fits. */
    public int lastFirst() {
        for (int first = 0; first < order.length; first++) {
            if (rowTops(first)[order.length - 1] >= 0) return first;
        }
        return Math.max(0, order.length - 1);
    }

    /** Shows the rows from {@code first} on (client: places their slots; the rest, and rows the search left out, become inactive). */
    public void showRows(int first) {
        for (int h = 0; h < holders.size(); h++) {
            for (int i = 0; i < PatternHolder.SLOTS; i++) {
                PatternSlot slot = (PatternSlot) holderSlot(h, i);
                slot.visible = false;
                slot.y = -1000;
            }
        }
        int[] tops = rowTops(first);
        for (int pos = 0; pos < order.length; pos++) {
            if (tops[pos] < 0) continue;
            int slotY = LIST_Y + tops[pos] + (hasName(pos, first) ? ROW_SLOT_Y : 0);
            for (int i = 0; i < PatternHolder.SLOTS; i++) {
                PatternSlot slot = (PatternSlot) holderSlot(order[pos], i);
                slot.visible = true;
                slot.x = SLOTS_X + dx + i * 18;
                slot.y = slotY;
            }
        }
    }

    @Override
    public @Nullable GridHost host() {
        return host;
    }

    @Override
    public @Nullable TerminalKind universalTab() {
        return universalTab;
    }

    @Override
    public void setUniversalTab(@Nullable TerminalKind tab) {
        this.universalTab = tab;
    }

    private boolean wireless;

    @Override
    public boolean wireless() {
        return wireless;
    }

    @Override
    public void setWireless(boolean wireless) {
        this.wireless = wireless;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (index < playerStart) {
            // Out of a holder, into the inventory
            if (!moveItemStackTo(stack, playerStart, playerStart + 36, true)) return ItemStack.EMPTY;
        } else {
            // Into the first free slot that takes it, shown rows first (every row counts as shown on the server)
            boolean moved = false;
            for (int pass = 0; pass < 2 && !moved; pass++) {
                for (int i = 0; i < playerStart && !moved; i++) {
                    PatternSlot target = (PatternSlot) slots.get(i);
                    if ((pass == 0) != target.visible || target.hasItem() || !target.mayPlace(stack)) continue;
                    target.setByPlayer(stack.split(1));
                    moved = true;
                }
            }
            if (!moved) return ItemStack.EMPTY;
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.isStillValid(player);
    }

    /** One of a holder's pattern slots: takes one pattern of the holder's kind; inactive while scrolled away. */
    public static class PatternSlot extends Slot {
        private final PatternHolder holder;
        boolean visible = true;

        PatternSlot(PatternHolder holder, int index) {
            super(holder.patterns(), index, 0, 0);
            this.holder = holder;
        }

        public PatternHolder holder() {
            return holder;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return holder.accepts(stack) && container.canPlaceItem(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean isActive() {
            return visible;
        }
    }
}
