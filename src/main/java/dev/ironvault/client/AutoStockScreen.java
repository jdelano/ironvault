package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.item.AutoStockList;
import dev.ironvault.menu.AutoStockMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A wireless terminal's Auto-stock list: the items to keep in the inventory with their amounts, the amount of the
 * selected one in a field, and whether extras go back to the network.
 */
public class AutoStockScreen extends IronvaultScreen<AutoStockMenu> {
    private static final int FIELD_X = 40;
    private static final int FIELD_W = 44;

    private final FieldSet fields;
    private final EditBox[] amountBoxes = new EditBox[AutoStockList.SIZE];
    private Button extrasButton;
    /** The entry whose amount the field shows (-1 for none). */
    private int selected = -1;

    public AutoStockScreen(AutoStockMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, AutoStockMenu.WIDTH, AutoStockMenu.INVENTORY_Y + 82);
        this.inventoryLabelY = AutoStockMenu.INVENTORY_Y - 11;
        this.fields = new FieldSet(menu.containerId);
    }

    @Override
    protected void init() {
        super.init();
        // One field per entry in the same place; only the selected entry's shows
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            EditBox box = addRenderableWidget(fields.add(font, leftPos + FIELD_X, topPos + AutoStockMenu.AMOUNT_Y, FIELD_W, i,
                    Integer.toString(menu.amount(i)), 4, s -> s.isEmpty() || s.matches("\\d+"), Component.translatable("gui.ironvault.auto_stock.keep")));
            box.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.auto_stock.amount.tooltip", AutoStockList.MAX_AMOUNT)));
            box.visible = i == selected;
            amountBoxes[i] = box;
        }
        extrasButton = addRenderableWidget(ThemedButton.builder(extrasLabel(), b -> press(AutoStockMenu.BUTTON_EXTRAS))
                .bounds(leftPos + 7, topPos + AutoStockMenu.EXTRAS_Y, imageWidth - 14, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.ironvault.auto_stock.extras.tooltip"))).build());
    }

    private Component extrasLabel() {
        return Component.translatable(menu.returnExtras() ? "gui.ironvault.auto_stock.extras.on" : "gui.ironvault.auto_stock.extras.off");
    }

    private void press(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void select(int entry) {
        fields.flush();
        selected = entry;
        for (int i = 0; i < amountBoxes.length; i++) amountBoxes[i].visible = i == selected;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        extrasButton.setMessage(extrasLabel());
        // An entry cleared (here or by the server) has nothing to edit
        if (selected >= 0 && menu.entry(selected).isEmpty()) select(-1);
        for (int i = 0; i < AutoStockList.SIZE; i++) fields.show(i, Integer.toString(menu.amount(i)));
        fields.tick();
    }

    @Override
    public void removed() {
        fields.flush();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (fields.keyPressed(event, this)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        fields.mouseClicked(event);
        Slot slot = getHoveredSlot(event.x(), event.y());
        int entry = slot == null ? -1 : menu.slots.indexOf(slot);
        if (entry >= 0 && entry < AutoStockList.SIZE) {
            boolean clears = menu.getCarried().isEmpty() && (event.button() == 1 || hasShiftDown());
            // What the click does to the list happens on both sides (AutoStockMenu.clicked); here it picks the entry to edit
            boolean result = super.mouseClicked(event, doubleClick);
            select(clears || menu.getCarried().isEmpty() && menu.entry(entry).isEmpty() ? -1 : entry);
            return result;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** The mouse wheel on an entry changes its amount by one, or by a stack with Shift. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Slot slot = getHoveredSlot(mouseX, mouseY);
        int entry = slot == null ? -1 : menu.slots.indexOf(slot);
        if (entry >= 0 && entry < AutoStockList.SIZE && !menu.entry(entry).isEmpty() && scrollY != 0) {
            fields.flush();
            int step = (scrollY > 0 ? 1 : 0) + (hasShiftDown() ? 2 : 0);
            press(AutoStockMenu.BUTTON_STEP + entry * 4 + step);
            select(entry);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static boolean hasShiftDown() {
        return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
    }

    private Slot getHoveredSlot(double x, double y) {
        for (Slot s : menu.slots) {
            if (s.isActive() && x >= leftPos + s.x - 1 && x < leftPos + s.x + 17 && y >= topPos + s.y - 1 && y < topPos + s.y + 17) return s;
        }
        return null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        fields.drawFrames(g);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.auto_stock.label"), 8, 19, imageWidth - 16, GuiUtil.label());
        // A frame round the entry being edited (its amount is drawn with its item)
        for (int i = 0; i < AutoStockList.SIZE; i++) {
            Slot s = menu.slots.get(i);
            if (menu.entry(i).isEmpty()) continue;
            if (i == selected) {
                int c = GuiUtil.label();
                int x0 = s.x - 1, y0 = s.y - 1, x1 = s.x + 17, y1 = s.y + 17;
                g.fill(x0, y0, x1, y0 + 1, c);
                g.fill(x0, y1 - 1, x1, y1, c);
                g.fill(x0, y0, x0 + 1, y1, c);
                g.fill(x1 - 1, y0, x1, y1, c);
            }
        }
        int y = AutoStockMenu.AMOUNT_Y + 3;
        if (selected >= 0) {
            g.text(font, Component.translatable("gui.ironvault.auto_stock.keep"), 8, y, GuiUtil.label(), false);
            Component name = menu.entry(selected).getHoverName();
            GuiUtil.fittedText(g, font, name, FIELD_X + FIELD_W + 4, y, imageWidth - FIELD_X - FIELD_W - 12, GuiUtil.label());
        } else {
            GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.auto_stock.hint"), 8, y, imageWidth - 16, GuiUtil.hint());
        }
    }

    /** Entries draw their item with the amount to keep in its corner. */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, ItemStack stack, Slot slot, @org.jspecify.annotations.Nullable String itemCount) {
        if (slot.index < AutoStockList.SIZE && !stack.isEmpty()) {
            super.renderSlotContents(g, stack, slot, GuiUtil.formatCount(menu.amount(slot.index)));
            return;
        }
        super.renderSlotContents(g, stack, slot, itemCount);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && hoveredSlot != null && menu.slots.indexOf(hoveredSlot) < AutoStockList.SIZE && !hoveredSlot.hasItem()) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.auto_stock.slot"), 200), mouseX, mouseY);
        }
    }
}
