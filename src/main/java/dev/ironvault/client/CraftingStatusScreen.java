package dev.ironvault.client;

import dev.ironvault.client.widget.Icons;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.menu.CraftingStatusMenu;
import dev.ironvault.menu.CraftingStatusMenu.JobView;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Crafting Status Terminal: one row per crafting job on the network, with its result, what it is doing
 * (or waiting for), a progress bar and a cancel button.
 */
public class CraftingStatusScreen extends IronvaultScreen<CraftingStatusMenu> {
    private static final int WIDTH = 214;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 21;
    private static final int ROW_H = 26;
    private static final int DEFAULT_ROWS = 8;
    private static final int SCROLL_W = 12;
    private static final int HEIGHT = LIST_Y + DEFAULT_ROWS * ROW_H + 9;
    private static final int CANCEL = 12;

    /** Rows that fit, the list's width and its height (a Universal Terminal sizes the window to its other tabs). */
    private int rows = DEFAULT_ROWS;
    private int listW = WIDTH - LIST_X - 8 - 14;
    private int listH = DEFAULT_ROWS * ROW_H + 1;
    private final ListScroller scroller = new ListScroller(SCROLL_W, DEFAULT_ROWS * ROW_H + 1);

    public CraftingStatusScreen(CraftingStatusMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        if (menu.universalTab() != null) {
            var layout = GridScreen.universalLayout(width, height);
            imageWidth = layout.width();
            imageHeight = layout.height();
        }
        listW = imageWidth - LIST_X - 8 - 14;
        listH = imageHeight - LIST_Y - 8;
        rows = Math.max(1, (listH - 1) / ROW_H);
        super.init();
        addTerminalTabs();
        scroller.resize(listH);
        scroller.place(leftPos + LIST_X + listW + 2, topPos + LIST_Y);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        scroller.setRows(menu.clientJobs().size(), rows);
    }

    private List<JobView> jobs() {
        return menu.clientJobs();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        GuiUtil.well(g, x, y, listW, listH);
        scroller.setRows(jobs().size(), rows);
        scroller.draw(g);
        List<JobView> jobs = jobs();
        if (jobs.isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.status.none"), x + listW / 2, y + listH / 2, listW - 8,
                    GuiUtil.hint());
            return;
        }
        int line = GuiUtil.system7() ? 0xFFC0C0C0 : 0xFF3A3A3A;
        for (int r = 0; r < rows; r++) {
            int index = scroller.offset() + r;
            if (index >= jobs.size()) break;
            JobView job = jobs.get(index);
            int ry = y + 1 + r * ROW_H;
            if (r > 0) g.fill(x + 1, ry - 1, x + listW - 1, ry, line);
            if (job.target() instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid) FluidRender.icon(g, fluid, x + 4, ry + 4);
            else g.item(job.icon(), x + 4, ry + 4);
            int textW = listW - 26 - CANCEL - 6;
            Component name = Component.translatable("gui.ironvault.status.job", Resources.line(job.target(), job.amount()));
            GuiUtil.fittedText(g, font, name, x + 24, ry + 3, textW, GuiUtil.system7() ? 0xFF000000 : 0xFFFFFFFF);
            boolean problem = job.queue() == 0 && (job.status() == CraftingJob.STATUS_WAITING_INPUT
                    || job.status() == CraftingJob.STATUS_OUTPUT_BLOCKED || job.status() == CraftingJob.STATUS_NO_MACHINE);
            GuiUtil.fittedText(g, font, statusLine(job), x + 24, ry + 13, textW, problem ? 0xFFC03020 : 0xFF808080);
            // Progress
            int bx = x + 24;
            int bw = listW - 24 - CANCEL - 8;
            g.fill(bx, ry + 22, bx + bw, ry + 24, GuiUtil.system7() ? 0xFFE0E0E0 : 0xFF202020);
            g.fill(bx, ry + 22, bx + (int) (bw * job.progress()), ry + 24, job.queue() > 0 ? 0xFF9090A0 : 0xFF3FD14A);
            // Cancel button
            int cx = x + listW - CANCEL - 4;
            int cy = ry + 6;
            boolean hovered = mouseX >= cx && mouseX < cx + CANCEL && mouseY >= cy && mouseY < cy + CANCEL;
            boolean pressed = hovered && Minecraft.getInstance().mouseHandler.isLeftPressed();
            int color = GuiUtil.toolFace(g, cx, cy, CANCEL, CANCEL, true, hovered, pressed, false);
            GuiUtil.icon(g, Icons.CLEAR, cx, cy, CANCEL, CANCEL, color);
        }
    }

    /** What a job is doing, in a few words. */
    private static Component statusLine(JobView job) {
        if (job.queue() > 0) return Component.translatable("gui.ironvault.status.queued", job.queue());
        return switch (job.status()) {
            case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
            case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
            case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
            case CraftingJob.STATUS_WAITING_RESULTS -> job.awaiting().isEmpty()
                    ? Component.translatable("gui.ironvault.autocrafter.waiting_results")
                    : Component.translatable("gui.ironvault.status.waiting_for",
                    Resources.line(job.awaiting().get(0).resource(), job.awaiting().get(0).amount()));
            default -> Component.translatable("gui.ironvault.autocrafter.step", Math.min(job.step() + 1, job.steps()), job.steps());
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // No inventory here: only the title, drawn with the window
    }

    /** The row under the mouse (index into the job list), or -1. */
    private int rowAt(double mx, double my) {
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y + 1;
        if (mx < x || mx >= x + listW || my < y || my >= y + rows * ROW_H) return -1;
        int index = scroller.offset() + (int) ((my - y) / ROW_H);
        return index < jobs().size() ? index : -1;
    }

    private boolean onCancel(double mx, double my, int index) {
        int r = index - scroller.offset();
        int cx = leftPos + LIST_X + listW - CANCEL - 4;
        int cy = topPos + LIST_Y + 1 + r * ROW_H + 6;
        return mx >= cx && mx < cx + CANCEL && my >= cy && my < cy + CANCEL;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        int index = rowAt(mouseX, mouseY);
        if (index < 0) return;
        JobView job = jobs().get(index);
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (onCancel(mouseX, mouseY, index)) {
            lines.add(Component.translatable("gui.ironvault.status.cancel").getVisualOrderText());
            lines.add(Component.translatable("gui.ironvault.status.cancel.tooltip").withStyle(ChatFormatting.GRAY).getVisualOrderText());
        } else {
            lines.add(Component.translatable("gui.ironvault.status.job", Resources.line(job.target(), job.amount())).getVisualOrderText());
            if (job.steps() > 0) {
                lines.add(Component.translatable("gui.ironvault.autocrafter.step", Math.min(job.step() + 1, job.steps()), job.steps())
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            if (!job.awaiting().isEmpty()) {
                lines.add(Component.translatable("gui.ironvault.status.awaiting").withStyle(ChatFormatting.GRAY).getVisualOrderText());
                for (ResourceEntry e : job.awaiting()) {
                    lines.add(Component.literal("  ").append(Resources.line(e.resource(), e.amount()))
                            .withStyle(ChatFormatting.GRAY).getVisualOrderText());
                }
            }
        }
        g.setTooltipForNextFrame(font, lines, mouseX, mouseY, null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (scroller.clicked(event.x(), event.y())) return true;
            int index = rowAt(event.x(), event.y());
            if (index >= 0 && onCancel(event.x(), event.y(), index)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
                return true;
            }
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
        return scroller.scrolled(scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
