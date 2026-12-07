package dev.ironvault.client;

import dev.ironvault.menu.DiskDriveMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class DiskDriveScreen extends AbstractContainerScreen<DiskDriveMenu> {
    public DiskDriveScreen(DiskDriveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GuiUtil.panel(g, leftPos, topPos, imageWidth, imageHeight);
        GuiUtil.slots(g, menu, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }
}
