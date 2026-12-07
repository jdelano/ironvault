package dev.ironvault.menu;

/**
 * Geometry of a terminal window for a given number of item columns and rows. From the top: title
 * bar, a search/tool row, the item grid, an optional section (crafting grid, pattern encoder), then
 * the player's inventory. Everything below the grid is centred when the window is wider than 9 columns.
 */
public record TerminalLayout(int columns, int rows, int width, int height, int dx, int sectionY, int invY) {
    public static final int GRID_X = 8;
    public static final int SEARCH_Y = 18;
    public static final int SEARCH_H = 12;
    public static final int GRID_Y = 34;
    public static final int SCROLL_W = 12;
    public static final int MIN_ROWS = 2;
    public static final int MAX_ROWS = 24;
    /** Width of a 9-column terminal; wider ones centre their lower sections. */
    public static final int BASE_WIDTH = widthFor(9);

    public static int widthFor(int columns) {
        return GRID_X + columns * 18 + 4 + SCROLL_W + 7;
    }

    /** @param sectionHeight height of the section between grid and inventory, or 0 for none. */
    public static TerminalLayout of(int columns, int rows, int sectionHeight) {
        int width = widthFor(columns);
        int gridBottom = GRID_Y + rows * 18;
        int sectionY = gridBottom + 6;
        int invY = sectionHeight > 0 ? sectionY + sectionHeight + 14 : gridBottom + 14;
        return new TerminalLayout(columns, rows, width, invY + 82, (width - BASE_WIDTH) / 2, sectionY, invY);
    }

    public int gridWidth() {
        return columns * 18;
    }

    public int scrollX() {
        return GRID_X + gridWidth() + 4;
    }
}
