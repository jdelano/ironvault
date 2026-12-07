package dev.ironvault.client;

import dev.ironvault.block.entity.AntennaBlockEntity;
import dev.ironvault.menu.AntennaMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class AntennaScreen extends AbstractContainerScreen<AntennaMenu> {
    public AntennaScreen(AntennaMenu menu, Inventory inventory, Component title) {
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
        int range = AntennaBlockEntity.range(menu.upgrades());
        Component text = range < 0 ? Component.translatable("gui.ironvault.antenna.unlimited")
                : Component.translatable("gui.ironvault.antenna.range", range);
        g.text(font, text, (imageWidth - font.width(text)) / 2, 46, GuiUtil.LABEL, false);
        Component hint = Component.translatable("gui.ironvault.antenna.hint");
        g.text(font, hint, (imageWidth - font.width(hint)) / 2, 58, 0xFF606060, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }
}
