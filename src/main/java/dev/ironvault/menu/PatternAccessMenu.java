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
 * The Pattern Access Terminal: the pattern slots of every Autocrafter and Pattern Provider on the network, in
 * rows, above the player's inventory. Every holder's slots are real slots; the screen scrolls by showing a few
 * rows at a time (the others are inactive), so the server never needs to know the scroll position.
 */
public class PatternAccessMenu extends AbstractContainerMenu implements TerminalMenu {
    public static final int WIDTH = 214;
    public static final int HEIGHT = 243;
    /** Left edge of the holder icons and of the slot rows. */
    public static final int LIST_X = 8;
    public static final int SLOTS_X = 28;
    public static final int LIST_Y = 21;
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
    /** Client layout: rows shown at once and how far the rows and inventory sit right of the default spot. */
    private int visibleRows = VISIBLE_ROWS;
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
     * Fits the menu to a bigger window (a Universal Terminal's): how many rows show at once, how far right the
     * rows and the inventory move, and the inventory's top. Only the client needs slot positions.
     */
    public void applyLayout(int visibleRows, int dx, int inventoryY) {
        this.visibleRows = visibleRows;
        this.dx = dx;
        for (int i = 0; i < 36; i++) {
            Slot s = slots.get(playerStart + i);
            s.x = SLOTS_X + dx + (i % 9) * 18;
            s.y = i < 27 ? inventoryY + (i / 9) * 18 : inventoryY + 58;
        }
    }

    /** Shows the rows from {@code first} on (client: places their slots; the rest become inactive). */
    public void showRows(int first) {
        for (int h = 0; h < holders.size(); h++) {
            int row = h - first;
            boolean visible = row >= 0 && row < visibleRows;
            for (int i = 0; i < PatternHolder.SLOTS; i++) {
                PatternSlot slot = (PatternSlot) holderSlot(h, i);
                slot.visible = visible;
                slot.x = SLOTS_X + dx + i * 18;
                slot.y = visible ? LIST_Y + row * ROW_H + ROW_SLOT_Y : -1000;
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
