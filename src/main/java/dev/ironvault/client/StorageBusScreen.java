package dev.ironvault.client;

import dev.ironvault.menu.StorageBusMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class StorageBusScreen extends AbstractContainerScreen<StorageBusMenu> {
    private Button modeButton;
    private Button accessButton;

    public StorageBusScreen(StorageBusMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 184);
        this.inventoryLabelY = 91;
    }

    @Override
    protected void init() {
        super.init();
        modeButton = addRenderableWidget(Button.builder(modeLabel(), b -> press(StorageBusMenu.BUTTON_TOGGLE_MODE))
                .bounds(leftPos + 7, topPos + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.storage_bus.filter_tooltip"))).build());
        accessButton = addRenderableWidget(Button.builder(accessLabel(), b -> press(StorageBusMenu.BUTTON_CYCLE_ACCESS))
                .bounds(leftPos + 89, topPos + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.storage_bus.access_tooltip"))).build());
        int y = topPos + 36;
        addRenderableWidget(Button.builder(Component.literal("-10"), b -> press(StorageBusMenu.BUTTON_PRIORITY_MINUS_10)).bounds(leftPos + 70, y, 22, 14).build());
        addRenderableWidget(Button.builder(Component.literal("-1"), b -> press(StorageBusMenu.BUTTON_PRIORITY_MINUS_1)).bounds(leftPos + 93, y, 16, 14).build());
        addRenderableWidget(Button.builder(Component.literal("+1"), b -> press(StorageBusMenu.BUTTON_PRIORITY_PLUS_1)).bounds(leftPos + 131, y, 16, 14).build());
        addRenderableWidget(Button.builder(Component.literal("+10"), b -> press(StorageBusMenu.BUTTON_PRIORITY_PLUS_10)).bounds(leftPos + 148, y, 22, 14).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.ironvault.clear_filter"), b -> press(StorageBusMenu.BUTTON_CLEAR))
                .bounds(leftPos + 135, topPos + 77, 34, 12).build());
    }

    private Component modeLabel() {
        return Component.translatable(menu.isWhitelist() ? "gui.ironvault.storage_bus.allow" : "gui.ironvault.storage_bus.block");
    }

    private Component accessLabel() {
        return Component.translatable("gui.ironvault.access." + menu.access().name().toLowerCase(Locale.ROOT));
    }

    private void press(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        modeButton.setMessage(modeLabel());
        accessButton.setMessage(accessLabel());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GuiUtil.panel(g, leftPos, topPos, imageWidth, imageHeight);
        GuiUtil.slots(g, menu, leftPos, topPos);
        GuiUtil.inset(g, leftPos + 110, topPos + 36, 20, 14);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        g.text(font, Component.translatable("gui.ironvault.priority"), 8, 39, GuiUtil.LABEL, false);
        g.centeredText(font, Component.literal(Integer.toString(menu.priority())), 120, 39, 0xFFFFFFFF);
        g.text(font, Component.translatable("gui.ironvault.storage_bus.hint"), 8, 78, 0xFF606060, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }
}
