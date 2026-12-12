package dev.ironvault.client;

import dev.ironvault.crafting.PatternProviderMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Pattern Provider: nine processing pattern slots and the blocking-mode and redstone-pulse tick boxes. */
public class PatternProviderScreen extends IronvaultScreen<PatternProviderMenu> {
    private static final int BOX_X = 8;
    private static final int BOX_Y = 79;
    /** The redstone-pulse tick box, under the blocking one. */
    private static final int PULSE_Y = 92;

    public PatternProviderScreen(PatternProviderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, PatternProviderMenu.INVENTORY_Y + 82);
    }

    private boolean onBox(String key, int y, double mx, double my) {
        return isHovering(BOX_X, y - 1, 12 + font.width(Component.translatable(key)), 11, mx, my);
    }

    private boolean onBlocking(double mx, double my) {
        return onBox("gui.ironvault.provider.blocking", BOX_Y, mx, my);
    }

    private boolean onPulse(double mx, double my) {
        return onBox("gui.ironvault.provider.pulse", PULSE_Y, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int button = onBlocking(event.x(), event.y()) ? PatternProviderMenu.BUTTON_BLOCKING
                : onPulse(event.x(), event.y()) ? PatternProviderMenu.BUTTON_PULSE : -1;
        if (event.button() == 0 && button >= 0) {
            if (menu.clickMenuButton(minecraft.player, button)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        GuiUtil.checkbox(g, leftPos + BOX_X, topPos + BOX_Y, 9, menu.blocking(), true);
        GuiUtil.checkbox(g, leftPos + BOX_X, topPos + PULSE_Y, 9, menu.redstonePulse(), true);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(font, Component.translatable("gui.ironvault.provider.blocking"), BOX_X + 13, BOX_Y + 1, GuiUtil.label(), false);
        g.text(font, Component.translatable("gui.ironvault.provider.pulse"), BOX_X + 13, PULSE_Y + 1, GuiUtil.label(), false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        String key = onBlocking(mouseX, mouseY) ? "gui.ironvault.provider.blocking.tooltip"
                : onPulse(mouseX, mouseY) ? "gui.ironvault.provider.pulse.tooltip" : null;
        if (key == null) return;
        g.setTooltipForNextFrame(font, font.split(Component.translatable(key).withStyle(ChatFormatting.GRAY), 200), mouseX, mouseY);
    }
}
