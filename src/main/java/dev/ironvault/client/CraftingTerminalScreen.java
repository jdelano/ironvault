package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.packet.GridActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Crafting Terminal: a terminal with a 3x3 grid that refills from storage. */
public class CraftingTerminalScreen extends GridScreen<CraftingTerminalMenu> {
    public CraftingTerminalScreen(CraftingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected @Nullable Component sectionLabel() {
        return Component.translatable("gui.ironvault.section.crafting");
    }

    @Override
    protected void initSection() {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        addRenderableWidget(IconButton.of(x + CraftingTerminalMenu.CLEAR_X, y - 1, Icons.CLEAR,
                () -> Component.translatable("gui.ironvault.clear_grid"), b -> sendAction(ItemResource.EMPTY, GridActionPayload.CLEAR_CRAFTING_GRID)));
    }

    @Override
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        GuiUtil.bigArrow(g, x + CraftingTerminalMenu.ARROW_X, y + CraftingTerminalMenu.RESULT_DY + 2, GuiUtil.label());
        GuiUtil.bigCell(g, x + CraftingTerminalMenu.RESULT_X, y + CraftingTerminalMenu.RESULT_DY);
    }
}
