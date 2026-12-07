package dev.ironvault.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Base for Ironvault container screens: draws the themed window (System 7 title bar or vanilla
 * panel) with the title, makes the System 7 close box work, and draws the inventory label.
 */
public abstract class IronvaultScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected IronvaultScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /** Draws the main window and the frames behind its slots. */
    protected void extractWindow(GuiGraphicsExtractor g) {
        GuiUtil.window(g, font, leftPos, topPos, imageWidth, imageHeight, title);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // The title is part of the window (see extractWindow).
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.label(), false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && GuiUtil.onCloseBox(event.x(), event.y(), leftPos, topPos)) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
