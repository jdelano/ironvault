package dev.ironvault.client.widget;

import dev.ironvault.client.GuiUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A push button drawn in the current theme: a rounded System 7 button, or the vanilla sprite. */
public class ThemedButton extends Button {
    protected ThemedButton(Button.Builder builder) {
        super(builder);
    }

    /** Like {@link Button#builder}, but {@code build()} makes a themed button. */
    public static Button.Builder builder(Component message, Button.OnPress onPress) {
        return new Button.Builder(message, onPress) {
            @Override
            public Button build() {
                return new ThemedButton(this);
            }
        };
    }

    protected boolean isPressed() {
        return active && isHovered() && Minecraft.getInstance().mouseHandler.isLeftPressed();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        if (!GuiUtil.system7()) {
            extractDefaultSprite(g);
            extractDefaultLabel(g.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
            return;
        }
        int color = GuiUtil.buttonFace(g, getX(), getY(), getWidth(), getHeight(), active, isHoveredOrFocused(), isPressed());
        Font font = Minecraft.getInstance().font;
        String text = getMessage().getString();
        int room = getWidth() - 4;
        if (font.width(text) > room) text = font.plainSubstrByWidth(text, room);
        g.text(font, text, getX() + (getWidth() - font.width(text) + 1) / 2, getY() + (getHeight() - 8) / 2, color, false);
    }
}
