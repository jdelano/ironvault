package dev.ironvault.client;

import dev.ironvault.crafting.AutocrafterMenu;
import dev.ironvault.crafting.CraftingJob;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import dev.ironvault.client.widget.ThemedButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class AutocrafterScreen extends IronvaultScreen<AutocrafterMenu> {
    private Button cancelButton;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        cancelButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.autocrafter.cancel"), b -> {
            if (menu.clickMenuButton(minecraft.player, AutocrafterMenu.BUTTON_CANCEL)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutocrafterMenu.BUTTON_CANCEL);
            }
        }).bounds(leftPos + 120, topPos + 56, 48, 14).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cancelButton.active = menu.hasJob();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        if (menu.hasJob() && menu.stepCount() > 0) {
            int x = leftPos + 72;
            int y = topPos + 46;
            int w = 96;
            GuiUtil.inset(g, x - 1, y - 1, w + 2, 6);
            g.fill(x, y, x + w, y + 4, GuiUtil.well());
            double progress = (menu.step() + (menu.stepCrafts() == 0 ? 0 : (double) menu.stepDone() / menu.stepCrafts())) / menu.stepCount();
            g.fill(x, y, x + (int) (w * Math.min(1, progress)), y + 4, 0xFF3FD14A);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        if (menu.hasJob()) {
            g.text(font, Component.translatable("gui.ironvault.autocrafter.crafting", menu.amount()), 72, 22, GuiUtil.label(), false);
            Component status = switch (menu.status()) {
                case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
                case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
                case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
                case CraftingJob.STATUS_WAITING_RESULTS -> Component.translatable("gui.ironvault.autocrafter.waiting_results");
                default -> Component.translatable("gui.ironvault.autocrafter.step", Math.min(menu.step() + 1, menu.stepCount()), menu.stepCount());
            };
            boolean fine = menu.status() == CraftingJob.STATUS_RUNNING || menu.status() == CraftingJob.STATUS_WAITING_RESULTS;
            g.text(font, status, 72, 34, fine ? GuiUtil.hint() : 0xFFC03020, false);
            if (menu.queueSize() > 1) g.text(font, Component.translatable("gui.ironvault.autocrafter.queued", menu.queueSize() - 1), 70, 74, GuiUtil.hint(), false);
        } else {
            g.text(font, Component.translatable("gui.ironvault.autocrafter.idle"), 72, 22, GuiUtil.hint(), false);
            g.text(font, Component.translatable("gui.ironvault.autocrafter.hint"), 72, 34, 0xFF808080, false);
        }
    }
}
