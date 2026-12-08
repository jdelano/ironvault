package dev.ironvault.client.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A text box whose grey hint follows the box's text shadow setting. The game's EditBox always draws its hint with a
 * shadow, which looks smudged in the flat System 7 windows.
 */
public class FlatEditBox extends EditBox {
    private final Font font;
    private @Nullable Component flatHint;

    public FlatEditBox(Font font, int x, int y, int width, int height, Component narration) {
        super(font, x, y, width, height, narration);
        this.font = font;
    }

    @Override
    public void setHint(Component hint) {
        flatHint = hint;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractWidgetRenderState(graphics, mouseX, mouseY, a);
        if (!isVisible() || flatHint == null || !getValue().isEmpty() || isFocused()) return;
        int x = getX() + (isBordered() ? 4 : 0);
        int y = isBordered() ? getY() + (getHeight() - 8) / 2 : getY();
        graphics.text(font, flatHint, x, y, 0xFFFFFFFF, getTextShadow());
    }
}
