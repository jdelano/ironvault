package dev.ironvault.client;

import dev.ironvault.menu.StorageBusMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import dev.ironvault.client.widget.ThemedButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class StorageBusScreen extends IronvaultScreen<StorageBusMenu> {
    private Button modeButton;
    private Button accessButton;

    public StorageBusScreen(StorageBusMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 184);
        this.inventoryLabelY = 91;
    }

    @Override
    protected void init() {
        super.init();
        modeButton = addRenderableWidget(ThemedButton.builder(modeLabel(), b -> press(StorageBusMenu.BUTTON_TOGGLE_MODE))
                .bounds(leftPos + 7, topPos + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.storage_bus.filter_tooltip"))).build());
        accessButton = addRenderableWidget(ThemedButton.builder(accessLabel(), b -> press(StorageBusMenu.BUTTON_CYCLE_ACCESS))
                .bounds(leftPos + 89, topPos + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.storage_bus.access_tooltip"))).build());
        int y = topPos + 36;
        addRenderableWidget(ThemedButton.builder(Component.literal("-10"), b -> press(StorageBusMenu.BUTTON_PRIORITY_MINUS_10)).bounds(leftPos + 70, y, 22, 14).build());
        addRenderableWidget(ThemedButton.builder(Component.literal("-1"), b -> press(StorageBusMenu.BUTTON_PRIORITY_MINUS_1)).bounds(leftPos + 93, y, 16, 14).build());
        addRenderableWidget(ThemedButton.builder(Component.literal("+1"), b -> press(StorageBusMenu.BUTTON_PRIORITY_PLUS_1)).bounds(leftPos + 131, y, 16, 14).build());
        addRenderableWidget(ThemedButton.builder(Component.literal("+10"), b -> press(StorageBusMenu.BUTTON_PRIORITY_PLUS_10)).bounds(leftPos + 148, y, 22, 14).build());
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.clear_filter"), b -> press(StorageBusMenu.BUTTON_CLEAR))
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
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        GuiUtil.well(g, leftPos + 110, topPos + 36, 20, 14);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(font, Component.translatable("gui.ironvault.priority"), 8, 39, GuiUtil.label(), false);
        GuiUtil.centeredText(g, font, Component.literal(Integer.toString(menu.priority())), 120, 39, GuiUtil.fieldText());
        g.text(font, Component.translatable("gui.ironvault.storage_bus.hint"), 8, 78, GuiUtil.hint(), false);
    }
}
