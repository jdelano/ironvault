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

    /** Bounds of the upgrade side panel, relative to the window. */
    public static final int PANEL_X = 176 + 1;
    public static final int PANEL_W = 28;
    public static final int PANEL_H = 4 * 18 + 14;

    public java.util.List<net.minecraft.client.renderer.Rect2i> getExtraAreas() {
        return java.util.List.of(new net.minecraft.client.renderer.Rect2i(leftPos + PANEL_X, topPos, PANEL_W, PANEL_H));
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        boolean inPanel = mx >= xo + PANEL_X && mx < xo + PANEL_X + PANEL_W && my >= yo && my < yo + PANEL_H;
        return !inPanel && super.hasClickedOutside(mx, my, xo, yo);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GuiUtil.panel(g, leftPos + PANEL_X, topPos, PANEL_W, PANEL_H);
        GuiUtil.panel(g, leftPos, topPos, imageWidth, imageHeight);
        GuiUtil.slots(g, menu, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        int status = menu.status();
        if (status == dev.ironvault.bus.TransferPart.STATUS_OK) {
            Component hint = Component.translatable(menu.isImporter() ? "gui.ironvault.importer.hint" : "gui.ironvault.exporter.hint");
            g.text(font, hint, 8, TransferMenu.FILTER_Y + 20, 0xFF606060, false);
        } else {
            String key = switch (status) {
                case dev.ironvault.bus.TransferPart.STATUS_NO_INVENTORY -> "gui.ironvault.status.no_inventory";
                case dev.ironvault.bus.TransferPart.STATUS_NO_NETWORK -> "gui.ironvault.status.no_network";
                default -> "gui.ironvault.status.no_power";
            };
            g.text(font, Component.translatable(key), 8, TransferMenu.FILTER_Y + 20, 0xFFC03020, false);
        }
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }
}
