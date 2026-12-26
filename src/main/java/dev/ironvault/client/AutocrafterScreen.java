package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.AutocrafterMenu;
import dev.ironvault.crafting.StandaloneCrafter;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.packet.AutocrafterMemoryPayload;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
import dev.ironvault.setup.ModItems;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static dev.ironvault.crafting.AutocrafterMenu.*;

/**
 * The Autocrafter: patterns and the running job on the left; on the right, the crafting memory (what the
 * job is holding, read-only: click to take items out) with its four disk slots below. The Advanced
 * Autocrafter has five rows of patterns on the left, the job above the memory, and an upgrade column on
 * the right edge: the memory disks as one stack, then Stack and Speed Upgrades.
 */
public class AutocrafterScreen extends IronvaultScreen<AutocrafterMenu> {
    private static final int SCROLL_W = 12;
    private static final int GRID_H = MEMORY_ROWS * 18;
    /** Top of the job's corner (inside its frame). */
    private static final int JOB_Y = 21;

    private final ListScroller scroller = new ListScroller(SCROLL_W, GRID_H);
    private final AutocrafterMenu.Layout l;
    private final int statusX;
    private final int statusW;
    private final int memoryX;
    private final int memoryY;
    private final int scrollX;
    private Button cancelButton;
    private dev.ironvault.client.widget.@org.jspecify.annotations.Nullable IconButton reserveButton;
    private dev.ironvault.client.widget.@org.jspecify.annotations.Nullable IconButton modeButton;
    /** The mode switch sits at the right end of the title bar, across from the close box, in both modes. */
    private static final int MODE_W = 12;
    /** Working on its own: clicks on input slots reserve them instead of moving items. */
    private boolean reserving;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.layout().width(), menu.layout().height());
        l = menu.layout();
        statusX = l.statusX();
        statusW = l.statusW();
        memoryX = l.memoryX();
        memoryY = l.memoryY();
        scrollX = l.scrollX();
    }

    @Override
    protected void init() {
        super.init();
        cancelButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.autocrafter.cancel"), b -> {
            if (menu.clickMenuButton(minecraft.player, BUTTON_CANCEL)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BUTTON_CANCEL);
            }
        }).bounds(leftPos + statusX + statusW - 48, topPos + JOB_Y + 40, 48, 14).build());
        scroller.place(leftPos + scrollX, topPos + memoryY - 1);
        // Over the input grid's right end: reserve input slots for items
        int inputX = menu.isAdvanced() ? memoryX : AutocrafterMenu.REGULAR_INPUT_X;
        reserveButton = addRenderableWidget(new dev.ironvault.client.widget.IconButton(leftPos + inputX + 54 - 12, topPos + AutocrafterMenu.GRID_Y - 13,
                12, 12, () -> dev.ironvault.client.widget.Icons.RESERVE, null, () -> reserving,
                () -> Component.translatable(reserving ? "gui.ironvault.autocrafter.reserve.on" : "gui.ironvault.autocrafter.reserve").append("\n")
                        .append(Component.translatable("gui.ironvault.autocrafter.reserve.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> reserving = !reserving));
        reserveButton.visible = menu.standalone();
        modeButton = addRenderableWidget(new dev.ironvault.client.widget.IconButton(leftPos + imageWidth - GuiUtil.CLOSE_X - MODE_W, topPos + 2,
                MODE_W, MODE_W, () -> menu.standalone() ? dev.ironvault.client.widget.Icons.MODE_STANDALONE : dev.ironvault.client.widget.Icons.MODE_NETWORK,
                null, () -> false, () -> {
                    boolean on = menu.standalone();
                    Component line = Component.translatable(on ? "gui.ironvault.autocrafter.mode.standalone" : "gui.ironvault.autocrafter.mode.network");
                    Component hint = Component.translatable(on ? "gui.ironvault.autocrafter.mode.to_network"
                            : menu.busy() ? "gui.ironvault.autocrafter.mode.busy" : "gui.ironvault.autocrafter.mode.to_standalone");
                    return line.copy().append("\n").append(hint.copy().withStyle(ChatFormatting.GRAY));
                }, b -> {
                    if (menu.clickMenuButton(minecraft.player, AutocrafterMenu.BUTTON_MODE)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutocrafterMenu.BUTTON_MODE);
                    }
                }));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cancelButton.active = menu.hasJob() && !menu.standalone();
        cancelButton.visible = cancelButton.active;
        if (reserveButton != null) reserveButton.visible = menu.standalone();
        if (modeButton != null) modeButton.active = menu.standalone() || !menu.busy();
        if (!menu.standalone()) reserving = false;
        scroller.setRows(rows(), MEMORY_ROWS);
    }

    private List<ResourceEntry> contents() {
        return menu.clientState().contents();
    }

    private int rows() {
        return (contents().size() + MEMORY_COLS - 1) / MEMORY_COLS;
    }

    // ------------------------------------------------------------------ drawing

    /** Where the standalone status sits: between the grids on the regular Autocrafter, right of the input on the advanced one. */
    private int infoX() {
        return menu.isAdvanced() ? memoryX + 56 : AutocrafterMenu.REGULAR_INPUT_X + 58;
    }

    private int infoW() {
        return menu.isAdvanced() ? statusW - 56 : AutocrafterMenu.REGULAR_OUTPUT_X - AutocrafterMenu.REGULAR_INPUT_X - 62;
    }

    private boolean onInfo(double mx, double my) {
        if (!menu.standalone()) return false;
        int outputY = menu.isAdvanced() ? AutocrafterMenu.ADVANCED_OUTPUT_Y : AutocrafterMenu.GRID_Y;
        return isHovering(infoX(), AutocrafterMenu.GRID_Y, infoW(), 54, mx, my) || isHovering(memoryX - 1, outputY + 56, statusW, 40, mx, my);
    }

    /** Working on its own: the input and output grids, an arrow between them and what it made last. */
    private void extractStandalone(GuiGraphicsExtractor g) {
        int dividerColor = GuiUtil.system7() ? 0xFF888888 : 0xFF8B8B8B;
        if (menu.isAdvanced()) {
            int column = leftPos + COLUMN_X - 6;
            g.fill(column, topPos + 18, column + 1, topPos + imageHeight - 6, dividerColor);
            int divider = leftPos + memoryX - 7;
            g.fill(divider, topPos + 18, divider + 1, topPos + imageHeight - 6, dividerColor);
        } else {
            GuiUtil.bigArrow(g, leftPos + infoX() + (infoW() - 16) / 2, topPos + AutocrafterMenu.GRID_Y + 10, GuiUtil.label());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        if (menu.standalone()) {
            extractStandalone(g);
            // A reserved slot that's empty shows its item faded; with Reserve on, the input slots are tinted
            for (int i = 0; i < StandaloneCrafter.INPUT_SLOTS; i++) {
                Slot slot = menu.slots.get(AutocrafterMenu.INPUT_START + i);
                ItemStack only = menu.reserved(i);
                if (!only.isEmpty() && !slot.hasItem()) GuiUtil.ghostItem(g, only, leftPos + slot.x, topPos + slot.y);
                if (reserving) g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, 0x304A7CFF);
            }
            return;
        }
        // Divider between the crafter and its memory (and, on the Advanced Autocrafter, its upgrade column)
        int dividerColor = GuiUtil.system7() ? 0xFF888888 : 0xFF8B8B8B;
        int divider = leftPos + memoryX - 7;
        g.fill(divider, topPos + 18, divider + 1, topPos + imageHeight - 6, dividerColor);
        // The job's corner, framed even while idle, so it reads as the place a running job shows up
        GuiUtil.groupBox(g, leftPos + statusX - 3, topPos + JOB_Y - 4, statusW + 5, boxBottom() - (JOB_Y - 4));
        if (menu.isAdvanced()) {
            int column = leftPos + COLUMN_X - 6;
            g.fill(column, topPos + 18, column + 1, topPos + imageHeight - 6, dividerColor);
            extractColumn(g, mouseX, mouseY);
        }
        if (menu.hasJob() && menu.stepCount() > 0) {
            int x = leftPos + statusX;
            int y = topPos + JOB_Y + 34;
            GuiUtil.inset(g, x - 1, y - 1, statusW + 2, 6);
            g.fill(x, y, x + statusW, y + 4, GuiUtil.well());
            double progress = (menu.step() + (menu.stepCrafts() == 0 ? 0 : (double) menu.stepDone() / menu.stepCrafts())) / menu.stepCount();
            g.fill(x, y, x + (int) (statusW * Math.min(1, progress)), y + 4, 0xFF3FD14A);
        }
        extractMemory(g, mouseX, mouseY);
    }

    /** What the column's slot takes, drawn faded while it is empty. */
    private final ItemStack diskGhost = new ItemStack(ModItems.IRON_DISK.get());

    /** The column: the memory disks (one stack standing for the four hidden disk slots). Its cards are in the upgrade panel. */
    private void extractColumn(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + COLUMN_X;
        GuiUtil.slot(g, x - 1, topPos + COLUMN_Y - 1);
        List<ItemStack> disks = menu.memoryDisks();
        if (!disks.isEmpty()) {
            ItemStack top = disks.get(disks.size() - 1);
            g.item(top, x, topPos + COLUMN_Y);
            g.itemDecorations(font, top, x, topPos + COLUMN_Y, disks.size() > 1 ? Integer.toString(disks.size()) : null);
        }
        if (disks.isEmpty()) GuiUtil.ghostItem(g, diskGhost, x, topPos + COLUMN_Y);
        if (onDiskStack(mouseX, mouseY)) g.fill(x, topPos + COLUMN_Y, x + 16, topPos + COLUMN_Y + 16, 0x80FFFFFF);
    }

    /** Whether the mouse is over the memory-disk stack in the Advanced Autocrafter's upgrade column. */
    private boolean onDiskStack(double mx, double my) {
        return menu.isAdvanced() && !menu.standalone() && isHovering(COLUMN_X, COLUMN_Y, 16, 16, mx, my);
    }

    private void extractMemory(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        AutocrafterMemoryPayload.State state = menu.clientState();
        int gx = leftPos + memoryX;
        int gy = topPos + memoryY;
        GuiUtil.cellGrid(g, gx, gy, MEMORY_COLS, MEMORY_ROWS);
        scroller.draw(g);
        // Fill gauge beside the "Memory" label
        int labelW = font.width(Component.translatable("gui.ironvault.autocrafter.memory"));
        int bx = gx - 1 + labelW + 5;
        int bw = leftPos + scrollX + SCROLL_W - bx;
        int by = topPos + l.memoryLabelY();
        GuiUtil.well(g, bx, by, bw, 7);
        if (state.capacity() > 0 && state.used() > 0) {
            double fill = Math.min(1, (double) state.used() / state.capacity());
            int w = Math.max(1, (int) Math.round((bw - 2) * fill));
            g.fill(bx + 1, by + 1, bx + 1 + w, by + 6, fill < 0.75 ? 0xFF3FD14A : fill < 0.95 ? 0xFFE8A33A : 0xFFD03A2E);
        }
        List<ResourceEntry> contents = contents();
        int first = scroller.offset() * MEMORY_COLS;
        int hovered = entryAt(mouseX, mouseY);
        for (int i = 0; i < MEMORY_COLS * MEMORY_ROWS; i++) {
            int index = first + i;
            if (index >= contents.size()) break;
            int ix = gx + (i % MEMORY_COLS) * 18;
            int iy = gy + (i / MEMORY_COLS) * 18;
            ResourceEntry e = contents.get(index);
            if (e.resource() instanceof FluidResource fluid) {
                FluidRender.icon(g, fluid, ix, iy);
                GuiUtil.smallCount(g, font, FluidRender.shortAmount(e.amount()), ix, iy);
            } else {
                g.item(Resources.icon(e.resource()), ix, iy);
                GuiUtil.smallCount(g, font, GuiUtil.formatCount(e.amount()), ix, iy);
            }
            if (index == hovered) g.fill(ix, iy, ix + 16, iy + 16, 0x80FFFFFF);
        }
        if (contents.isEmpty()) {
            GuiUtil.centeredText(g, font, Component.translatable("gui.ironvault.autocrafter.memory.empty"),
                    gx + MEMORY_COLS * 9 - 1, gy + GRID_H / 2 - 5, GuiUtil.hint());
        }
    }

    private static final String[] PADLOCK = {
            ".###.",
            "#...#",
            "#...#",
            "#####",
            "##.##",
            "#####"};

    /**
     * A padlock in the corner of each disk that can't come out right now (on the Advanced Autocrafter, on the
     * disk stack when none can), drawn over the items.
     */
    private void extractDiskLocks(GuiGraphicsExtractor g) {
        if (menu.isAdvanced()) {
            if (!menu.memoryDisks().isEmpty() && menu.diskToTake() < 0) padlock(g, COLUMN_X + 9, COLUMN_Y);
            return;
        }
        int locked = menu.clientState().locked();
        for (int i = 0; i < AutocrafterBlockEntity.DISK_SLOTS; i++) {
            if ((locked & (1 << i)) != 0) padlock(g, memoryX + i * 18 + 9, l.diskY());
        }
    }

    /** The mouse as of this frame, for tooltips that depend on where in a slot it is. */
    private int lastMouseX, lastMouseY;

    /** FE segments 4 wide, 1 apart, in a well; the last lit segment lights as far as the FE reaches. */
    private static final int SEGMENT = 4;

    private void extractEnergyBar(GuiGraphicsExtractor g, int x, int y, int width) {
        int segments = Math.max(1, (width + 1) / (SEGMENT + 1));
        int bw = segments * (SEGMENT + 1) - 1;
        int bx = x + (width - bw) / 2;
        GuiUtil.inset(g, bx - 1, y - 1, bw + 2, 6);
        g.fill(bx, y, bx + bw, y + 4, GuiUtil.system7() ? 0xFFDDDDDD : 0xFFC6C6C6);
        int lit = (int) ((long) bw * Math.min(menu.standaloneEnergy(), menu.standaloneCapacity()) / Math.max(1, menu.standaloneCapacity()));
        for (int i = 0; i < segments; i++) {
            int sx = bx + i * (SEGMENT + 1);
            g.fill(sx, y, sx + SEGMENT, y + 4, GuiUtil.well());
            int on = Math.min(SEGMENT, lit - (sx - bx));
            if (on > 0) g.fill(sx, y, sx + on, y + 4, 0xFFE6332A);
        }
    }

    /**
     * The checkbox in a pattern's top-right corner (working on its own): checked, its result goes back into the input.
     * Small, and pushed a pixel up and right onto the slot's frame so it covers little of the item; unchecked it's
     * drawn faintly.
     */
    private static final int BOX = 7;
    private static final String[] BOX_X = {
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"};
    private static final String[] BOX_CHECK = {
            "....#",
            "...##",
            "#.##.",
            "###..",
            ".#..."};

    private static void checkbox(GuiGraphicsExtractor g, int x, int y, boolean checked) {
        if (checked) {
            g.fill(x, y, x + BOX, y + BOX, 0xFFFFFFFF);
            g.outline(x, y, BOX, BOX, 0xFF000000);
            GuiUtil.icon(g, GuiUtil.system7() ? BOX_X : BOX_CHECK, x + 1, y + 1, BOX - 2, BOX - 2, 0xFF000000);
        } else {
            g.fill(x + 1, y + 1, x + BOX - 1, y + BOX - 1, 0x99FFFFFF);
            g.outline(x, y, BOX, BOX, 0xCC555555);
        }
    }

    /** Client side: whether one of its patterns uses an item, so a result sent back into the input is let in. */
    private boolean usedByPattern(ItemStack item) {
        for (int i = 0; i < menu.unlockedPatterns(); i++) {
            dev.ironvault.crafting.PatternData data = dev.ironvault.crafting.PatternItem.data(menu.slots.get(i).getItem());
            if (data == null || data.processing()) continue;
            for (ItemStack in : data.inputs()) if (!in.isEmpty() && in.is(item.getItem())) return true;
        }
        return false;
    }

    /** Whether a pattern slot shows its checkbox: working on its own, unlocked, holding a pattern. */
    private boolean hasCheckbox(Slot slot) {
        int pattern = patternSlot(slot);
        return menu.standalone() && pattern >= 0 && pattern < menu.unlockedPatterns() && slot.hasItem();
    }

    /** Whether a point is on a pattern slot's checkbox (a pixel of slack around it). */
    private boolean onCheckbox(Slot slot, double mx, double my) {
        return hasCheckbox(slot) && isHovering(slot.x + 17 - BOX - 1, slot.y - 2, BOX + 2, BOX + 2, mx, my);
    }

    private static void padlock(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 7, y + 8, 0xFFFFFFFF);
        g.outline(x, y, 7, 8, 0xFF000000);
        GuiUtil.icon(g, PADLOCK, x, y + 1, 7, 7, 0xFF000000);
    }

    /**
     * Pattern rows a Stack Upgrade hasn't opened: shaded and striped like a disabled control (System 7's
     * title-bar lines), with a padlock on any pattern left in them.
     */
    private void extractLockedRows(GuiGraphicsExtractor g) {
        if (!menu.isAdvanced()) return;
        for (int i = menu.unlockedPatterns(); i < AutocrafterBlockEntity.MAX_PATTERN_SLOTS; i++) lockedSlot(g, menu.slots.get(i));
    }

    /** A pattern slot locked until another Stack Upgrade goes in: striped over, with a padlock when it still holds a pattern. */
    static void lockedSlot(GuiGraphicsExtractor g, Slot slot) {
        boolean s7 = GuiUtil.system7();
        int shade = s7 ? 0xA0DDDDDD : 0xA08B8B8B;
        int stripe = s7 ? 0x40000000 : 0x40373737;
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, shade);
        for (int y = 1; y < 16; y += 2) g.fill(slot.x, slot.y + y, slot.x + 16, slot.y + y + 1, stripe);
        if (slot.hasItem()) padlock(g, slot.x + 9, slot.y);
    }

    /** Bottom edge of the job's box (below the window's top). */
    private int boxBottom() {
        return menu.isAdvanced() ? l.memoryLabelY() - 3 : JOB_Y + 56;
    }

    /** Text the job's box had to cut short this frame (shown whole when the box is hovered), or null. */
    private @org.jspecify.annotations.Nullable Component boxCut;

    /**
     * Grey text wrapped to the job's box from {@code y} down, as many lines as fit above its bottom edge; when it doesn't
     * all fit, the last line shown ends in "..." and hovering the box shows the whole of it.
     */
    private void boxText(GuiGraphicsExtractor g, Component text, int y) {
        List<String> lines = new ArrayList<>();
        for (var line : font.getSplitter().splitLines(text, statusW, net.minecraft.network.chat.Style.EMPTY)) lines.add(line.getString());
        int fit = Math.max(1, (boxBottom() - 1 - y + 1) / 10);
        if (lines.size() > fit) {
            String last = lines.get(fit - 1).stripTrailing();
            while (!last.isEmpty() && font.width(last + "...") > statusW) last = last.substring(0, last.length() - 1).stripTrailing();
            lines = new ArrayList<>(lines.subList(0, fit));
            lines.set(fit - 1, last + "...");
            boxCut = text;
        }
        for (String line : lines) {
            g.text(font, line, statusX, y, 0xFF808080, false);
            y += 10;
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        boxCut = null;
        AutocrafterMemoryPayload.State state = menu.clientState();
        extractLockedRows(g);
        g.text(font, Component.translatable("gui.ironvault.autocrafter.patterns"), AutocrafterMenu.PATTERN_X - 1,
                AutocrafterMenu.PATTERN_Y - 10, GuiUtil.label(), false);
        if (menu.standalone()) {
            boolean adv = menu.isAdvanced();
            int outputY = adv ? AutocrafterMenu.ADVANCED_OUTPUT_Y : AutocrafterMenu.GRID_Y;
            g.text(font, Component.translatable("gui.ironvault.autocrafter.input"), (adv ? memoryX : AutocrafterMenu.REGULAR_INPUT_X) - 1,
                    AutocrafterMenu.GRID_Y - 10, GuiUtil.label(), false);
            g.text(font, Component.translatable("gui.ironvault.autocrafter.output"), (adv ? memoryX : AutocrafterMenu.REGULAR_OUTPUT_X) - 1,
                    outputY - 10, GuiUtil.label(), false);
            g.text(font, Component.translatable("gui.ironvault.autocrafter.keep"), AutocrafterMenu.KEEP_X - 1, outputY - 10, GuiUtil.label(), false);
            // A reserved slot holding something gets a blue corner
            for (int i = 0; i < StandaloneCrafter.INPUT_SLOTS; i++) {
                Slot slot = menu.slots.get(AutocrafterMenu.INPUT_START + i);
                if (menu.reserved(i).isEmpty() || !slot.hasItem()) continue;
                g.fill(slot.x, slot.y, slot.x + 4, slot.y + 1, 0xFF3A6FE8);
                g.fill(slot.x, slot.y, slot.x + 1, slot.y + 4, 0xFF3A6FE8);
            }
            // What it made last, faded, under the arrow (beside the input on the advanced one)
            ItemStack last = menu.lastMade();
            int x = infoX() + (infoW() - 16) / 2;
            int y = AutocrafterMenu.GRID_Y + (adv ? 10 : 30);
            if (!last.isEmpty()) {
                g.item(last, x, y);
                g.fill(x, y, x + 16, y + 16, GuiUtil.system7() ? 0x88DDDDDD : 0x88C6C6C6);
            }
            // Its FE, as a segmented bar under the arrow (beside the input on the advanced one), clear of the grids around it
            extractEnergyBar(g, infoX() + 3, AutocrafterMenu.GRID_Y + 52, infoW() - 6);
            // What it's doing, wrapped, under the output grid
            boolean starved = menu.starved();
            int ty = outputY + 58;
            int tw = Math.min(statusW, imageWidth - memoryX - 6);
            for (var lineText : font.split(Component.translatable(starved ? "gui.ironvault.autocrafter.no_power" : "gui.ironvault.autocrafter.standalone"), tw)) {
                g.text(font, lineText, memoryX - 1, ty, starved ? GuiUtil.alert() : GuiUtil.label(), false);
                ty += 9;
            }
            ty += 1;
            // The sentence under it only if it fits whole (its tooltip says it too)
            var sentence = font.split(Component.translatable(starved ? "gui.ironvault.autocrafter.no_power.short"
                    : "gui.ironvault.autocrafter.standalone.short"), tw);
            if (ty + sentence.size() * 9 <= imageHeight - 7) {
                for (var lineText : sentence) {
                    g.text(font, lineText, memoryX - 1, ty, GuiUtil.hint(), false);
                    ty += 9;
                }
            }
            return;
        }
        int statusX = this.statusX;
        int statusW = this.statusW;
        if (menu.hasJob()) {
            int textX = statusX;
            var target = state.target();
            if (!target.isEmpty()) {
                // A picture of what's being made, faded so it doesn't read as items sitting in a slot
                if (target instanceof FluidResource fluid) FluidRender.icon(g, fluid, statusX, JOB_Y);
                else g.item(Resources.icon(target), statusX, JOB_Y);
                g.fill(statusX, JOB_Y, statusX + 16, JOB_Y + 16, GuiUtil.system7() ? 0x88DDDDDD : 0x88C6C6C6);
                textX = statusX + 20;
            }
            String amount = target.isEmpty() ? GuiUtil.formatCount(menu.amount()) : Resources.amount(target, menu.amount());
            g.text(font, Component.translatable("gui.ironvault.autocrafter.crafting", amount), textX, JOB_Y, GuiUtil.label(), false);
            if (!target.isEmpty()) GuiUtil.fittedText(g, font, Resources.name(target), textX, JOB_Y + 9, statusX + statusW - textX, GuiUtil.hint());
            Component status = switch (menu.status()) {
                case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
                case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
                case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
                case CraftingJob.STATUS_WAITING_RESULTS -> Component.translatable("gui.ironvault.autocrafter.waiting_results");
                default -> Component.translatable("gui.ironvault.autocrafter.step", Math.min(menu.step() + 1, menu.stepCount()), menu.stepCount());
            };
            boolean fine = menu.status() == CraftingJob.STATUS_RUNNING || menu.status() == CraftingJob.STATUS_WAITING_RESULTS;
            GuiUtil.fittedText(g, font, status, statusX, JOB_Y + 22, statusW, fine ? GuiUtil.hint() : GuiUtil.alert());
            if (menu.queueSize() > 1) g.text(font, Component.translatable("gui.ironvault.autocrafter.queued", menu.queueSize() - 1), statusX, JOB_Y + 43, GuiUtil.hint(), false);
        } else if (menu.helping() && !state.helpStep().isEmpty()) {
            // Working on a step of another Autocrafter's job: what the step makes, and for which job
            var step = state.helpStep();
            if (step instanceof FluidResource fluid) FluidRender.icon(g, fluid, statusX, JOB_Y);
            else g.item(Resources.icon(step), statusX, JOB_Y);
            g.fill(statusX, JOB_Y, statusX + 16, JOB_Y + 16, GuiUtil.system7() ? 0x88DDDDDD : 0x88C6C6C6);
            int textX = statusX + 20;
            g.text(font, Component.translatable("gui.ironvault.autocrafter.helping"), textX, JOB_Y, GuiUtil.label(), false);
            GuiUtil.fittedText(g, font, Resources.name(step), textX, JOB_Y + 9, statusX + statusW - textX, GuiUtil.hint());
            Component forJob = Component.translatable("gui.ironvault.autocrafter.helping.for",
                    Resources.line(state.target(), state.helpAmount()));
            boxText(g, forJob, JOB_Y + 22);
        } else {
            boolean hasPatterns = false;
            for (int i = 0, n = menu.unlockedPatterns(); i < n; i++) hasPatterns |= menu.slots.get(i).hasItem();
            g.text(font, Component.translatable(menu.helping() ? "gui.ironvault.autocrafter.helping" : "gui.ironvault.autocrafter.idle"),
                    statusX, JOB_Y + 2, GuiUtil.hint(), false);
            Component hint = Component.translatable(menu.helping() ? "gui.ironvault.autocrafter.helping.hint"
                    : hasPatterns ? "gui.ironvault.autocrafter.ready" : "gui.ironvault.autocrafter.hint");
            boxText(g, hint, JOB_Y + 14);
        }
        extractDiskLocks(g);
        g.text(font, Component.translatable("gui.ironvault.autocrafter.memory"), memoryX - 1, l.memoryLabelY(), GuiUtil.label(), false);
        Component usage = Component.translatable("gui.ironvault.autocrafter.memory.usage", GuiUtil.formatCount(state.used()),
                GuiUtil.formatCount(state.capacity()));
        GuiUtil.fittedText(g, font, usage, memoryX - 1, l.usageY(), scrollX + SCROLL_W - memoryX + 1, GuiUtil.hint());
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        if (menu.standalone()) {
            List<Component> lines = new ArrayList<>();
            Slot slot = hoveredSlot;
            if (onInfo(mouseX, mouseY)) {
                lines.add(Component.translatable(menu.starved() ? "gui.ironvault.autocrafter.no_power" : "gui.ironvault.autocrafter.standalone"));
                lines.add(Component.translatable("gui.ironvault.autocrafter.standalone.tooltip").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.ironvault.autocrafter.energy", GuiUtil.formatCount(menu.standaloneEnergy()),
                        GuiUtil.formatCount(menu.standaloneCapacity()), AutocrafterBlockEntity.STANDALONE_CRAFT_FE).withStyle(ChatFormatting.RED));
                if (!menu.lastMade().isEmpty()) {
                    lines.add(Component.translatable("gui.ironvault.autocrafter.last_made", menu.lastMade().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
                }
            } else if (slot != null && !slot.hasItem() && slot.index >= AutocrafterMenu.INPUT_START
                    && slot.index < AutocrafterMenu.KEEP_START + StandaloneCrafter.KEEP_SLOTS) {
                String key = slot.index < AutocrafterMenu.OUTPUT_START ? "gui.ironvault.autocrafter.input"
                        : slot.index < AutocrafterMenu.KEEP_START ? "gui.ironvault.autocrafter.output" : "gui.ironvault.autocrafter.keep";
                lines.add(Component.translatable(key));
                lines.add(Component.translatable(key + ".tooltip").withStyle(ChatFormatting.GRAY));
                lines.addAll(reservationLines(slot));
            }
            if (!lines.isEmpty()) {
                List<net.minecraft.util.FormattedCharSequence> split = new ArrayList<>();
                for (Component c : lines) split.addAll(font.split(c, 200));
                g.setTooltipForNextFrame(font, split, mouseX, mouseY);
            }
            return;
        }
        if (boxCut != null && isHovering(statusX - 3, JOB_Y - 4, statusW + 5, boxBottom() - (JOB_Y - 4), mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(boxCut, 180), mouseX, mouseY);
            return;
        }
        AutocrafterMemoryPayload.State state = menu.clientState();
        int entry = entryAt(mouseX, mouseY);
        if (entry >= 0) {
            ResourceEntry e = contents().get(entry);
            if (e.resource() instanceof FluidResource fluid) {
                g.setComponentTooltipForNextFrame(font, List.of(fluid.getHoverName(),
                        Component.translatable("gui.ironvault.stored", FluidRender.longAmount(e.amount())).withStyle(ChatFormatting.GRAY),
                        Component.translatable("gui.ironvault.autocrafter.memory.fluid_hint").withStyle(ChatFormatting.DARK_GRAY)), mouseX, mouseY);
                return;
            }
            ItemStack stack = Resources.icon(e.resource());
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, stack));
            lines.add(Component.translatable("gui.ironvault.stored", String.format("%,d", e.amount())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.take").withStyle(ChatFormatting.DARK_GRAY));
            g.setTooltipForNextFrame(font, lines, stack.getTooltipImage(), stack, mouseX, mouseY);
            return;
        }
        if (onDiskStack(mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(font, diskStackTooltip(), mouseX, mouseY);
            return;
        }
        boolean overHeader = isHovering(memoryX - 1, l.memoryLabelY() - 2, scrollX + SCROLL_W - memoryX + 1, 10, mouseX, mouseY)
                || isHovering(memoryX - 1, l.usageY() - 1, scrollX + SCROLL_W - memoryX + 1, 10, mouseX, mouseY);
        if (overHeader) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.title"));
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.items", String.format("%,d", state.used()),
                    String.format("%,d", state.capacity())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.kinds", state.types(), state.maxTypes()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.fluid", Resources.fluidAmount(state.fluidUsed()),
                    Resources.fluidAmount(state.fluidCapacity())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.fluid_kinds", state.fluidTypes(), state.fluidMaxTypes())
                    .withStyle(ChatFormatting.GRAY));
            if (state.needed() > 0) {
                lines.add(Component.translatable("gui.ironvault.autocrafter.memory.job", String.format("%,d", state.needed())).withStyle(ChatFormatting.GRAY));
            }
            if (state.fluidNeeded() > 0) {
                lines.add(Component.translatable("gui.ironvault.autocrafter.memory.job_fluid", Resources.fluidAmount(state.fluidNeeded()))
                        .withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("gui.ironvault.autocrafter.memory.about").withStyle(ChatFormatting.DARK_GRAY));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        Slot slot = hoveredSlot;
        if (slot == null || slot.hasItem()) return;
        if (diskSlot(slot) >= 0) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.autocrafter.disk_slot"),
                    Component.translatable("gui.ironvault.autocrafter.disk_slot.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (patternSlot(slot) >= menu.unlockedPatterns()) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.autocrafter.row_locked"),
                    Component.translatable("gui.ironvault.autocrafter.row_locked.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot == null) return lines;
        int disk = diskSlot(hoveredSlot);
        if (disk >= 0 && (menu.clientState().locked() & (1 << disk)) != 0) {
            lines = new ArrayList<>(lines);
            lines.add(Component.translatable("gui.ironvault.autocrafter.disk_locked").withStyle(ChatFormatting.GOLD));
        }
        if (upgradeSlot(hoveredSlot) >= 0) {
            lines = new ArrayList<>(lines);
            lines.addAll(upgradeStatus());
        }
        int pattern = patternSlot(hoveredSlot);
        if (pattern >= menu.unlockedPatterns()) {
            lines = new ArrayList<>(lines);
            lines.add(Component.translatable("gui.ironvault.autocrafter.pattern_locked").withStyle(ChatFormatting.GOLD));
        } else if (pattern >= 0 && menu.standalone()) {
            boolean back = menu.loops(pattern);
            Component where = Component.translatable(back ? "gui.ironvault.autocrafter.loop.back" : "gui.ironvault.autocrafter.loop.out")
                    .withStyle(back ? ChatFormatting.BLUE : ChatFormatting.GRAY);
            // On the checkbox: what it does, not the pattern
            dev.ironvault.crafting.PatternData data = dev.ironvault.crafting.PatternItem.data(stack);
            // Checked, but nothing here uses the result: the input won't take it, so it goes to the output after all
            boolean stuck = back && data != null && !usedByPattern(data.output());
            if (stuck) where = Component.translatable("gui.ironvault.autocrafter.loop.unused", data.output().getHoverName()).withStyle(ChatFormatting.GOLD);
            if (onCheckbox(hoveredSlot, lastMouseX, lastMouseY)) {
                return List.of(where, Component.translatable(back ? "gui.ironvault.autocrafter.loop.uncheck" : "gui.ironvault.autocrafter.loop.check")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            lines = new ArrayList<>(lines);
            lines.add(where);
        }
        List<Component> reserved = reservationLines(hoveredSlot);
        if (!reserved.isEmpty()) {
            lines = new ArrayList<>(lines);
            lines.addAll(reserved);
        }
        return lines;
    }

    /** For an input slot working on its own: what it's reserved for, and how to change it while Reserve is on. */
    private List<Component> reservationLines(Slot slot) {
        if (!menu.standalone() || slot.index < AutocrafterMenu.INPUT_START || slot.index >= AutocrafterMenu.OUTPUT_START) return List.of();
        List<Component> lines = new ArrayList<>();
        ItemStack only = menu.reserved(slot.index - AutocrafterMenu.INPUT_START);
        if (!only.isEmpty()) {
            lines.add(Component.translatable("gui.ironvault.autocrafter.reserved", only.getHoverName()).withStyle(ChatFormatting.BLUE));
        }
        if (reserving) lines.add(Component.translatable("gui.ironvault.autocrafter.reserve.hint").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    /** What the cards in the upgrade panel do now: rows of patterns open, and the crafting speed. */
    private List<Component> upgradeStatus() {
        Component speed = Component.translatable("gui.ironvault.autocrafter.speed_slot.now",
                GuiUtil.formatCount(AutocrafterBlockEntity.speedMultiplier(menu.isAdvanced(), menu.speedUpgrades())),
                AutocrafterBlockEntity.speedUpkeep(menu.isAdvanced(), menu.speedUpgrades())).withStyle(ChatFormatting.DARK_GRAY);
        // Pattern rows only open on the Advanced Autocrafter
        if (!menu.isAdvanced()) return List.of(speed);
        return List.of(
                Component.translatable("gui.ironvault.autocrafter.stack_slot.now", menu.unlockedPatterns() / AutocrafterBlockEntity.PATTERN_SLOTS,
                        AutocrafterBlockEntity.PATTERN_ROWS).withStyle(ChatFormatting.DARK_GRAY),
                Component.translatable("gui.ironvault.autocrafter.speed_slot.now",
                        GuiUtil.formatCount(AutocrafterBlockEntity.speedMultiplier(menu.isAdvanced(), menu.speedUpgrades())),
                        AutocrafterBlockEntity.speedUpkeep(menu.isAdvanced(), menu.speedUpgrades())).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** An empty card slot: what it takes, then what the cards do now. */
    @Override
    protected @org.jspecify.annotations.Nullable Component slotGhostTooltip(Slot slot) {
        Component takes = super.slotGhostTooltip(slot);
        if (takes == null || upgradeSlot(slot) < 0) return takes;
        net.minecraft.network.chat.MutableComponent tip = takes.copy();
        for (Component line : upgradeStatus()) tip.append("\n").append(line);
        return tip;
    }

    /** The memory stack's tooltip: the disks in it and how to use it. */
    private List<Component> diskStackTooltip() {
        List<Component> lines = new ArrayList<>();
        List<ItemStack> disks = menu.memoryDisks();
        lines.add(Component.translatable("gui.ironvault.autocrafter.disk_stack", disks.size(), AutocrafterBlockEntity.DISK_SLOTS));
        for (ItemStack disk : disks) lines.add(Component.literal("  ").append(disk.getHoverName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.ironvault.autocrafter.disk_slot.hint").withStyle(ChatFormatting.GRAY));
        if (!disks.isEmpty()) {
            lines.add(Component.translatable(menu.diskToTake() < 0 ? "gui.ironvault.autocrafter.disk_locked" : "gui.ironvault.autocrafter.disk_stack.take")
                    .withStyle(menu.diskToTake() < 0 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** The memory disk slot a menu slot is, or -1. */
    private int diskSlot(Slot slot) {
        int index = slot.index - DISK_START;
        return index >= 0 && index < AutocrafterBlockEntity.DISK_SLOTS ? index : -1;
    }

    /** The upgrade slot a menu slot is, or -1. */
    private int upgradeSlot(Slot slot) {
        int index = slot.index - UPGRADE_START;
        return index >= 0 && index < AutocrafterBlockEntity.UPGRADE_SLOTS ? index : -1;
    }

    /**
     * The pattern grid shows each pattern as what it makes (with how many), so you can see at a glance which pattern
     * makes what; its tooltip is still the pattern's. Elsewhere a pattern looks like a pattern unless Shift is held.
     */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, Slot slot,
                                      @org.jspecify.annotations.Nullable String itemCount) {
        if (patternSlot(slot) < 0 || !GuiUtil.patternAsOutput(g, font, stack, slot.x, slot.y)) super.renderSlotContents(g, stack, slot, itemCount);
        // Working on its own: the box that sends the pattern's result back into the input, over the item's corner
        if (hasCheckbox(slot)) checkbox(g, slot.x + 17 - BOX, slot.y - 1, menu.loops(patternSlot(slot)));
    }

    /** The pattern slot a menu slot is, or -1. */
    private int patternSlot(Slot slot) {
        return slot.index < DISK_START ? slot.index : -1;
    }

    // ------------------------------------------------------------------ input

    /** The memory entry under the mouse, or -1. */
    private int entryAt(double mx, double my) {
        int x = (int) Math.floor(mx) - leftPos - memoryX;
        int y = (int) Math.floor(my) - topPos - memoryY;
        if (x < 0 || y < 0 || x >= MEMORY_COLS * 18 || y >= GRID_H) return -1;
        if (x % 18 >= 16 || y % 18 >= 16) return -1;
        int index = (scroller.offset() + y / 18) * MEMORY_COLS + x / 18;
        return index < contents().size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Reserve on: a click on an input slot reserves it (or clears it) instead of moving items
        if (reserving && menu.standalone() && (event.button() == 0 || event.button() == 1)) {
            for (int i = 0; i < StandaloneCrafter.INPUT_SLOTS; i++) {
                Slot slot = menu.slots.get(AutocrafterMenu.INPUT_START + i);
                if (!isHovering(slot.x, slot.y, 16, 16, event.x(), event.y())) continue;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutocrafterMenu.RESERVE_BUTTONS + i);
                return true;
            }
        }
        // A click on a pattern's checkbox switches where its result goes, instead of picking the pattern up
        if (menu.standalone() && event.button() == 0) {
            for (int i = 0; i < menu.unlockedPatterns(); i++) {
                if (!onCheckbox(menu.slots.get(i), event.x(), event.y())) continue;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutocrafterMenu.LOOP_BUTTONS + i);
                return true;
            }
        }
        if (event.button() == 0 && scroller.clicked(event.x(), event.y())) return true;
        if (onDiskStack(event.x(), event.y()) && (event.button() == 0 || event.button() == 1)) {
            int id = !menu.getCarried().isEmpty() ? BUTTON_DISK_PUT : event.hasShiftDown() ? BUTTON_DISK_TO_INVENTORY : BUTTON_DISK_TAKE;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            return true;
        }
        int entry = menu.standalone() ? -1 : entryAt(event.x(), event.y());
        if (entry >= 0 && (event.button() == 0 || event.button() == 1)) {
            int mode = event.hasShiftDown() ? TAKE_TO_INVENTORY : event.button() == 0 ? TAKE_STACK : TAKE_HALF;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MEMORY_BUTTONS + entry * 3 + mode);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return scroller.dragged(event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        scroller.released();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        boolean overMemory = !menu.standalone() && mouseX >= leftPos + memoryX - 1 && mouseX < leftPos + scrollX + SCROLL_W
                && mouseY >= topPos + memoryY - 1 && mouseY < topPos + memoryY + GRID_H;
        return (overMemory && scroller.scrolled(scrollY)) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
