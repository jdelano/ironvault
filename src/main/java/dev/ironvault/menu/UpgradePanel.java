package dev.ironvault.menu;

/**
 * Where every device's upgrade cards go: a panel hanging off the right edge of its window, the cards stacked down it,
 * one card per slot. Anything a card adds to the window (a Redstone Card's mode, a Magnet Card's mode, an FE Card's
 * power priority) goes in the same panel, under the cards. Screens draw the panel themselves from the slots placed
 * here (see {@code IronvaultScreen}); menus only place their slots with these.
 */
public final class UpgradePanel {
    /** The panel's top edge, relative to the window. */
    public static final int TOP = 10;
    public static final int WIDTH = 28;
    /** Item-area y of the first card slot. */
    public static final int SLOT_Y = TOP + 8;
    /** Space under the last card before the panel's bottom edge, or before the first control. */
    public static final int PADDING = 6;

    private UpgradePanel() {
    }

    /** The panel's left edge, for a window this wide: just right of it. */
    public static int x(int windowWidth) {
        return windowWidth + 1;
    }

    /** Item-area x of the card slots, for a window this wide. */
    public static int slotX(int windowWidth) {
        return windowWidth + 8;
    }

    /** Item-area y of the card slot at {@code index}. */
    public static int slotY(int index) {
        return SLOT_Y + index * 18;
    }

    /** Where a card's controls start, under {@code slots} card slots. */
    public static int controlsY(int slots) {
        return SLOT_Y + slots * 18 + 2;
    }
}
