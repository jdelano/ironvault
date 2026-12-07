package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.AutocrafterMenu;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.packet.AutocrafterMemoryPayload;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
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
 * job is holding, read-only: click to take items out) with its four disk slots below.
 */
public class AutocrafterScreen extends IronvaultScreen<AutocrafterMenu> {
    private static final int STATUS_X = 70;
    private static final int STATUS_W = 98;
    private static final int SCROLL_W = 12;
    private static final int GRID_H = MEMORY_ROWS * 18;
    private static final int USAGE_Y = DISK_Y + 22;

    private final ListScroller scroller = new ListScroller(SCROLL_W, GRID_H);
    private Button cancelButton;

    public AutocrafterScreen(AutocrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        cancelButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.autocrafter.cancel"), b -> {
            if (menu.clickMenuButton(minecraft.player, BUTTON_CANCEL)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BUTTON_CANCEL);
            }
        }).bounds(leftPos + STATUS_X + STATUS_W - 48, topPos + 58, 48, 14).build());
        scroller.place(leftPos + SCROLL_X, topPos + MEMORY_Y - 1);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cancelButton.active = menu.hasJob();
        cancelButton.visible = cancelButton.active;
        scroller.setRows(rows(), MEMORY_ROWS);
    }

    private List<ResourceEntry> contents() {
        return menu.clientState().contents();
    }

    private int rows() {
        return (contents().size() + MEMORY_COLS - 1) / MEMORY_COLS;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        // Divider between the crafter and its memory
        int divider = leftPos + MEMORY_X - 7;
        g.fill(divider, topPos + 18, divider + 1, topPos + imageHeight - 6, GuiUtil.system7() ? 0xFF888888 : 0xFF8B8B8B);
        if (menu.hasJob() && menu.stepCount() > 0) {
            int x = leftPos + STATUS_X;
            int y = topPos + 52;
            GuiUtil.inset(g, x - 1, y - 1, STATUS_W + 2, 6);
            g.fill(x, y, x + STATUS_W, y + 4, GuiUtil.well());
            double progress = (menu.step() + (menu.stepCrafts() == 0 ? 0 : (double) menu.stepDone() / menu.stepCrafts())) / menu.stepCount();
            g.fill(x, y, x + (int) (STATUS_W * Math.min(1, progress)), y + 4, 0xFF3FD14A);
        }
        extractMemory(g, mouseX, mouseY);
    }

    private void extractMemory(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        AutocrafterMemoryPayload.State state = menu.clientState();
        int gx = leftPos + MEMORY_X;
        int gy = topPos + MEMORY_Y;
        GuiUtil.cellGrid(g, gx, gy, MEMORY_COLS, MEMORY_ROWS);
        scroller.draw(g);
        // Fill gauge beside the "Memory" label
        int labelW = font.width(Component.translatable("gui.ironvault.autocrafter.memory"));
        int bx = gx - 1 + labelW + 5;
        int bw = leftPos + SCROLL_X + SCROLL_W - bx;
        GuiUtil.well(g, bx, topPos + 20, bw, 7);
        if (state.capacity() > 0 && state.used() > 0) {
            double fill = Math.min(1, (double) state.used() / state.capacity());
            int w = Math.max(1, (int) Math.round((bw - 2) * fill));
            g.fill(bx + 1, topPos + 21, bx + 1 + w, topPos + 26, fill < 0.75 ? 0xFF3FD14A : fill < 0.95 ? 0xFFE8A33A : 0xFFD03A2E);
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

    /** A padlock in the corner of each disk that can't come out right now (drawn over the items). */
    private void extractDiskLocks(GuiGraphicsExtractor g) {
        int locked = menu.clientState().locked();
        for (int i = 0; i < AutocrafterBlockEntity.DISK_SLOTS; i++) {
            if ((locked & (1 << i)) == 0) continue;
            int x = DISK_X + i * 18 + 9;
            int y = DISK_Y;
            g.fill(x, y, x + 7, y + 8, 0xFFFFFFFF);
            g.outline(x, y, 7, 8, 0xFF000000);
            GuiUtil.icon(g, PADLOCK, x, y + 1, 7, 7, 0xFF000000);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        AutocrafterMemoryPayload.State state = menu.clientState();
        if (menu.hasJob()) {
            int textX = STATUS_X;
            var target = state.target();
            if (!target.isEmpty()) {
                // A picture of what's being made, faded so it doesn't read as items sitting in a slot
                if (target instanceof FluidResource fluid) FluidRender.icon(g, fluid, STATUS_X, 18);
                else g.item(Resources.icon(target), STATUS_X, 18);
                g.fill(STATUS_X, 18, STATUS_X + 16, 34, GuiUtil.system7() ? 0x88DDDDDD : 0x88C6C6C6);
                textX = STATUS_X + 20;
            }
            String amount = target.isEmpty() ? GuiUtil.formatCount(menu.amount()) : Resources.amount(target, menu.amount());
            g.text(font, Component.translatable("gui.ironvault.autocrafter.crafting", amount), textX, 18, GuiUtil.label(), false);
            if (!target.isEmpty()) GuiUtil.fittedText(g, font, Resources.name(target), textX, 27, STATUS_X + STATUS_W - textX, GuiUtil.hint());
            Component status = switch (menu.status()) {
                case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
                case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
                case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
                case CraftingJob.STATUS_WAITING_RESULTS -> Component.translatable("gui.ironvault.autocrafter.waiting_results");
                default -> Component.translatable("gui.ironvault.autocrafter.step", Math.min(menu.step() + 1, menu.stepCount()), menu.stepCount());
            };
            boolean fine = menu.status() == CraftingJob.STATUS_RUNNING || menu.status() == CraftingJob.STATUS_WAITING_RESULTS;
            GuiUtil.fittedText(g, font, status, STATUS_X, 40, STATUS_W, fine ? GuiUtil.hint() : GuiUtil.alert());
            if (menu.queueSize() > 1) g.text(font, Component.translatable("gui.ironvault.autocrafter.queued", menu.queueSize() - 1), STATUS_X, 61, GuiUtil.hint(), false);
        } else {
            boolean hasPatterns = false;
            for (int i = 0; i < AutocrafterBlockEntity.PATTERN_SLOTS; i++) hasPatterns |= menu.slots.get(i).hasItem();
            g.text(font, Component.translatable("gui.ironvault.autocrafter.idle"), STATUS_X, 22, GuiUtil.hint(), false);
            Component hint = Component.translatable(hasPatterns ? "gui.ironvault.autocrafter.ready" : "gui.ironvault.autocrafter.hint");
            int y = 34;
            for (var line : font.split(hint, STATUS_W)) {
                g.text(font, line, STATUS_X, y, 0xFF808080, false);
                y += 10;
            }
        }
        extractDiskLocks(g);
        g.text(font, Component.translatable("gui.ironvault.autocrafter.memory"), MEMORY_X - 1, 20, GuiUtil.label(), false);
        Component usage = Component.translatable("gui.ironvault.autocrafter.memory.usage", GuiUtil.formatCount(state.used()),
                GuiUtil.formatCount(state.capacity()));
        GuiUtil.fittedText(g, font, usage, MEMORY_X - 1, USAGE_Y, SCROLL_X + SCROLL_W - MEMORY_X + 1, GuiUtil.hint());
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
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
        boolean overHeader = isHovering(MEMORY_X - 1, 18, SCROLL_X + SCROLL_W - MEMORY_X + 1, 10, mouseX, mouseY)
                || isHovering(MEMORY_X - 1, USAGE_Y - 1, SCROLL_X + SCROLL_W - MEMORY_X + 1, 10, mouseX, mouseY);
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
        if (slot != null && !slot.hasItem() && diskSlot(slot) >= 0) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.autocrafter.disk_slot"),
                    Component.translatable("gui.ironvault.autocrafter.disk_slot.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        int disk = hoveredSlot == null ? -1 : diskSlot(hoveredSlot);
        if (disk >= 0 && (menu.clientState().locked() & (1 << disk)) != 0) {
            lines = new ArrayList<>(lines);
            lines.add(Component.translatable("gui.ironvault.autocrafter.disk_locked").withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    /** The memory disk slot a menu slot is, or -1. */
    private int diskSlot(Slot slot) {
        int index = menu.slots.indexOf(slot) - AutocrafterBlockEntity.PATTERN_SLOTS;
        return index >= 0 && index < AutocrafterBlockEntity.DISK_SLOTS ? index : -1;
    }

    // ------------------------------------------------------------------ input

    /** The memory entry under the mouse, or -1. */
    private int entryAt(double mx, double my) {
        int x = (int) Math.floor(mx) - leftPos - MEMORY_X;
        int y = (int) Math.floor(my) - topPos - MEMORY_Y;
        if (x < 0 || y < 0 || x >= MEMORY_COLS * 18 || y >= GRID_H) return -1;
        if (x % 18 >= 16 || y % 18 >= 16) return -1;
        int index = (scroller.offset() + y / 18) * MEMORY_COLS + x / 18;
        return index < contents().size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && scroller.clicked(event.x(), event.y())) return true;
        int entry = entryAt(event.x(), event.y());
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
        boolean overMemory = mouseX >= leftPos + MEMORY_X - 1 && mouseX < leftPos + SCROLL_X + SCROLL_W
                && mouseY >= topPos + MEMORY_Y - 1 && mouseY < topPos + MEMORY_Y + GRID_H;
        return (overMemory && scroller.scrolled(scrollY)) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
