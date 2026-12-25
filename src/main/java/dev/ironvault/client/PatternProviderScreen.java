package dev.ironvault.client;

import dev.ironvault.crafting.PatternProviderMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Pattern Provider: nine processing pattern slots, the blocking-mode and redstone-pulse tick boxes, and the FE Card
 * in the upgrade panel, with the power priority under it while a card is in.
 */
public class PatternProviderScreen extends IronvaultScreen<PatternProviderMenu> {
    private final int boxX;
    private final int boxY;
    /** The redstone-pulse tick box, under the blocking one. */
    private final int pulseY;
    private @org.jspecify.annotations.Nullable PriorityControl priority;

    public PatternProviderScreen(PatternProviderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.width(), menu.inventoryY() + 82);
        boxX = menu.gridX();
        boxY = menu.inventoryY() - 37;
        // The inventory is centred in the Advanced Pattern Provider's wider window, and so is its label
        inventoryLabelX = menu.inventoryX();
        pulseY = boxY + 13;
    }

    @Override
    protected void init() {
        super.init();
        priority = new PriorityControl(leftPos, topPos, imageWidth, menu.panelSlots(), menu::hasEnergyCard, menu::priority, delta -> press(switch (delta) {
            case 1 -> PatternProviderMenu.BUTTON_PRIORITY_UP;
            case -1 -> PatternProviderMenu.BUTTON_PRIORITY_DOWN;
            case 10 -> PatternProviderMenu.BUTTON_PRIORITY_UP_10;
            default -> PatternProviderMenu.BUTTON_PRIORITY_DOWN_10;
        }), this::addRenderableWidget);
    }

    private void press(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (priority != null) priority.tick();
    }

    @Override
    protected int upgradePanelExtra() {
        return menu.hasEnergyCard() ? PriorityControl.HEIGHT : 0;
    }

    private boolean onBox(String key, int y, double mx, double my) {
        return isHovering(boxX, y - 1, 12 + font.width(Component.translatable(key)), 11, mx, my);
    }

    private boolean onBlocking(double mx, double my) {
        return onBox("gui.ironvault.provider.blocking", boxY, mx, my);
    }

    private boolean onPulse(double mx, double my) {
        return onBox("gui.ironvault.provider.pulse", pulseY, mx, my);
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
        GuiUtil.checkbox(g, leftPos + boxX, topPos + boxY, 9, menu.blocking(), true);
        GuiUtil.checkbox(g, leftPos + boxX, topPos + pulseY, 9, menu.redstonePulse(), true);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(font, Component.translatable("gui.ironvault.provider.blocking"), boxX + 13, boxY + 1, GuiUtil.label(), false);
        g.text(font, Component.translatable("gui.ironvault.provider.pulse"), boxX + 13, pulseY + 1, GuiUtil.label(), false);
        // Rows a Stack Upgrade would open
        for (int i = menu.unlockedPatterns(); i < menu.patternSlots(); i++) AutocrafterScreen.lockedSlot(g, menu.slots.get(i));
        if (priority != null) priority.extractLabel(g, font);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        if (priority != null && priority.hovered(leftPos, topPos, mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(priority.tooltip(), 200), mouseX, mouseY);
            return;
        }
        String key = onBlocking(mouseX, mouseY) ? "gui.ironvault.provider.blocking.tooltip"
                : onPulse(mouseX, mouseY) ? "gui.ironvault.provider.pulse.tooltip" : null;
        if (key == null) return;
        g.setTooltipForNextFrame(font, font.split(Component.translatable(key).withStyle(ChatFormatting.GRAY), 200), mouseX, mouseY);
    }
}
