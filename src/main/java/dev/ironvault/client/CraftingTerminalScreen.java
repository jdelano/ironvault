package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.packet.GridActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Crafting Terminal: a terminal with a 3x3 grid that refills from storage. */
public class CraftingTerminalScreen extends GridScreen<CraftingTerminalMenu> {
    public CraftingTerminalScreen(CraftingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void initSection() {
        int x = leftPos + layout.dx();
        int y = topPos + layout.sectionY();
        IconButton clear = IconButton.of(x + CraftingTerminalMenu.CRAFT_X - 16, y, Icons.CLEAR,
                () -> Component.translatable("gui.ironvault.clear_grid"), b -> sendAction(ItemResource.EMPTY, GridActionPayload.CLEAR_CRAFTING_GRID));
        addRenderableWidget(clear);
    }

    @Override
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + layout.dx();
        int y = topPos + layout.sectionY();
        int rx = x + CraftingTerminalMenu.RESULT_X;
        int ry = y + CraftingTerminalMenu.RESULT_DY;
        GuiUtil.icon(g, ARROW, rx - 30, ry, 22, 16, GuiUtil.label());
        // Large vanilla-style result slot
        GuiUtil.inset(g, rx - 5, ry - 5, 26, 26);
    }

    static final String[] ARROW = {
            "..........#....",
            "..........##...",
            "###############",
            "..........##...",
            "..........#...."};
}
