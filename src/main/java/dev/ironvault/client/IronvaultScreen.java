package dev.ironvault.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * Base for Ironvault container screens: draws the themed window (System 7 title bar or vanilla
 * panel) with the title, makes the System 7 close and zoom boxes work, and draws the inventory label.
 * Holding Shift while dragging across slots shift-clicks each stack the mouse passes over.
 */
public abstract class IronvaultScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    /** Where a Universal Terminal's tabs are (outside the window, left of it); empty for other screens. */
    private List<Rect2i> tabAreas = List.of();
    /**
     * During a shift-drag: the slot it started on (only slots of the same inventory are moved) and the slots
     * already moved, so each is moved once. Null when no shift-drag is going on.
     */
    private @Nullable Slot shiftDragStart;
    private final java.util.Set<Slot> shiftDragged = new java.util.HashSet<>();

    protected IronvaultScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
        // One pixel lower than vanilla, so the label clears the slot blocks above it
        inventoryLabelY = height - 93;
    }

    /** A fluid marker in a ghost slot (a Level Emitter's or a Job Requester's) draws as the fluid itself. */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, net.minecraft.world.inventory.Slot slot,
                                      @org.jspecify.annotations.Nullable String itemCount) {
        dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(stack);
        if (!chemical.isEmpty()) {
            ChemicalRender.icon(g, chemical, slot.x, slot.y);
            return;
        }
        net.neoforged.neoforge.transfer.fluid.FluidResource fluid = dev.ironvault.crafting.GhostFluid.resource(stack);
        if (fluid.isEmpty()) {
            super.renderSlotContents(g, stack, slot, itemCount);
            return;
        }
        FluidRender.icon(g, fluid, slot.x, slot.y);
    }

    /** Faded cards in empty upgrade slots, worked out once per frame. */
    private java.util.Map<Slot, net.minecraft.world.item.ItemStack> upgradeGhosts = java.util.Map.of();

    /**
     * What to draw faded in an empty slot to show what goes there, or an empty stack for nothing. Upgrade slots show
     * the cards they take; screens add their own (a tool, a pattern).
     */
    protected net.minecraft.world.item.ItemStack slotGhost(Slot slot) {
        return upgradeGhosts.getOrDefault(slot, net.minecraft.world.item.ItemStack.EMPTY);
    }

    /** The tooltip for an empty slot with a ghost, or null for none. Upgrade slots list the cards they take. */
    protected @Nullable Component slotGhostTooltip(Slot slot) {
        return slot instanceof dev.ironvault.menu.UpgradeSlot u ? SlotGhosts.takes(u) : null;
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        upgradeGhosts = SlotGhosts.upgrades(menu);
        super.extractSlots(g, mouseX, mouseY);
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (slot.hasItem() || !slot.isActive()) return;
        net.minecraft.world.item.ItemStack ghost = slotGhost(slot);
        if (ghost.isEmpty()) return;
        GuiUtil.ghostItem(g, ghost, slot.x, slot.y);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty() || slotGhost(hoveredSlot).isEmpty()) return;
        Component tip = slotGhostTooltip(hoveredSlot);
        if (tip != null) g.setTooltipForNextFrame(font, font.split(tip, 200), mouseX, mouseY);
    }

    /** Adds a Universal Terminal's mode tabs, if this screen is one of its tabs. Call from init. */
    protected void addTerminalTabs() {
        tabAreas = TerminalTabs.add(menu, leftPos, topPos, this::addRenderableWidget);
    }

    public List<Rect2i> tabAreas() {
        return tabAreas;
    }

    /** Areas outside the window that the screen draws on (tabs, side panels), so recipe viewers keep clear of them. */
    public List<Rect2i> getExtraAreas() {
        Rect2i panel = upgradePanel();
        if (panel == null) return tabAreas;
        List<Rect2i> areas = new java.util.ArrayList<>(tabAreas);
        areas.add(panel);
        return areas;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        for (Rect2i r : tabAreas) if (r.contains((int) mx, (int) my)) return false;
        Rect2i panel = upgradePanel();
        if (panel != null && panel.contains((int) mx, (int) my)) return false;
        return super.hasClickedOutside(mx, my, xo, yo);
    }

    /**
     * The upgrade card panel off the window's right edge (see {@link dev.ironvault.menu.UpgradePanel}), in screen
     * coordinates, sized to the slots placed in it and the controls under them; null when the screen has none.
     */
    protected @Nullable Rect2i upgradePanel() {
        int bottom = -1;
        for (Slot slot : menu.slots) {
            if (slot.isActive() && slot.x >= imageWidth) bottom = Math.max(bottom, slot.y + 16);
        }
        if (bottom < 0) return null;
        int top = dev.ironvault.menu.UpgradePanel.TOP;
        int height = bottom + dev.ironvault.menu.UpgradePanel.PADDING - top + upgradePanelExtra();
        return new Rect2i(leftPos + dev.ironvault.menu.UpgradePanel.x(imageWidth), topPos + top, dev.ironvault.menu.UpgradePanel.WIDTH, height);
    }

    /** Height the controls under the cards take (a mode button, a priority), when they show. */
    protected int upgradePanelExtra() {
        return 0;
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

    /** Draws the main window, and the upgrade card panel behind its right edge. */
    protected void extractWindow(GuiGraphicsExtractor g) {
        Rect2i panel = upgradePanel();
        if (panel != null) GuiUtil.panel(g, panel.getX(), panel.getY(), panel.getWidth(), panel.getHeight());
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
        Slot start = event.button() == 0 && event.hasShiftDown() && menu.getCarried().isEmpty() ? slotAt(event.x(), event.y()) : null;
        boolean handled = super.mouseClicked(event, doubleClick);
        // The click itself shift-clicked this slot; dragging on moves the others
        shiftDragged.clear();
        shiftDragStart = start;
        if (start != null) shiftDragged.add(start);
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (shiftDragStart != null && event.button() == 0) {
            if (event.hasShiftDown() && menu.getCarried().isEmpty()) {
                Slot slot = slotAt(event.x(), event.y());
                if (slot != null && slot.hasItem() && slot.isSameInventory(shiftDragStart) && slot.mayPickup(minecraft.player)
                        && shiftDragged.add(slot)) {
                    slotClicked(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
                }
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            shiftDragStart = null;
            shiftDragged.clear();
        }
        return super.mouseReleased(event);
    }

    /** The real (not ghost) slot under the mouse, if any. */
    private @Nullable Slot slotAt(double mx, double my) {
        for (Slot slot : menu.slots) {
            if (slot.isActive() && !slot.isFake() && isHovering(slot.x, slot.y, 16, 16, mx, my)) return slot;
        }
        return null;
    }
}
