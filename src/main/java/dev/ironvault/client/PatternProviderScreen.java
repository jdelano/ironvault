package dev.ironvault.client;

import dev.ironvault.crafting.PatternProviderMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Pattern Provider: nine processing pattern slots and the blocking-mode tick box. */
public class PatternProviderScreen extends IronvaultScreen<PatternProviderMenu> {
    private static final int BOX_X = 8;
    private static final int BOX_Y = 79;

    public PatternProviderScreen(PatternProviderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, PatternProviderMenu.INVENTORY_Y + 82);
    }

    private boolean onBlocking(double mx, double my) {
        Component label = Component.translatable("gui.ironvault.provider.blocking");
        return isHovering(BOX_X, BOX_Y - 1, 12 + font.width(label), 11, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && onBlocking(event.x(), event.y())) {
            if (menu.clickMenuButton(minecraft.player, PatternProviderMenu.BUTTON_BLOCKING)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PatternProviderMenu.BUTTON_BLOCKING);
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
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(font, Component.translatable("gui.ironvault.provider.blocking"), BOX_X + 13, BOX_Y + 1, GuiUtil.label(), false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || !onBlocking(mouseX, mouseY)) return;
        g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.provider.blocking.tooltip")
                .withStyle(ChatFormatting.GRAY), 200), mouseX, mouseY);
    }
}
