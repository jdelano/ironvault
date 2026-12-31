package dev.ironvault.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Draws every Ironvault window with plain fills (the mod ships no GUI textures), in one of two themes:
 * a classic System 7 look (pinstriped title bar with close and zoom boxes, light grey body, black
 * outlines, slot blocks with white gutters) or the standard Minecraft container look. Pick one in
 * the client config.
 */
public final class GuiUtil {
    /** Vanilla panel grey. */
    public static final int PANEL = 0xFFC6C6C6;
    /** Vanilla label grey. */
    public static final int LABEL = 0xFF404040;

    // System 7 palette
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int S7_BODY = 0xFFDDDDDD;
    private static final int S7_STRIPE = 0xFF222222;
    private static final int S7_CELL = 0xFFAAAAAA;
    /** The thin line between joined cells: a soft grey rather than white, so grids don't glare. */
    private static final int S7_GUTTER = 0xFFDEDEDE;
    private static final int S7_SUNKEN = 0xFFCDCDCD;
    private static final int S7_SHADE = 0xFF888888;
    private static final int S7_FACE = 0xFFCCCCCC;
    private static final int S7_DISABLED = 0xFF9A9A9A;
    private static final int S7_ALERT = 0xFFAA0000;

    /** Height of the System 7 title bar, including its top outline and bottom rule. */
    public static final int TITLE_BAR = 16;
    /** Close and zoom box position and size, relative to the window (the zoom box is mirrored on the right). */
    public static final int CLOSE_X = 8;
    public static final int CLOSE_Y = 3;
    public static final int CLOSE_SIZE = 11;

    private GuiUtil() {
    }

    public static boolean system7() {
        return ClientConfig.theme() == ClientConfig.Theme.SYSTEM7;
    }

    /** Colour for labels and titles. */
    public static int label() {
        return system7() ? BLACK : LABEL;
    }

    /** Colour for secondary text (hints, status lines). */
    public static int hint() {
        return system7() ? 0xFF555555 : 0xFF606060;
    }

    /** Colour for warnings such as "No power". */
    public static int alert() {
        return system7() ? S7_ALERT : 0xFFFF5555;
    }

    /** Background of bars and gauges. */
    public static int well() {
        return system7() ? WHITE : 0xFF2B2B2B;
    }

    // ------------------------------------------------------------------ panels and windows

