package dev.ironvault.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Draws vanilla-style panels and slots with plain fills, so the mod needs no GUI textures. */
public final class GuiUtil {
    public static final int PANEL = 0xFFC6C6C6;
    public static final int LABEL = 0xFF404040;

    private GuiUtil() {
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, PANEL);
    }

    /** An 18x18 slot frame whose item area starts at (x+1, y+1). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        inset(g, x, y, 18, 18);
    }

    public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8B8B8B);
    }

    /** Draws a frame behind every slot of a menu. Coordinates are absolute. */
    public static void slots(GuiGraphicsExtractor g, AbstractContainerMenu menu, int left, int top) {
        for (Slot s : menu.slots) {
            if (s.isActive()) slot(g, left + s.x - 1, top + s.y - 1);
        }
    }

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
