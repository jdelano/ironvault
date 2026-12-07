package dev.ironvault.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Draws every Ironvault window with plain fills (the mod ships no GUI textures), in one of two themes:
 * a classic System 7 look (pinstriped title bar, close box, light body, 1 px black outlines) or the
 * standard Minecraft container look. Pick one in the client config.
 */
public final class GuiUtil {
    /** Vanilla panel grey. */
    public static final int PANEL = 0xFFC6C6C6;
    /** Vanilla label grey. */
    public static final int LABEL = 0xFF404040;

    // System 7 palette
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int S7_BODY = 0xFFEEEEEE;
    private static final int S7_STRIPE = 0xFF222222;
    private static final int S7_SLOT = 0xFFD6D6D6;
    private static final int S7_SLOT_DARK = 0xFF808080;
    private static final int S7_DISABLED = 0xFF9A9A9A;

    /** Height of the System 7 title bar, including its top outline and bottom rule. */
    public static final int TITLE_BAR = 16;
    /** Close box position and size, relative to the window. */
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

    /**
     * A window with its title. System 7: pinstriped title bar with a close box and a centred title.
     * Vanilla: a plain panel with the title at the top left.
     */
    public static void window(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component title) {
        panel(g, x, y, w, h);
        if (!system7()) {
            g.text(font, title, x + 8, y + 6, LABEL, false);
            return;
        }
        g.fill(x + 1, y + 1, x + w - 1, y + TITLE_BAR - 1, WHITE);
        g.fill(x + 1, y + TITLE_BAR - 1, x + w - 1, y + TITLE_BAR, BLACK);
        for (int row = 3; row <= 13; row += 2) g.fill(x + 2, y + row, x + w - 2, y + row + 1, S7_STRIPE);

        // Close box, with a white gap around it
        int cx = x + CLOSE_X;
        int cy = y + CLOSE_Y;
        g.fill(cx - 1, y + 2, cx + CLOSE_SIZE + 1, y + TITLE_BAR - 2, WHITE);
        g.outline(cx, cy, CLOSE_SIZE, CLOSE_SIZE, BLACK);

        // Centred title on a white gap, shortened to fit between the close box and the right edge
        int room = w - 2 * (CLOSE_X + CLOSE_SIZE + 8);
        String text = title.getString();
        if (font.width(text) > room) text = font.plainSubstrByWidth(text, Math.max(0, room - font.width("..."))) + "...";
        int tw = font.width(text);
        int tx = x + (w - tw) / 2;
        g.fill(tx - 5, y + 2, tx + tw + 4, y + TITLE_BAR - 2, WHITE);
        g.text(font, text, tx, y + 4, BLACK, false);
    }

    /** Whether (mx, my) is on a System 7 window's close box. */
    public static boolean onCloseBox(double mx, double my, int x, int y) {
        return system7() && mx >= x + CLOSE_X && mx < x + CLOSE_X + CLOSE_SIZE && my >= y + CLOSE_Y && my < y + CLOSE_Y + CLOSE_SIZE;
    }

    // ------------------------------------------------------------------ slots and wells

    /** An 18x18 slot frame whose item area starts at (x+1, y+1). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        inset(g, x, y, 18, 18);
    }

    /** A recessed area: slot frames, gauges, list boxes. */
    public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (system7()) {
            g.fill(x, y, x + w, y + h, S7_SLOT_DARK);
            g.fill(x + 1, y + 1, x + w, y + h, WHITE);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, S7_SLOT);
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

    /** Draws a frame behind every active slot of a menu. Coordinates are absolute. */
    public static void slots(GuiGraphicsExtractor g, AbstractContainerMenu menu, int left, int top) {
        for (Slot s : menu.slots) {
            if (s.isActive()) slot(g, left + s.x - 1, top + s.y - 1);
        }
    }

    // ------------------------------------------------------------------ buttons and icons

    /**
     * A push button face. System 7: rounded black outline, white face, inverted while pressed.
     * Returns the text colour to use on it.
     */
    public static int buttonFace(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hovered, boolean pressed) {
        int edge = active ? BLACK : S7_DISABLED;
        int face = !active ? S7_BODY : pressed ? BLACK : hovered ? 0xFFE2E2E2 : WHITE;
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

    /** A small square tool button (terminal toolbar). Returns the icon colour. */
    public static int toolFace(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hovered, boolean pressed, boolean on) {
        if (system7()) {
            boolean dark = pressed || on;
            g.outline(x, y, w, h, active ? BLACK : S7_DISABLED);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, dark ? BLACK : hovered ? 0xFFE2E2E2 : WHITE);
            return !active ? S7_DISABLED : dark ? WHITE : BLACK;
        }
        boolean down = pressed || on;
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
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') g.fill(ox + c, oy + r, ox + c + 1, oy + r + 1, color);
            }
        }
    }

    // ------------------------------------------------------------------ text helpers

    /** Large item counts in a compact form: 999, 1.2k, 15k, 3.4M. */
    public static String formatCount(long n) {
        if (n < 1_000) return Long.toString(n);
        if (n < 10_000) return String.format("%.1fk", n / 1_000.0).replace(".0k", "k");
        if (n < 1_000_000) return (n / 1_000) + "k";
        if (n < 10_000_000) return String.format("%.1fM", n / 1_000_000.0).replace(".0M", "M");
        if (n < 1_000_000_000) return (n / 1_000_000) + "M";
        return String.format("%.1fB", n / 1_000_000_000.0);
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
