package dev.ironvault.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Base for Ironvault container screens: draws the themed window (System 7 title bar or vanilla
 * panel) with the title, makes the System 7 close and zoom boxes work, and draws the inventory label.
 */
public abstract class IronvaultScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    /** Where a Universal Terminal's tabs are (outside the window, left of it); empty for other screens. */
    private List<Rect2i> tabAreas = List.of();

    protected IronvaultScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
        // One pixel lower than vanilla, so the label clears the slot blocks above it
        inventoryLabelY = height - 93;
    }

    /** A fluid marker in a ghost slot (a Level Emitter's or a Job Requester's) draws as the fluid itself. */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, net.minecraft.world.inventory.Slot slot,
                                      @org.jspecify.annotations.Nullable String itemCount) {
        net.neoforged.neoforge.transfer.fluid.FluidResource fluid = dev.ironvault.crafting.GhostFluid.resource(stack);
        if (fluid.isEmpty()) {
            super.renderSlotContents(g, stack, slot, itemCount);
            return;
        }
        FluidRender.icon(g, fluid, slot.x, slot.y);
    }

    /** Adds a Universal Terminal's mode tabs, if this screen is one of its tabs. Call from init. */
    protected void addTerminalTabs() {
        tabAreas = TerminalTabs.add(menu, leftPos, topPos, this::addRenderableWidget);
    }

    public List<Rect2i> tabAreas() {
        return tabAreas;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        for (Rect2i r : tabAreas) if (r.contains((int) mx, (int) my)) return false;
        return super.hasClickedOutside(mx, my, xo, yo);
    }

    /** Where the mouse is this frame, for the close and zoom boxes' hover look. */
    private int windowMouseX = -1;
    private int windowMouseY = -1;

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        windowMouseX = mouseX;
        windowMouseY = mouseY;
        super.extractBackground(g, mouseX, mouseY, partialTick);
    }

    /** Draws the main window. */
    protected void extractWindow(GuiGraphicsExtractor g) {
        GuiUtil.window(g, font, leftPos, topPos, imageWidth, imageHeight, title, hasZoomBox(), windowMouseX, windowMouseY);
    }

    /** Whether the title bar has a zoom box (see {@link #zoom()}). */
    protected boolean hasZoomBox() {
        return false;
    }

    /** Called when the zoom box is clicked. */
    protected void zoom() {
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // The title is part of the window (see extractWindow).
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.label(), false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && GuiUtil.onCloseBox(event.x(), event.y(), leftPos, topPos)) {
            onClose();
            return true;
        }
        if (event.button() == 0 && hasZoomBox() && GuiUtil.onZoomBox(event.x(), event.y(), leftPos, topPos, imageWidth)) {
            zoom();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
