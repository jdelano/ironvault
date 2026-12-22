package dev.ironvault.client;

import dev.ironvault.menu.PatternAccessMenu;
import dev.ironvault.menu.PatternHolder;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.ironvault.menu.PatternAccessMenu.*;

/**
 * The Pattern Access Terminal: every pattern holder on the network (icon, name, its pattern slots: one grid of rows
 * for an Advanced Autocrafter), as many as fit, above the player's inventory.
 */
public class PatternAccessScreen extends IronvaultScreen<PatternAccessMenu> {
    private static final int SCROLL_W = 12;

    /** Layout: the list's height, how far right the list and inventory sit, and the inventory's top. */
    private int listH = VISIBLE_ROWS * ROW_H;
    private int dx;
    private int inventoryY = INVENTORY_Y;
    private final ListScroller scroller = new ListScroller(SCROLL_W, VISIBLE_ROWS * ROW_H);
    private int shown = -1;

    public PatternAccessScreen(PatternAccessMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        if (menu.universalTab() != null) {
            // Same window as the Universal Terminal's other tabs: the inventory where theirs is, the rows above it
            var layout = GridScreen.universalLayout(width, height, menu.wireless());
            imageWidth = layout.width();
            imageHeight = layout.height();
            dx = layout.sectionX() - SLOTS_X;
            inventoryY = layout.invY();
            listH = inventoryY - 19 - LIST_Y;
            menu.applyLayout(listH, dx, inventoryY);
            shown = -1;
        }
        inventoryLabelX = SLOTS_X + dx;
        inventoryLabelY = inventoryY - 11;
        super.init();
        addTerminalTabs();
        scroller.resize(listH);
        scroller.place(leftPos + SCROLL_X + dx, topPos + LIST_Y);
        // The scroll bar reaches the first row from which the rest all fit
        scroller.setRows(menu.holders().size(), menu.holders().size() - menu.lastFirst());
        syncRows();
    }

    /** Moves the slots to match the scroll position. */
    private void syncRows() {
        if (shown != scroller.offset()) {
            shown = scroller.offset();
            menu.showRows(shown);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        syncRows();
        extractWindow(g);
        int x = leftPos + LIST_X + dx - 2;
        int y = topPos + LIST_Y - 2;
        GuiUtil.well(g, x, y, SCROLL_X - LIST_X, listH + 2);
        scroller.draw(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        List<PatternHolder> holders = menu.holders();
        if (holders.isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.access.none"), x + (SCROLL_X - LIST_X) / 2,
                    y + listH / 2, SCROLL_X - LIST_X - 8, GuiUtil.hint());
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        List<PatternHolder> holders = menu.holders();
        int text = GuiUtil.system7() ? 0xFF000000 : 0xFFE0E0E0;
        int first = scroller.offset();
        int[] tops = menu.rowTops(first);
        for (int index = first; index < holders.size() && tops[index] >= 0; index++) {
            // A machine's name and icon go on its first row (or the top row, when its first is scrolled away)
            if (!menu.hasName(index, first)) continue;
            PatternHolder holder = holders.get(index);
            int ry = LIST_Y + tops[index];
            g.item(holder.icon(), LIST_X + dx, ry + ROW_SLOT_Y);
            GuiUtil.fittedText(g, font, holder.name(), SLOTS_X + dx, ry + 1, PatternHolder.SLOTS * 18, text);
        }
    }

    /**
     * A pattern draws as what it makes (with how many, if more than one), so you can see at a glance which
     * pattern makes what. Its tooltip is still the pattern's.
     */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, net.minecraft.world.inventory.Slot slot,
                                      @org.jspecify.annotations.Nullable String itemCount) {
        dev.ironvault.crafting.PatternData data = slot instanceof PatternSlot ? dev.ironvault.crafting.PatternItem.data(stack) : null;
        if (data == null) {
            super.renderSlotContents(g, stack, slot, itemCount);
            return;
        }
        if (data.mainOutput() instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid && !fluid.isEmpty()) {
            FluidRender.icon(g, fluid, slot.x, slot.y);
            GuiUtil.smallCount(g, font, FluidRender.shortAmount(data.mainAmount()), slot.x, slot.y);
            return;
        }
        g.item(data.output(), slot.x, slot.y);
        if (data.outputCount() > 1) GuiUtil.smallCount(g, font, String.valueOf(data.outputCount()), slot.x, slot.y);
    }

    /** The holder whose icon or name is under the mouse, or -1. */
    private int holderAt(double mx, double my) {
        double x = mx - leftPos - dx;
        double y = my - topPos - LIST_Y;
        if (y < 0 || y >= listH) return -1;
        int first = scroller.offset();
        int[] tops = menu.rowTops(first);
        for (int index = first; index < menu.holders().size() && tops[index] >= 0; index++) {
            if (!menu.hasName(index, first)) continue;
            double inRow = y - tops[index];
            boolean onIcon = x >= LIST_X && x < LIST_X + 16 && inRow >= ROW_SLOT_Y && inRow < ROW_SLOT_Y + 16;
            boolean onName = x >= SLOTS_X && x < SLOTS_X + PatternHolder.SLOTS * 18 && inRow >= 0 && inRow < ROW_SLOT_Y - 1;
            if (onIcon || onName) return index;
        }
        return -1;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        int index = holderAt(mouseX, mouseY);
        if (index < 0) return;
        PatternHolder holder = menu.holders().get(index);
        BlockPos pos = holder.pos();
        g.setTooltipForNextFrame(font, List.<net.minecraft.util.FormattedCharSequence>of(
                holder.name().getVisualOrderText(),
                Component.translatable("gui.ironvault.access.at", pos.getX(), pos.getY(), pos.getZ())
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText(),
                Component.translatable(holder.processing() ? "gui.ironvault.access.processing" : "gui.ironvault.access.crafting")
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText()), mouseX, mouseY, null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && scroller.clicked(event.x(), event.y())) {
            syncRows();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (scroller.dragged(event.y())) {
            syncRows();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        scroller.released();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseY < topPos + inventoryY - 12 && scroller.scrolled(scrollY)) {
            syncRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
