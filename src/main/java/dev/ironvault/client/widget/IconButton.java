package dev.ironvault.client.widget;

import dev.ironvault.client.GuiUtil;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A small square tool button showing a pixel icon (or an item), with an optional "on" state.
 * The icon and tooltip are re-read every frame, so cycling buttons stay current.
 */
public class IconButton extends Button {
    private final Supplier<String[]> icon;
    private final @Nullable Supplier<ItemStack> item;
    private final BooleanSupplier on;
    private final @Nullable Supplier<Component> tooltip;
    private @Nullable Component lastTooltip;
    private boolean frameless;
    /** Maps the theme's icon colour to the one to draw, for icons whose colour shows a state. */
    private java.util.function.IntUnaryOperator tint = java.util.function.IntUnaryOperator.identity();
    /** A second icon drawn over the first in its own colour (e.g. a strike-through), or null. */
    private @Nullable Supplier<String @Nullable []> overlay;
    private java.util.function.IntUnaryOperator overlayColor = java.util.function.IntUnaryOperator.identity();

    public IconButton(int x, int y, int w, int h, Supplier<String[]> icon, @Nullable Supplier<ItemStack> item, BooleanSupplier on,
                      @Nullable Supplier<Component> tooltip, Button.OnPress onPress) {
        super(x, y, w, h, Component.empty(), onPress, DEFAULT_NARRATION);
        this.icon = icon;
        this.item = item;
        this.on = on;
        this.tooltip = tooltip;
        refreshTooltip();
    }

    public static IconButton of(int x, int y, String[] icon, Supplier<Component> tooltip, Button.OnPress onPress) {
        return new IconButton(x, y, 12, 12, () -> icon, null, () -> false, tooltip, onPress);
    }

    /** An 18x18 terminal toolbar button. */
    public static IconButton tool(int x, int y, Supplier<String[]> icon, BooleanSupplier on, Supplier<Component> tooltip, Button.OnPress onPress) {
        return new IconButton(x, y, 18, 18, icon, null, on, tooltip, onPress);
    }

    /** Draws only the icon (darker on hover), e.g. for the clear button inside a text field. */
    public IconButton frameless() {
        this.frameless = true;
        return this;
    }

    /** Draws the icon in {@code tint} applied to the theme's icon colour. */
    public IconButton tint(java.util.function.IntUnaryOperator tint) {
        this.tint = tint;
        return this;
    }

    /** Draws {@code overlay} (when it gives one) over the icon, in {@code color} applied to the theme's icon colour. */
    public IconButton overlay(Supplier<String @Nullable []> overlay, java.util.function.IntUnaryOperator color) {
        this.overlay = overlay;
        this.overlayColor = color;
        return this;
    }

    private void refreshTooltip() {
        if (tooltip == null) return;
        Component text = tooltip.get();
        if (!text.equals(lastTooltip)) {
            lastTooltip = text;
            setTooltip(Tooltip.create(text));
            setMessage(text);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        refreshTooltip();
        boolean pressed = active && isHovered() && Minecraft.getInstance().mouseHandler.isLeftPressed();
        if (frameless) {
            int c = GuiUtil.system7() ? (isHovered() ? 0xFF000000 : 0xFF808080) : (isHovered() ? 0xFFFFFFFF : 0xFFA0A0A0);
            GuiUtil.icon(g, icon.get(), getX(), getY(), getWidth(), getHeight(), c);
            return;
        }
        int color = GuiUtil.toolFace(g, getX(), getY(), getWidth(), getHeight(), active, isHoveredOrFocused(), pressed, on.getAsBoolean());
        // The face looks pushed in while pressed: move the icon with it
        int shift = pressed && GuiUtil.system7() ? 1 : 0;
        if (item != null) {
            g.item(item.get(), getX() + (getWidth() - 16) / 2 + shift, getY() + (getHeight() - 16) / 2 + shift);
        } else {
            GuiUtil.icon(g, icon.get(), getX() + shift, getY() + shift, getWidth(), getHeight(), active ? tint.applyAsInt(color) : color);
            String[] over = overlay != null ? overlay.get() : null;
            if (over != null) GuiUtil.icon(g, over, getX() + shift, getY() + shift, getWidth(), getHeight(), active ? overlayColor.applyAsInt(color) : color);
        }
    }
}
