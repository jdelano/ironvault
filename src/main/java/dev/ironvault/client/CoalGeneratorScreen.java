package dev.ironvault.client;

import dev.ironvault.power.CoalGeneratorBlockEntity;
import dev.ironvault.power.CoalGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class CoalGeneratorScreen extends AbstractContainerScreen<CoalGeneratorMenu> {
    private static final int BAR_X = 152;
    private static final int BAR_Y = 17;
    private static final int BAR_W = 12;
    private static final int BAR_H = 54;

    public CoalGeneratorScreen(CoalGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        GuiUtil.panel(g, x, y, imageWidth, imageHeight);
        GuiUtil.slots(g, menu, x, y);

        // Flame: shrinks as the current fuel item burns down.
        int fx = x + CoalGeneratorMenu.FUEL_X + 1;
        int fy = y + CoalGeneratorMenu.FUEL_Y - 18;
        g.fill(fx, fy, fx + 14, fy + 14, 0xFF8B8B8B);
        if (menu.burnTime() > 0 && menu.burnDuration() > 0) {
            int h = Math.max(1, 14 * menu.burnTime() / menu.burnDuration());
            g.fill(fx + 2, fy + 14 - h, fx + 12, fy + 14, 0xFFFF9A2E);
            g.fill(fx + 4, fy + 14 - Math.max(1, h * 2 / 3), fx + 10, fy + 14, 0xFFFFE07A);
        }

        // Energy bar
        GuiUtil.inset(g, x + BAR_X - 1, y + BAR_Y - 1, BAR_W + 2, BAR_H + 2);
        g.fill(x + BAR_X, y + BAR_Y, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFF2B2B2B);
        int filled = BAR_H * menu.energy() / CoalGeneratorBlockEntity.CAPACITY;
        if (filled > 0) {
            g.fill(x + BAR_X, y + BAR_Y + BAR_H - filled, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFFD94A2B);
            g.fill(x + BAR_X + 2, y + BAR_Y + BAR_H - filled, x + BAR_X + 4, y + BAR_Y + BAR_H, 0xFFFF8A6A);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
        Component status = menu.burnTime() > 0
                ? Component.translatable("gui.ironvault.generator.burning")
                : Component.translatable("gui.ironvault.generator.idle");
        g.text(font, status, 8, 22, 0xFF606060, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (isHovering(BAR_X, BAR_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.ironvault.energy",
                    String.format("%,d", menu.energy()), String.format("%,d", CoalGeneratorBlockEntity.CAPACITY)), mouseX, mouseY);
        }
    }
}
