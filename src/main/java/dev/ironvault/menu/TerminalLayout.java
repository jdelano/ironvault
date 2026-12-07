package dev.ironvault.menu;

/**
 * Geometry of a terminal window for a given number of item columns and rows. A column of tool
 * buttons runs down the left side. To its right, from the top: title bar, a row with the
 * "Storage" label and the search box, the item grid with its scrollbar, an optional section in a
 * sunken panel (crafting grid, pattern encoder), then the player's inventory. When the window is
 * wider than 9 columns, the section's contents and the inventory are centred under the grid.
 *
 * <p>All positions are relative to the window. Slot positions are item positions (the 16x16 area);
 * their frames start 1 px up and left.
 */
public record TerminalLayout(int columns, int rows, int sectionHeight, int width, int height, int dx,
                             int panelY, int sectionY, int invLabelY, int invY) {
    /** Tool button column. */
    public static final int TOOL_X = 8;
    public static final int TOOL_SIZE = 18;
    public static final int TOOL_STEP = 20;
    /** Item grid. */
    public static final int GRID_X = 32;
    public static final int GRID_Y = 36;
    /** Label and search row. */
    public static final int SEARCH_Y = 19;
    public static final int SEARCH_H = 12;
    public static final int SCROLL_W = 13;
    /** Inside padding of the section panel. */
    public static final int PANEL_PAD = 5;
    public static final int MIN_ROWS = 2;
    public static final int MAX_ROWS = 24;
    /** Width of a 9-column terminal; wider ones centre their lower sections. */
    public static final int BASE_WIDTH = widthFor(9);

    public static int widthFor(int columns) {
        return GRID_X + columns * 18 + 1 + SCROLL_W + 8;
    }

    /** @param sectionHeight height of the section's contents (from its first slot row), or 0 for none. */
    public static TerminalLayout of(int columns, int rows, int sectionHeight) {
        int width = widthFor(columns);
        int gridBottom = GRID_Y + rows * 18 - 1;
        int panelY = gridBottom;
        int sectionY = gridBottom;
        int invLabelY = gridBottom + 4;
        if (sectionHeight > 0) {
            panelY = gridBottom + 14;
            sectionY = panelY + PANEL_PAD + 1;
            invLabelY = panelY + sectionHeight + 2 * PANEL_PAD + 4;
        }
        int invY = invLabelY + 11;
        return new TerminalLayout(columns, rows, sectionHeight, width, invY + 82, (columns - 9) * 9, panelY, sectionY, invLabelY, invY);
    }

    public int gridWidth() {
        return columns * 18;
    }

    /** Bottom edge (exclusive) of the grid's outline. */
    public int gridBottom() {
        return GRID_Y + rows * 18 - 1;
    }

    public int scrollX() {
        return GRID_X + gridWidth() + 1;
    }

    /** Right edge (exclusive) of the grid area, including the scrollbar. */
    public int contentRight() {
        return scrollX() + SCROLL_W;
    }

    /** Left edge of the section's contents and the inventory (centred under the grid). */
    public int sectionX() {
        return GRID_X + dx;
    }

    public boolean hasSection() {
        return sectionHeight > 0;
    }

    /** Sunken section panel: x, y, width, height. */
    public int panelX() {
        return GRID_X - 1;
    }

    public int panelWidth() {
        return contentRight() - panelX();
    }

    public int panelHeight() {
        return sectionHeight + 2 * PANEL_PAD;
    }
}
