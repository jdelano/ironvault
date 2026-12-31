package dev.ironvault.menu;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.crafting.PatternItem;
import dev.ironvault.crafting.PatternTools;
import dev.ironvault.setup.ModItems;
import dev.ironvault.setup.ModMenus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/**
 * The Pattern Editor's window: 27 slots for encoded patterns, changed all at once. Processing patterns can have every
 * amount multiplied or divided by a factor, and any pattern can have an ingredient replaced (an item, a fluid or a
 * chemical, by one of the same kind). The patterns are only kept while the window is open; closing it gives them back.
 */
public class PatternEditorMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176;
    public static final int PATTERNS = 27;
    public static final int PATTERNS_Y = 18;
    /** The amounts row (factor, Multiply, Divide) and the replace row (from, to, Replace). */
    public static final int AMOUNTS_Y = 76;
    public static final int REPLACE_Y = 96;
    public static final int FROM_X = 8;
    public static final int TO_X = 44;
    public static final int STATUS_Y = 116;
    public static final int INVENTORY_Y = 156;

    /** The ghost slots' indices in {@link #slots}: what to replace, and what takes its place. */
    public static final int FROM_SLOT = PATTERNS;
    public static final int TO_SLOT = PATTERNS + 1;
    private static final int PLAYER_START = PATTERNS + 2;

    public static final int BUTTON_MULTIPLY = 0;
    public static final int BUTTON_DIVIDE = 1;
    public static final int BUTTON_REPLACE = 2;
    public static final int BUTTON_FACTOR_DOWN = 3;
    public static final int BUTTON_FACTOR_UP = 4;
    public static final int BUTTON_FACTOR_DOWN_10 = 5;
    public static final int BUTTON_FACTOR_UP_10 = 6;
    public static final int BUTTON_SWAP = 7;

    public static final int MIN_FACTOR = 2;
    public static final int MAX_FACTOR = 99;

    /** What the last button did, for the status line. */
    public static final int DID_NOTHING = 0;
    public static final int DID_MULTIPLY = 1;
    public static final int DID_DIVIDE = 2;
    public static final int DID_REPLACE = 3;
    /** Replace was pressed without one thing of each kind in the two slots. */
    public static final int NEEDS_REPLACE_PAIR = 4;
    /** A button was pressed with no patterns in the slots. */
    public static final int NEEDS_PATTERNS = 5;

    // Synced: factor, last action, changed, unchanged, and which slots were left unchanged (bits 0-13 and 14-26)
    private static final int DATA_FACTOR = 0;
    private static final int DATA_ACTION = 1;
    private static final int DATA_CHANGED = 2;
    private static final int DATA_UNCHANGED = 3;
    private static final int DATA_MASK_LOW = 4;
    private static final int DATA_MASK_HIGH = 5;
    private static final int MASK_BITS = 14;

    private final Container patterns;
    private final Container ghosts = new SimpleContainer(2);
    private final ContainerData data = new SimpleContainerData(6);
    /** While a button rewrites the patterns, so the change doesn't clear its own marks. */
    private boolean applying;

    public PatternEditorMenu(int id, Inventory inventory) {
        super(ModMenus.PATTERN_EDITOR.get(), id);
        patterns = new SimpleContainer(PATTERNS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return stack.is(ModItems.ENCODED_PATTERN.get());
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (!applying) clearMarks();
            }
        };
        for (int i = 0; i < PATTERNS; i++) {
            addSlot(new Slot(patterns, i, 8 + (i % 9) * 18, PATTERNS_Y + (i / 9) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(ModItems.ENCODED_PATTERN.get());
                }
            });
        }
        addSlot(new GhostSlot(ghosts, 0, FROM_X, REPLACE_Y));
        addSlot(new GhostSlot(ghosts, 1, TO_X, REPLACE_Y));
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        data.set(DATA_FACTOR, MIN_FACTOR);
        addDataSlots(data);
    }

    public int factor() {
        return Math.clamp(data.get(DATA_FACTOR), MIN_FACTOR, MAX_FACTOR);
    }

    /** What the last button did ({@link #DID_MULTIPLY} and the rest). */
    public int lastAction() {
        return data.get(DATA_ACTION);
    }

    public int changed() {
        return data.get(DATA_CHANGED);
    }

    public int unchanged() {
        return data.get(DATA_UNCHANGED);
    }

    /** Whether the last button left the pattern in this slot as it was. */
    public boolean leftUnchanged(int slot) {
        int bits = slot < MASK_BITS ? data.get(DATA_MASK_LOW) : data.get(DATA_MASK_HIGH);
        return (bits >> (slot % MASK_BITS) & 1) != 0;
    }

    public ItemStack from() {
        return ghosts.getItem(0);
    }

    public ItemStack to() {
        return ghosts.getItem(1);
    }

    /** The pattern slots (for tests). */
    public Container patterns() {
        return patterns;
    }

    /** Sets a ghost slot as a click with {@code carried} would (for tests). */
    public void setGhost(int slot, ItemStack stack) {
        ghosts.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    private void clearMarks() {
        data.set(DATA_MASK_LOW, 0);
        data.set(DATA_MASK_HIGH, 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        switch (id) {
            case BUTTON_FACTOR_DOWN, BUTTON_FACTOR_UP, BUTTON_FACTOR_DOWN_10, BUTTON_FACTOR_UP_10 -> {
                int step = switch (id) {
                    case BUTTON_FACTOR_DOWN -> -1;
                    case BUTTON_FACTOR_UP -> 1;
                    case BUTTON_FACTOR_DOWN_10 -> -10;
                    default -> 10;
                };
                data.set(DATA_FACTOR, Math.clamp(factor() + step, MIN_FACTOR, MAX_FACTOR));
                return true;
            }
            case BUTTON_SWAP -> {
                ItemStack from = from();
                ghosts.setItem(0, to());
                ghosts.setItem(1, from);
                return true;
            }
            case BUTTON_MULTIPLY, BUTTON_DIVIDE, BUTTON_REPLACE -> {
                if (player.level() instanceof ServerLevel level) apply(id, level, player);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Multiplies, divides or replaces in every pattern, and records how many changed and which didn't. */
    private void apply(int id, ServerLevel level, Player player) {
        clearMarks();
        if (patterns.isEmpty()) {
            record(NEEDS_PATTERNS, 0, 0);
            return;
        }
        if (id == BUTTON_REPLACE && (from().isEmpty() || to().isEmpty()
                || PatternEncoder.ghostKind(from()) != PatternEncoder.ghostKind(to()) || PatternEncoder.sameGhost(from(), to()))) {
            record(NEEDS_REPLACE_PAIR, 0, 0);
            return;
        }
        int changed = 0;
        int unchanged = 0;
        int low = 0;
        int high = 0;
        applying = true;
        try {
            for (int i = 0; i < PATTERNS; i++) {
                ItemStack stack = patterns.getItem(i);
                PatternData pattern = PatternItem.data(stack);
                if (pattern == null) continue;
                PatternData result = switch (id) {
                    case BUTTON_MULTIPLY -> PatternTools.scale(pattern, factor(), false);
                    case BUTTON_DIVIDE -> PatternTools.scale(pattern, factor(), true);
                    default -> PatternTools.replace(pattern, from(), to(), level);
                };
                if (result == null) {
                    unchanged++;
                    if (i < MASK_BITS) low |= 1 << i;
                    else high |= 1 << (i - MASK_BITS);
                } else {
                    patterns.setItem(i, PatternTools.withData(stack, result));
                    changed++;
                }
            }
        } finally {
            applying = false;
        }
        record(id == BUTTON_MULTIPLY ? DID_MULTIPLY : id == BUTTON_DIVIDE ? DID_DIVIDE : DID_REPLACE, changed, unchanged);
        data.set(DATA_MASK_LOW, low);
        data.set(DATA_MASK_HIGH, high);
        if (changed > 0) level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.2f);
    }

    private void record(int action, int changed, int unchanged) {
        data.set(DATA_ACTION, action);
        data.set(DATA_CHANGED, changed);
        data.set(DATA_UNCHANGED, unchanged);
    }

    /**
     * The two ghost slots: left-click with an item sets it; with a bucket or tank, the fluid or chemical inside (right-click
     * sets the container item itself); an empty hand clears. They never hold real items.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex == FROM_SLOT || slotIndex == TO_SLOT) {
            if (input != ContainerInput.PICKUP) return;
            ItemStack carried = getCarried();
            int ghost = slotIndex - FROM_SLOT;
            ghosts.setItem(ghost, carried.isEmpty() ? ItemStack.EMPTY : GhostFluid.ghostFrom(carried, button == 0));
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex == FROM_SLOT || slotIndex == TO_SLOT) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (slotIndex < PATTERNS) {
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true)) return ItemStack.EMPTY;
        } else if (!stack.is(ModItems.ENCODED_PATTERN.get()) || !moveItemStackTo(stack, 0, PATTERNS, false)) {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return stack.isEmpty() ? before : ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
        return slot.container != ghosts && super.canTakeItemForPickAll(carried, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.container != ghosts;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /** The patterns go back to the player (or drop at their feet when there's no room). */
    @Override
    public void removed(Player player) {
        super.removed(player);
        clearContainer(player, patterns);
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
