package dev.ironvault.client;

import dev.ironvault.menu.TransferMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Filter screen for the Importer and Exporter. */
public class TransferScreen extends AbstractContainerScreen<TransferMenu> {
    private Button modeButton;

    public TransferScreen(TransferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        if (menu.isImporter()) {
            modeButton = addRenderableWidget(Button.builder(modeLabel(), b -> pressButton(TransferMenu.BUTTON_TOGGLE_MODE))
                    .bounds(leftPos + 7, topPos + 17, 110, 16)
                    .tooltip(Tooltip.create(Component.translatable("gui.ironvault.mode.tooltip"))).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.ironvault.clear_filter"), b -> pressButton(TransferMenu.BUTTON_CLEAR))
                .bounds(leftPos + imageWidth - 55, topPos + 17, 48, 16).build());
    }

    private Component modeLabel() {
        return Component.translatable(menu.isWhitelist() ? "gui.ironvault.mode.whitelist" : "gui.ironvault.mode.blacklist");
    }

    private void pressButton(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (modeButton != null) modeButton.setMessage(modeLabel());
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
        Component hint = Component.translatable(menu.isImporter() ? "gui.ironvault.importer.hint" : "gui.ironvault.exporter.hint");
        g.text(font, hint, 8, TransferMenu.FILTER_Y + 20, 0xFF606060, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }
}