    /** A plain panel (side panels, popups). */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (system7()) {
            g.fill(x + 1, y + 1, x + w + 1, y + h + 1, BLACK); // drop shadow
            g.fill(x, y, x + w, y + h, BLACK);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, S7_BODY);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, PANEL);
    }

    public static void window(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component title) {
        window(g, font, x, y, w, h, title, false, -1, -1);
    }

    /**
     * A window with its title. System 7: pinstriped title bar with a close box, a bold centred title
     * and optionally a zoom box. Vanilla: a plain panel with the title at the top left.
     */
    public static void window(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component title, boolean zoom) {
        window(g, font, x, y, w, h, title, zoom, -1, -1);
    }

    /** As above; the close and zoom boxes light up (inverted) while the mouse is on them. */
    public static void window(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component title, boolean zoom,
                              double mouseX, double mouseY) {
        panel(g, x, y, w, h);
        if (!system7()) {
            g.text(font, title, x + 8, y + 6, LABEL, false);
            return;
        }
        g.fill(x + 1, y + 1, x + w - 1, y + TITLE_BAR - 1, WHITE);
        g.fill(x + 1, y + TITLE_BAR - 1, x + w - 1, y + TITLE_BAR, BLACK);
        for (int row = 3; row <= 13; row += 2) g.fill(x + 2, y + row, x + w - 2, y + row + 1, S7_STRIPE);

        // Close box with a cross, on a white gap; black with a white cross under the mouse
        int cx = x + CLOSE_X;
        int cy = y + CLOSE_Y;
        boolean closeLit = onCloseBox(mouseX, mouseY, x, y);
        int ink = closeLit ? WHITE : BLACK;
        g.fill(cx - 1, y + 2, cx + CLOSE_SIZE + 1, y + TITLE_BAR - 2, WHITE);
        g.outline(cx, cy, CLOSE_SIZE, CLOSE_SIZE, BLACK);
        if (closeLit) g.fill(cx + 1, cy + 1, cx + CLOSE_SIZE - 1, cy + CLOSE_SIZE - 1, BLACK);
        for (int i = 0; i < 5; i++) {
            g.fill(cx + 3 + i, cy + 3 + i, cx + 4 + i, cy + 4 + i, ink);
            g.fill(cx + 7 - i, cy + 3 + i, cx + 8 - i, cy + 4 + i, ink);
        }

        // Zoom box: a box with a smaller box in its top-left corner (inverted under the mouse)
        if (zoom) {
            int zx = x + w - CLOSE_X - CLOSE_SIZE;
            boolean zoomLit = onZoomBox(mouseX, mouseY, x, y, w);
            g.fill(zx - 1, y + 2, zx + CLOSE_SIZE + 1, y + TITLE_BAR - 2, WHITE);
            g.outline(zx, cy, CLOSE_SIZE, CLOSE_SIZE, BLACK);
            if (zoomLit) {
                g.fill(zx + 1, cy + 1, zx + CLOSE_SIZE - 1, cy + CLOSE_SIZE - 1, BLACK);
                g.outline(zx + 1, cy + 1, 5, 5, WHITE);
            } else {
                g.outline(zx, cy, 7, 7, BLACK);
            }
        }

        // Bold centred title on a white gap, shortened to fit between the boxes
        int room = w - 2 * (CLOSE_X + CLOSE_SIZE + 8);
        Component text = title.copy().withStyle(ChatFormatting.BOLD);
        if (font.width(text) > room) {
            String s = title.getString();
            while (!s.isEmpty() && font.width(Component.literal(s + "...").withStyle(ChatFormatting.BOLD)) > room) {
                s = s.substring(0, s.length() - 1);
            }
            text = Component.literal(s + "...").withStyle(ChatFormatting.BOLD);
        }
        int tw = font.width(text);
        int tx = x + (w - tw) / 2;
        g.fill(tx - 5, y + 2, tx + tw + 4, y + TITLE_BAR - 2, WHITE);
        g.text(font, text, tx, y + 4, BLACK, false);
    }

    /** How far past a close or zoom box a click still counts, so the edge of the box isn't a near miss. */
    private static final int BOX_SLOP = 3;

    /** Whether (mx, my) is on a System 7 window's close box (or close by it, anywhere down the title bar). */
    public static boolean onCloseBox(double mx, double my, int x, int y) {
        return system7() && onTitleBox(mx, my, x + CLOSE_X, y);
    }

    /** Whether (mx, my) is on a System 7 window's zoom box (or close by it, anywhere down the title bar). */
    public static boolean onZoomBox(double mx, double my, int x, int y, int w) {
        return system7() && onTitleBox(mx, my, x + w - CLOSE_X - CLOSE_SIZE, y);
    }

    private static boolean onTitleBox(double mx, double my, int bx, int y) {
        return mx >= bx - BOX_SLOP && mx < bx + CLOSE_SIZE + BOX_SLOP && my >= y && my < y + TITLE_BAR;
    }

    /** A sunken area holding a section of controls (the crafting grid, the pattern encoder). */
    public static void sunken(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        boolean s7 = system7();
        g.fill(x, y, x + w, y + h, s7 ? S7_SHADE : 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, WHITE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, s7 ? S7_SUNKEN : 0xFFB4B4B4);
    }

    // ------------------------------------------------------------------ slots and wells

    /** A single slot frame whose item area starts at (x+1, y+1). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        if (system7()) {
            g.fill(x, y, x + 18, y + 18, BLACK);
            g.fill(x + 1, y + 1, x + 17, y + 17, S7_CELL);
            return;
        }
        inset(g, x, y, 18, 18);
    }

    /**
     * A block of item cells whose first item area is at (x, y). System 7: grey cells split by 1 px
     * light gutters inside one black outline. Vanilla: a slot frame per cell.
     */
    public static void cellGrid(GuiGraphicsExtractor g, int x, int y, int columns, int rows) {
        if (!system7()) {
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < columns; c++) inset(g, x + c * 18 - 1, y + r * 18 - 1, 18, 18);
            }
            return;
        }
        g.fill(x - 1, y - 1, x + columns * 18 - 1, y + rows * 18 - 1, BLACK);
        g.fill(x, y, x + columns * 18 - 2, y + rows * 18 - 2, S7_GUTTER);
        // Slots sit 18 px apart with 16 px items: each cell takes one pixel of the gap, leaving a 1 px gutter
        for (int r = 0; r < rows; r++) {
            int h = r < rows - 1 ? 17 : 16;
            for (int c = 0; c < columns; c++) {
                int w = c < columns - 1 ? 17 : 16;
                g.fill(x + c * 18, y + r * 18, x + c * 18 + w, y + r * 18 + h, S7_CELL);
            }
        }
    }

    /** A large cell (a crafting result) around a 16x16 item area at (x, y). */
    public static void bigCell(GuiGraphicsExtractor g, int x, int y) {
        if (system7()) {
            g.fill(x - 5, y - 5, x + 21, y + 21, BLACK);
            g.fill(x - 4, y - 4, x + 20, y + 20, S7_GUTTER);
            g.fill(x - 3, y - 3, x + 19, y + 19, S7_CELL);
            return;
        }
        inset(g, x - 5, y - 5, 26, 26);
    }

    /** A recessed area: gauges, list boxes. System 7 draws a plain black frame, like a Mac progress bar. */
    public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (system7()) {
            g.outline(x, y, w, h, BLACK);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, S7_CELL);
            return;
        }
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8B8B8B);
    }

    /** A 1 px framed box with the well colour inside (bars, gauges). Content area is (x+1, y+1, w-2, h-2). */
    public static void well(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (system7()) {
            g.outline(x, y, w, h, BLACK);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, WHITE);
            return;
        }
        inset(g, x, y, w, h);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF2B2B2B);
    }

    /**
     * A tick box {@code size} pixels square. System 7 marks a ticked box with an X; the vanilla theme uses a light
     * cross on a grey well. A box that can't be used is drawn in grey.
     */
    public static void checkbox(GuiGraphicsExtractor g, int x, int y, int size, boolean checked, boolean active) {
        boolean s7 = system7();
        int edge = active ? (s7 ? BLACK : 0xFF373737) : 0xFF999999;
        g.outline(x, y, size, size, edge);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, s7 ? WHITE : (active ? 0xFF8B8B8B : 0xFFA8A8A8));
        if (!checked || !active) return;
        int mark = s7 ? BLACK : WHITE;
        int n = size - 2;
        for (int i = 0; i < n; i++) {
            g.fill(x + 1 + i, y + 1 + i, x + 2 + i, y + 2 + i, mark);
            g.fill(x + size - 2 - i, y + 1 + i, x + size - 1 - i, y + 2 + i, mark);
        }
    }

    /**
     * A group box: an etched frame around controls that belong together (a dark line with a light one
     * inside it, like the Mac's). The frame's outer size is w x h.
     */
    public static void groupBox(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int dark = system7() ? 0xFF888888 : 0xFF8B8B8B;
        int light = 0xFFFFFFFF;
        g.outline(x, y, w - 1, h - 1, dark);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, light);
        g.fill(x + 1, y + 2, x + 2, y + h - 2, light);
        g.fill(x, y + h - 1, x + w, y + h, light);
        g.fill(x + w - 1, y, x + w, y + h, light);
    }

    /** Frame for a borderless text box. The text itself starts about 2 px in. */
    public static void textField(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (system7()) {
            g.outline(x, y, w, h, BLACK);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, WHITE);
            return;
        }
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF2B2B2B);
    }

    /** Text colour inside {@link #textField}. */
    public static int fieldText() {
        return system7() ? BLACK : 0xFFFFFFFF;
    }

    /**
     * Draws the frames behind every active slot of a menu. Coordinates are absolute. In System 7,
     * slots 18 px apart join into one block (an inventory, a crafting grid) split by 1 px gutters.
     */
    public static void slots(GuiGraphicsExtractor g, AbstractContainerMenu menu, int left, int top) {
        List<Slot> active = new ArrayList<>();
        for (Slot s : menu.slots) if (s.isActive()) active.add(s);
        if (!system7()) {
            for (Slot s : active) slot(g, left + s.x - 1, top + s.y - 1);
            return;
        }
        Set<Long> at = new HashSet<>();
        for (Slot s : active) at.add(key(s.x, s.y));
        for (Slot s : active) {
            int x = left + s.x;
            int y = top + s.y;
            g.fill(x - 1, y - 1, x + 17, y + 17, BLACK);
        }
        for (Slot s : active) {
            int x = left + s.x;
            int y = top + s.y;
            boolean right = at.contains(key(s.x + 18, s.y));
            boolean down = at.contains(key(s.x, s.y + 18));
            if (right) g.fill(x + 16, y, x + 18, y + 16, S7_GUTTER);
            if (down) g.fill(x, y + 16, x + 16, y + 18, S7_GUTTER);
            if (right && down && at.contains(key(s.x + 18, s.y + 18))) g.fill(x + 16, y + 16, x + 18, y + 18, S7_GUTTER);
        }
        // Each cell takes one pixel of the gap towards a neighbour, leaving a 1 px gutter
        for (Slot s : active) {
            int x = left + s.x;
            int y = top + s.y;
            boolean right = at.contains(key(s.x + 18, s.y));
            boolean down = at.contains(key(s.x, s.y + 18));
            g.fill(x, y, x + (right ? 17 : 16), y + 16, S7_CELL);
            g.fill(x, y, x + 16, y + (down ? 17 : 16), S7_CELL);
            if (right && down && at.contains(key(s.x + 18, s.y + 18))) g.fill(x + 16, y + 16, x + 17, y + 17, S7_CELL);
        }
    }

    private static long key(int x, int y) {
        return ((long) x << 32) ^ (y & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ scroll bars

    /** Top edge of a scroll thumb at {@code pos} (0..1) in a {@link #scrollbar} at y with height h. */
    public static int scrollThumbY(int y, int w, int h, float pos) {
        int min = y + w - 1;
        int max = y + h - 2 * w + 1;
        return min + Math.round(Math.max(0, max - min) * pos);
    }

    /**
     * A scroll bar of width w with arrow boxes at both ends (each a w x w square).
     *
     * @param pos     thumb position from 0 to 1, or negative when there is nothing to scroll
     * @param pressed -1 while the up arrow is held, 1 for the down arrow, else 0
     */
    public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int w, int h, float pos, int pressed) {
        boolean scrollable = pos >= 0;
        boolean s7 = system7();
        int trackTop = y + w;
        int trackBottom = y + h - w;
        if (s7) {
            g.outline(x, y, w, h, BLACK);
            g.fill(x, y + w - 1, x + w, y + w, BLACK);
            g.fill(x, y + h - w, x + w, y + h - w + 1, BLACK);
            g.fill(x + 1, trackTop, x + w - 1, trackBottom, WHITE);
            if (scrollable) {
                for (int py = 0; py < trackBottom - trackTop; py += 2) {
                    for (int px = (py / 2) % 2; px < w - 2; px += 2) {
                        g.fill(x + 1 + px, trackTop + py, x + 2 + px, trackTop + py + 1, BLACK);
                    }
                }
            }
        } else {
            inset(g, x, y + w, w, h - 2 * w);
        }
        arrowBox(g, x, y, w, true, scrollable, pressed < 0);
        arrowBox(g, x, y + h - w, w, false, scrollable, pressed > 0);
        if (!scrollable) return;
        int ty = scrollThumbY(y, w, h, pos);
        if (s7) {
            g.outline(x, ty, w, w, BLACK);
            g.fill(x + 1, ty + 1, x + w - 1, ty + w - 1, WHITE);
        } else {
            g.fill(x + 1, ty + 1, x + w - 1, ty + w - 1, 0xFF555555);
            g.fill(x + 1, ty + 1, x + w - 2, ty + w - 2, 0xFFE0E0E0);
        }
    }

    private static void arrowBox(GuiGraphicsExtractor g, int x, int y, int w, boolean up, boolean enabled, boolean pressed) {
        boolean down = pressed && enabled;
        if (system7()) {
            g.fill(x + 1, y + 1, x + w - 1, y + w - 1, down ? BLACK : WHITE);
            int color = !enabled ? S7_DISABLED : down ? WHITE : BLACK;
            icon(g, up ? HOLLOW_UP : HOLLOW_DOWN, x, y, w, w, color);
            return;
        }
        g.fill(x, y, x + w, y + w, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + w - 1, down ? 0xFF555555 : 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + w - 1, y + w - 1, down ? 0xFFFFFFFF : 0xFF555555);
        g.fill(x + 2, y + 2, x + w - 2, y + w - 2, down ? 0xFF8B8B8B : PANEL);
        icon(g, up ? SOLID_UP : SOLID_DOWN, x, y, w, w, enabled ? LABEL : 0xFF8B8B8B);
    }

    private static final String[] HOLLOW_UP = {
            "...#...",
            "..#.#..",
            ".#...#.",
            "##...##",
            ".#...#.",
            ".#####."};
    private static final String[] HOLLOW_DOWN = {
            ".#####.",
            ".#...#.",
            "##...##",
            ".#...#.",
            "..#.#..",
            "...#..."};
    private static final String[] SOLID_UP = {
            "..#..",
            ".###.",
            "#####"};
    private static final String[] SOLID_DOWN = {
            "#####",
            ".###.",
            "..#.."};

    // ------------------------------------------------------------------ buttons and icons

    /**
     * A push button face. System 7: rounded black outline, white face, inverted while pressed.
     * Returns the text colour to use on it.
     */
    public static int buttonFace(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hovered, boolean pressed) {
        int edge = active ? BLACK : S7_DISABLED;
        int face = !active ? S7_BODY : pressed ? BLACK : hovered ? 0xFFEAEAEA : WHITE;
        // Rounded rectangle, corner radius 2
        g.fill(x + 2, y, x + w - 2, y + 1, edge);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, edge);
        g.fill(x, y + 2, x + 1, y + h - 2, edge);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, edge);
        g.fill(x + 1, y + 1, x + 2, y + 2, edge);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, edge);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, edge);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, edge);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, face);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, face);
        return !active ? S7_DISABLED : pressed ? WHITE : BLACK;
    }

    /**
     * A square tool button. System 7: bevelled grey face in a black outline with a drop shadow,
     * pushed in while pressed or switched on. Returns the icon colour.
     */
    public static int toolFace(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hovered, boolean pressed, boolean on) {
        boolean down = pressed || on;
        if (system7()) {
            g.fill(x + 1, y + 1, x + w + 1, y + h + 1, BLACK); // shadow
            g.fill(x, y, x + w, y + h, active ? BLACK : S7_DISABLED);
            int face = down ? 0xFFA8A8A8 : hovered && active ? 0xFFDADADA : S7_FACE;
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, down ? S7_SHADE : WHITE);
            g.fill(x + 2, y + 2, x + w - 1, y + h - 1, down ? WHITE : S7_SHADE);
            g.fill(x + 2, y + 2, x + w - 2, y + h - 2, face);
            return active ? BLACK : S7_DISABLED;
        }
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, down ? 0xFF555555 : 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + w - 1, y + h - 1, down ? 0xFFFFFFFF : 0xFF555555);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, down ? 0xFF8B8B8B : hovered ? 0xFFD6D6FF : PANEL);
        return !active ? 0xFF8B8B8B : down ? 0xFFFFFFFF : LABEL;
    }

    /** Draws a pixel bitmap ('#' = pixel) centred in the box. */
    public static void icon(GuiGraphicsExtractor g, String[] bitmap, int x, int y, int w, int h, int color) {
        int bh = bitmap.length;
        int bw = 0;
        for (String row : bitmap) bw = Math.max(bw, row.length());
        int ox = x + (w - bw) / 2;
        int oy = y + (h - bh) / 2;
        for (int r = 0; r < bh; r++) {
            String row = bitmap[r];
            int c = 0;
            while (c < row.length()) {
                if (row.charAt(c) != '#') {
                    c++;
                    continue;
                }
                int start = c;
                while (c < row.length() && row.charAt(c) == '#') c++;
                g.fill(ox + start, oy + r, ox + c, oy + r + 1, color);
            }
        }
    }

    /** An item drawn faded, as a picture of what goes in an empty slot. */
    public static void ghostItem(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, int x, int y) {
        g.item(stack, x, y);
        g.fill(x, y, x + 16, y + 16, system7() ? 0xAADDDDDD : 0xAA8B8B8B);
    }

    /** A large right-pointing arrow (crafting grid to result), 24 x 13 px, ending in a single-pixel point. */
    public static void bigArrow(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y + 4, x + 16, y + 9, color);
        for (int i = 0; i < 8; i++) {
            int half = (8 - i) * 6 / 8;
            g.fill(x + 16 + i, y + 6 - half, x + 17 + i, y + 7 + half, color);
        }
    }

    // ------------------------------------------------------------------ text helpers

    /** Draws text cut to {@code maxWidth} with "...". Returns whether it had to be cut. */
    public static boolean fittedText(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int maxWidth, int color) {
        if (font.width(text) <= maxWidth) {
            g.text(font, text, x, y, color, false);
            return false;
        }
        g.text(font, font.plainSubstrByWidth(text.getString(), maxWidth - font.width("...")) + "...", x, y, color, false);
        return true;
    }

    /**
     * Draws an encoded pattern in a slot as what it makes (with how many, if more than one; a fluid as its fluid), for
     * the screens that hold patterns (an Autocrafter's grid, Pattern Access). Returns false, drawing nothing, for a
     * stack that isn't an encoded pattern. Its tooltip is still the pattern's.
     */
    /** Draws a ghost slot's stack: a fluid or chemical marker as the fluid or chemical, anything else as the item. */
    public static void ghostIcon(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, int x, int y) {
        dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(stack);
        if (!chemical.isEmpty()) {
            ChemicalRender.icon(g, chemical, x, y);
            return;
        }
        var fluid = dev.ironvault.crafting.GhostFluid.resource(stack);
        if (fluid.isEmpty()) g.item(stack, x, y);
        else FluidRender.icon(g, fluid, x, y);
    }

    /** Whether a ghost stack stands for something counted in millibuckets (a fluid or a chemical). */
    public static boolean bucketed(net.minecraft.world.item.ItemStack stack) {
        return dev.ironvault.crafting.GhostFluid.isFluid(stack) || dev.ironvault.crafting.GhostChemical.isChemical(stack);
    }

    /** Draws an item, a fluid or a chemical as a 16x16 icon. */
    public static void resourceIcon(GuiGraphicsExtractor g, net.neoforged.neoforge.transfer.resource.Resource resource, int x, int y) {
        if (resource instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid) FluidRender.icon(g, fluid, x, y);
        else if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) ChemicalRender.icon(g, chemical, x, y);
        else if (resource instanceof net.neoforged.neoforge.transfer.item.ItemResource item) g.item(item.toStack(), x, y);
    }

    public static boolean patternAsOutput(GuiGraphicsExtractor g, Font font, net.minecraft.world.item.ItemStack stack, int x, int y) {
        dev.ironvault.crafting.PatternData data = dev.ironvault.crafting.PatternItem.data(stack);
        if (data == null) return false;
        if (data.mainOutput() instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid && !fluid.isEmpty()) {
            FluidRender.icon(g, fluid, x, y);
            smallCount(g, font, FluidRender.shortAmount(data.mainAmount()), x, y);
            return true;
        }
        if (data.mainOutput() instanceof dev.ironvault.storage.ChemicalResource chemical && !chemical.isEmpty()) {
            ChemicalRender.icon(g, chemical, x, y);
            smallCount(g, font, FluidRender.shortAmount(data.mainAmount()), x, y);
            return true;
        }
        if (data.output().isEmpty()) return false;
        g.item(data.output(), x, y);
        if (data.outputCount() > 1) smallCount(g, font, String.valueOf(data.outputCount()), x, y);
        return true;
    }

    /** Centred text; System 7 text has no drop shadow. */
    public static void centeredText(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int color) {
        g.text(font, text, cx - font.width(text) / 2, y, color, !system7());
    }

    /** Centred text wrapped to {@code width}, its lines centred around {@code cy}. */
    public static void centeredWrapped(GuiGraphicsExtractor g, Font font, Component text, int cx, int cy, int width, int color) {
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(text, width);
        int y = cy - lines.size() * font.lineHeight / 2;
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            g.text(font, line, cx - font.width(line) / 2, y, color, !system7());
            y += font.lineHeight;
        }
    }

    /** Large item counts in a compact form: 999, 1.2k, 15k, 3.4M; "∞" for an Infinite Disk's. */
    public static String formatCount(long n) {
        if (dev.ironvault.storage.InfiniteStorage.endless(n)) return "\u221E";
        if (n < 1_000) return Long.toString(n);
        if (n < 10_000) return String.format("%.1fk", n / 1_000.0).replace(".0k", "k");
        if (n < 1_000_000) return (n / 1_000) + "k";
        if (n < 10_000_000) return String.format("%.1fM", n / 1_000_000.0).replace(".0M", "M");
        if (n < 1_000_000_000) return (n / 1_000_000) + "M";
        return String.format("%.1fB", n / 1_000_000_000.0);
    }

    /** A full count for tooltips: "12,500", or "∞" for an Infinite Disk's. */
    public static String fullCount(long n) {
        return dev.ironvault.storage.InfiniteStorage.endless(n) ? "\u221E" : String.format("%,d", n);
    }

    /** Half-size count text in the bottom-right corner of an item. */
    public static void smallCount(GuiGraphicsExtractor g, Font font, String text, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.5f, 0.5f);
        g.text(font, text, 32 - font.width(text) - 1, 23, 0xFFFFFFFF, true);
        g.pose().popMatrix();
    }
}
