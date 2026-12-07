package dev.ironvault.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** A scroll bar over a list of rows: mouse wheel, arrow boxes, clicking the track and dragging the thumb. */
final class ListScroller {
    private int x;
    private int y;
    private final int w;
    private int h;
    private int offset;
    private int max;
    private boolean dragging;

    ListScroller(int w, int h) {
        this.w = w;
        this.h = h;
    }

    void place(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /** Changes the track's height (for windows that size to the game window). */
    void resize(int h) {
        this.h = h;
    }

    /** Sets how many rows there are and how many fit; keeps the offset in range. */
    void setRows(int rows, int visible) {
        max = Math.max(0, rows - visible);
        offset = Mth.clamp(offset, 0, max);
    }

    int offset() {
        return offset;
    }

    void draw(GuiGraphicsExtractor g) {
        GuiUtil.scrollbar(g, x, y, w, h, max <= 0 ? -1 : (float) offset / max, 0);
    }

    boolean scrolled(double delta) {
        if (max <= 0 || delta == 0) return false;
        offset = Mth.clamp(offset - (int) Math.signum(delta), 0, max);
        return true;
    }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    boolean clicked(double mx, double my) {
        if (!contains(mx, my)) return false;
        if (max <= 0) return true;
        if (my < y + w) {
            offset = Math.max(0, offset - 1);
        } else if (my >= y + h - w) {
            offset = Math.min(max, offset + 1);
        } else {
            dragging = true;
            dragged(my);
        }
        return true;
    }

    boolean dragged(double my) {
        if (!dragging) return false;
        int track = h - 3 * w;
        float pos = track <= 0 ? 0 : (float) (my - (y + w) - w / 2.0) / track;
        offset = Mth.clamp(Math.round(pos * max), 0, max);
        return true;
    }

    void released() {
        dragging = false;
    }
}
