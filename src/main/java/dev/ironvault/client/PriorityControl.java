package dev.ironvault.client;

import dev.ironvault.menu.UpgradePanel;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * An FE Card's power priority, under the card in the upgrade panel: a "+" button, the value, a "-" button (Shift
 * for steps of ten). It only shows while the card is in.
 */
final class PriorityControl {
    /** Height it adds to the upgrade panel. */
    static final int HEIGHT = 36;
    private static final int BUTTON_H = 11;

    private final Supplier<Boolean> shown;
    private final IntSupplier value;
    private final Button up;
    private final Button down;
    private final int x;
    private final int y;

    /**
     * @param press   sends a menu button: called with {@code +1}, {@code -1}, {@code +10} or {@code -10}
     * @param cards   how many card slots are above it
     */
    PriorityControl(int leftPos, int topPos, int imageWidth, int cards, Supplier<Boolean> shown, IntSupplier value, Consumer<Integer> press,
                    Consumer<Button> add) {
        this.shown = shown;
        this.value = value;
        this.x = UpgradePanel.slotX(imageWidth) - 1;
        this.y = UpgradePanel.controlsY(cards);
        up = dev.ironvault.client.widget.ThemedButton.builder(Component.literal("+"),
                b -> press.accept(Minecraft.getInstance().hasShiftDown() ? 10 : 1)).bounds(leftPos + x, topPos + y, 18, BUTTON_H).build();
        down = dev.ironvault.client.widget.ThemedButton.builder(Component.literal("-"),
                b -> press.accept(Minecraft.getInstance().hasShiftDown() ? -10 : -1)).bounds(leftPos + x, topPos + y + 23, 18, BUTTON_H).build();
        add.accept(up);
        add.accept(down);
        tick();
    }

    /** Shows or hides the buttons with the card. */
    void tick() {
        boolean visible = shown.get();
        up.visible = visible;
        down.visible = visible;
    }

    /** The value between the buttons (window coordinates, from extractLabels). */
    void extractLabel(GuiGraphicsExtractor g, Font font) {
        if (!shown.get()) return;
        GuiUtil.centeredText(g, font, Component.literal(Integer.toString(value.getAsInt())), x + 9, y + 13, GuiUtil.label());
    }

    /** Whether the mouse (screen coordinates) is over it, for its tooltip. */
    boolean hovered(int leftPos, int topPos, double mx, double my) {
        return shown.get() && mx >= leftPos + x && mx < leftPos + x + 18 && my >= topPos + y && my < topPos + y + HEIGHT - 2;
    }

    Component tooltip() {
        return Component.translatable("gui.ironvault.energy.priority.value", value.getAsInt()).append("\n")
                .append(Component.translatable("gui.ironvault.energy.priority.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
