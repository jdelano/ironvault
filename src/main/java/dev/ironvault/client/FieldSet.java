package dev.ironvault.client;

import dev.ironvault.packet.MenuTextPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The text fields of a menu screen. Each field sends its text to the server (as a {@link MenuTextPayload}) once
 * typing pauses, on Enter or Tab, when another part of the window is clicked and when the window closes.
 */
public final class FieldSet {
    private static final int TYPING_PAUSE = 8;

    private final int containerId;
    private final List<Field> fields = new ArrayList<>();

    private static final class Field {
        final EditBox box;
        final int id;
        final int x, y, w;
        int sendIn = -1;
        String sent;

        Field(EditBox box, int id, int x, int y, int w, String sent) {
            this.box = box;
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.sent = sent;
        }
    }

    public FieldSet(int containerId) {
        this.containerId = containerId;
    }

    /** A field drawn in a 13-pixel-high frame at (x, y), screen coordinates. Add the returned box to the screen. */
    public EditBox add(Font font, int x, int y, int w, int id, String value, int maxLength, Predicate<String> filter, Component name) {
        EditBox box = new dev.ironvault.client.widget.FlatEditBox(font, x + 3, y + 2, w - 5, 10, name);
        box.setBordered(false);
        box.setTextColor(GuiUtil.fieldText());
        box.setTextShadow(!GuiUtil.system7());
        box.setMaxLength(maxLength);
        box.setFilter(filter);
        box.setValue(value);
        Field field = new Field(box, id, x, y, w, value);
        box.setResponder(s -> field.sendIn = TYPING_PAUSE);
        fields.add(field);
        return box;
    }

    public void tick() {
        for (Field f : fields) if (f.sendIn > 0 && --f.sendIn == 0) send(f);
    }

    private void send(Field f) {
        f.sendIn = -1;
        String value = f.box.getValue();
        if (value.equals(f.sent)) return;
        f.sent = value;
        ClientPacketDistributor.sendToServer(new MenuTextPayload(containerId, f.id, value));
    }

    public void flush() {
        for (Field f : fields) if (f.sendIn > 0) send(f);
    }

    /** Shows a new value in a field nobody is typing in (the server changed it), without sending it back. */
    public void show(int id, String value) {
        for (Field f : fields) {
            if (f.id != id || f.box.isFocused() || f.sendIn > 0 || f.box.getValue().equals(value)) continue;
            f.box.setValue(value);
            f.sent = value;
            f.sendIn = -1;
        }
    }

    public boolean typing() {
        for (Field f : fields) if (f.box.visible && f.box.isFocused()) return true;
        return false;
    }

    /** Frames for the visible fields. */
    public void drawFrames(GuiGraphicsExtractor g) {
        for (Field f : fields) if (f.box.visible) GuiUtil.textField(g, f.x, f.y, f.w, 13);
    }

    /** Keys go to the focused field, except Escape; Enter ends typing and Tab moves on. Returns whether it took the key. */
    public boolean keyPressed(KeyEvent event, net.minecraft.client.gui.screens.Screen screen) {
        if (!typing() || event.isEscape()) return false;
        int at = -1;
        for (int i = 0; i < fields.size(); i++) if (fields.get(i).box.isFocused()) at = i;
        if (event.key() == 257 || event.key() == 335 || event.key() == 258) { // Enter, keypad Enter, Tab
            flush();
            for (Field f : fields) f.box.setFocused(false);
            screen.setFocused(null);
            if (event.key() == 258) {
                for (int i = 1; i <= fields.size(); i++) {
                    EditBox next = fields.get((at + i) % fields.size()).box;
                    if (!next.visible) continue;
                    screen.setFocused(next);
                    next.setFocused(true);
                    break;
                }
            }
            return true;
        }
        fields.get(at).box.keyPressed(event);
        return true;
    }

    /** A click outside every field ends typing. */
    public void mouseClicked(MouseButtonEvent event) {
        for (Field f : fields) if (f.box.visible && f.box.isMouseOver(event.x(), event.y())) return;
        flush();
        for (Field f : fields) f.box.setFocused(false);
    }
}
