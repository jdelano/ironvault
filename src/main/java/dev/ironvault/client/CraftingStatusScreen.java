package dev.ironvault.client;

import dev.ironvault.client.widget.Icons;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.MachineStatus;
import dev.ironvault.menu.CraftingStatusMenu;
import dev.ironvault.menu.CraftingStatusMenu.JobView;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/**
 * The Crafting Status Terminal: one row per crafting job on the network, with its result, what it is doing
 * (or waiting for), a progress bar and a cancel button. A job waiting on machines shows the one most in
 * need of attention (its picture and state, or how long it has left); the tooltip describes each machine.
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
    /** Text for something that will need attention soon (a furnace running low on fuel). */
    private static final int WARNING = 0xFFC07000;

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
            var layout = GridScreen.universalLayout(width, height, menu.wireless());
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
            int cx = x + listW - CANCEL - 4;
            // The machine it's waiting on, next to the cancel button
            MachineStatus machine = waitingOn(job);
            int textW = listW - 26 - CANCEL - 6 - (machine != null ? 18 : 0);
            if (machine != null && !machine.icon().isEmpty()) g.item(machine.icon().toStack(), cx - 19, ry + 4);
            Component name = Component.translatable("gui.ironvault.status.job", Resources.line(job.target(), job.amount()));
            GuiUtil.fittedText(g, font, name, x + 24, ry + 3, textW, GuiUtil.system7() ? 0xFF000000 : 0xFFFFFFFF);
            boolean stalled = machine != null && machine.problem();
            boolean problem = job.queue() == 0 && (job.status() == CraftingJob.STATUS_WAITING_INPUT
                    || job.status() == CraftingJob.STATUS_OUTPUT_BLOCKED || job.status() == CraftingJob.STATUS_NO_MACHINE || stalled);
            boolean warning = machine != null && machine.lowOnFuel();
            GuiUtil.fittedText(g, font, statusLine(job), x + 24, ry + 13, textW, problem ? 0xFFC03020 : warning ? WARNING : 0xFF808080);
            // Progress (amber while a machine it waits on is stuck)
            int bx = x + 24;
            int bw = listW - 24 - CANCEL - 8;
            g.fill(bx, ry + 22, bx + bw, ry + 24, GuiUtil.system7() ? 0xFFE0E0E0 : 0xFF202020);
            int barColor = job.queue() > 0 ? 0xFF9090A0 : stalled || warning ? 0xFFE0A030 : 0xFF3FD14A;
            g.fill(bx, ry + 22, bx + (int) (bw * job.progress()), ry + 24, barColor);
            // Cancel button
            int cy = ry + 6;
            boolean hovered = mouseX >= cx && mouseX < cx + CANCEL && mouseY >= cy && mouseY < cy + CANCEL;
            boolean pressed = hovered && Minecraft.getInstance().mouseHandler.isLeftPressed();
            int color = GuiUtil.toolFace(g, cx, cy, CANCEL, CANCEL, true, hovered, pressed, false);
            GuiUtil.icon(g, Icons.CLEAR, cx, cy, CANCEL, CANCEL, color);
        }
    }

    /** The machine a running job is waiting on (the one most in need of attention), or null. */
    private static @Nullable MachineStatus waitingOn(JobView job) {
        if (job.queue() > 0 || job.status() != CraftingJob.STATUS_WAITING_RESULTS || job.machines().isEmpty()) return null;
        return job.machines().get(0);
    }

    private static Component machineName(MachineStatus machine) {
        return machine.icon().isEmpty() ? Component.translatable("gui.ironvault.status.machine") : Resources.name(machine.icon());
    }

    /** "0:42", "12:05" or "1:02:10" for a number of ticks. */
    static String duration(int ticks) {
        int seconds = (ticks + 19) / 20;
        if (seconds >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** What the machines a job waits on are doing, in a few words, or null if none is doing anything. */
    private static @Nullable Component machineLine(JobView job) {
        MachineStatus first = waitingOn(job);
        if (first == null) return null;
        Component name = machineName(first);
        Component pos = Component.literal(first.pos().pos().toShortString());
        switch (first.state()) {
            case MachineStatus.NO_FUEL:
                return Component.translatable("gui.ironvault.status.machine.no_fuel", name);
            case MachineStatus.OUTPUT_FULL:
                return Component.translatable("gui.ironvault.status.machine.output_full", name);
            case MachineStatus.UNLOADED:
                return Component.translatable("gui.ironvault.status.machine.unloaded", pos);
            case MachineStatus.MISSING:
                return Component.translatable("gui.ironvault.status.machine.missing", pos);
            default:
                break;
        }
        if (first.lowOnFuel()) return Component.translatable("gui.ironvault.status.machine.low_fuel", name);
        // Every machine is fine: how long the slowest needs, else how much they still hold
        int eta = -1;
        long queued = 0;
        boolean working = false;
        boolean unknown = false;
        for (MachineStatus m : job.machines()) {
            if (m.state() != MachineStatus.WORKING) continue;
            working = true;
            if (m.ticksLeft() < 0) unknown = true;
            else eta = Math.max(eta, m.ticksLeft());
            if (m.queued() > 0) queued += m.queued();
        }
        if (!working) return null;
        // "Furnace ×2" when they're all the same kind of machine, else "Furnace +1"
        int count = job.machines().size();
        boolean alike = job.machines().stream().allMatch(m -> m.icon().equals(first.icon()));
        Component who = count == 1 ? name
                : Component.translatable(alike ? "gui.ironvault.status.machine.times" : "gui.ironvault.status.machine.more", name,
                alike ? count : count - 1);
        if (eta >= 0 && !unknown) return Component.translatable("gui.ironvault.status.machine.eta", who, duration(eta));
        if (queued > 0) return Component.translatable("gui.ironvault.status.machine.to_go", who, GuiUtil.formatCount(queued));
        return Component.translatable("gui.ironvault.status.machine.waiting_on", who);
    }

    /** What a job is doing, in a few words. */
    private static Component statusLine(JobView job) {
        if (job.queue() > 0) return Component.translatable("gui.ironvault.status.queued", job.queue());
        Component machine = machineLine(job);
        if (machine != null) return machine;
        return switch (job.status()) {
            case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
            case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
            case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
            case CraftingJob.STATUS_WAITING_RESULTS -> job.awaiting().isEmpty()
                    ? Component.translatable("gui.ironvault.autocrafter.waiting_results")
                    : Component.translatable("gui.ironvault.status.waiting_for",
                    Resources.line(job.awaiting().get(0).resource(), job.awaiting().get(0).amount()));
            default -> job.helpers() > 0
                    ? Component.translatable("gui.ironvault.status.step_helped", Math.min(job.step() + 1, job.steps()), job.steps(), job.helpers())
                    : Component.translatable("gui.ironvault.autocrafter.step", Math.min(job.step() + 1, job.steps()), job.steps());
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
            if (job.helpers() > 0) {
                lines.add(Component.translatable("gui.ironvault.status.helpers", job.helpers()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            if (!job.awaiting().isEmpty()) {
                lines.add(Component.translatable("gui.ironvault.status.awaiting").withStyle(ChatFormatting.GRAY).getVisualOrderText());
                for (ResourceEntry e : job.awaiting()) {
                    lines.add(Component.literal("  ").append(Resources.line(e.resource(), e.amount()))
                            .withStyle(ChatFormatting.GRAY).getVisualOrderText());
                }
            }
            if (job.queue() == 0) machineTooltip(job, lines);
        }
        g.setTooltipForNextFrame(font, lines, mouseX, mouseY, null);
    }

    /** At most this many machines are described in a job's tooltip. */
    private static final int TOOLTIP_MACHINES = 4;

    /** Each machine still working on a job: where it is and what it's doing. */
    private void machineTooltip(JobView job, List<FormattedCharSequence> lines) {
        var here = minecraft.level == null ? null : minecraft.level.dimension();
        int shown = 0;
        for (MachineStatus m : job.machines()) {
            if (shown == TOOLTIP_MACHINES) {
                lines.add(Component.translatable("gui.ironvault.status.machine.others", job.machines().size() - shown)
                        .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                break;
            }
            shown++;
            var p = m.pos().pos();
            Component where = m.pos().dimension().equals(here)
                    ? Component.translatable("gui.ironvault.status.machine.at", machineName(m), p.getX(), p.getY(), p.getZ())
                    : Component.translatable("gui.ironvault.status.machine.at_dim", machineName(m), p.getX(), p.getY(), p.getZ(),
                    m.pos().dimension().identifier().toString());
            lines.add(where.getVisualOrderText());
            for (Component detail : machineDetails(m)) {
                lines.add(Component.literal("  ").append(detail).getVisualOrderText());
            }
        }
    }

    private static List<Component> machineDetails(MachineStatus m) {
        List<Component> out = new ArrayList<>();
        switch (m.state()) {
            case MachineStatus.UNLOADED -> out.add(Component.translatable("gui.ironvault.status.machine.unloaded.hint").withStyle(ChatFormatting.RED));
            case MachineStatus.MISSING -> out.add(Component.translatable("gui.ironvault.status.machine.missing.hint").withStyle(ChatFormatting.RED));
            default -> {
                if (!m.input().isEmpty() && m.queued() > 0) {
                    Component held = Resources.line(m.input(), m.queued());
                    out.add((m.isFurnace() && m.state() == MachineStatus.WORKING && m.progress() >= 0
                            ? Component.translatable("gui.ironvault.status.machine.cooking", held, m.progress() / 10)
                            : Component.translatable("gui.ironvault.status.machine.holds", held)).withStyle(ChatFormatting.GRAY));
                } else if (m.state() == MachineStatus.WORKING) {
                    out.add(Component.translatable("gui.ironvault.status.machine.working").withStyle(ChatFormatting.GRAY));
                } else if (m.ready() <= 0) {
                    out.add(Component.translatable("gui.ironvault.status.machine.done").withStyle(ChatFormatting.GRAY));
                }
                if (m.ready() > 0) {
                    out.add(Component.translatable("gui.ironvault.status.machine.ready", Resources.line(m.output(), m.ready()))
                            .withStyle(ChatFormatting.GRAY));
                }
                if (m.isFurnace()) {
                    if (m.state() == MachineStatus.NO_FUEL) {
                        out.add(Component.translatable("gui.ironvault.status.machine.no_fuel.hint").withStyle(ChatFormatting.RED));
                    } else {
                        if (m.fuelCount() > 0) {
                            out.add(Component.translatable("gui.ironvault.status.machine.fuel", Resources.line(m.fuel(), m.fuelCount()))
                                    .withStyle(ChatFormatting.GRAY));
                        }
                        if (m.fuelShort() && m.state() == MachineStatus.WORKING) {
                            out.add(Component.translatable("gui.ironvault.status.machine.fuel_short").withStyle(ChatFormatting.YELLOW));
                        }
                    }
                }
                if (m.state() == MachineStatus.OUTPUT_FULL) {
                    out.add(Component.translatable("gui.ironvault.status.machine.output_full.hint").withStyle(ChatFormatting.RED));
                }
                if (m.ticksLeft() >= 0) {
                    out.add(Component.translatable("gui.ironvault.status.machine.left", duration(m.ticksLeft())).withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return out;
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
