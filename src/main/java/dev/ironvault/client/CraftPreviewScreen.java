package dev.ironvault.client;

import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.CraftPlanPayload;
import dev.ironvault.packet.ResourceEntry;
import dev.ironvault.client.widget.ThemedButton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Every ingredient of a crafting request, itemized like an invoice: one row per item or fluid with its icon, how much
 * comes from storage, how much is crafted on the way and how much is missing, and the totals under them. Opened by
 * the Request Crafting screen's Preview button; it follows that screen's plan, and Start starts the job from here.
 */
public class CraftPreviewScreen extends Screen {
    private static final int TOP = 18;
    private static final int ROW_H = 18;
    private static final int SCROLL_W = 12;
    /** Width of each amount column. */
    private static final int COL_W = 56;
    private static final int HEADER_H = 12;

    private final CraftAmountScreen parent;
    private final ListScroller scroller = new ListScroller(SCROLL_W, 50);
    private Button startButton;
    private int w;
    private int h;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int visibleRows;
    /** What the window was laid out for: the rows shown, the most that fit, and the totals' lines. */
    private int layoutRows;
    private int maxRows = 1;
    private int layoutLines;

    /** The rows, built again whenever the parent's plan changes. */
    private @Nullable CraftPlanPayload rowsFor;
    private List<Row> rows = List.of();
    private Totals items = Totals.ZERO;
    private Totals fluids = Totals.ZERO;

    private record Row(Resource resource, long storage, long crafted, long missing) {
    }

    private record Totals(long storage, long crafted, long missing, boolean any) {
        static final Totals ZERO = new Totals(0, 0, 0, false);

        Totals plus(Row row) {
            return new Totals(storage + row.storage, crafted + row.crafted, missing + row.missing, true);
        }
    }

    public CraftPreviewScreen(CraftAmountScreen parent) {
        super(Component.translatable("gui.ironvault.craft.preview.title"));
        this.parent = parent;
    }

    CraftAmountScreen parent() {
        return parent;
    }

    private int left() {
        return (width - w) / 2;
    }

    private int top() {
        return (height - h) / 2;
    }

    /** Above the list: the title bar, the request and the column headings. */
    private static final int ABOVE = TOP + 26 + HEADER_H;
    /** Rows the list shows at least, even for a short job, so the window doesn't jump about. */
    private static final int MIN_ROWS = 3;

    private int totalLines() {
        return (items.any() || !fluids.any() ? 1 : 0) + (fluids.any() ? 1 : 0);
    }

    /** Below the list: the totals, the status line and the buttons. */
    private int below() {
        return 3 + totalLines() * 10 + 6 + 10 + 30;
    }

    @Override
    protected void init() {
        rebuild(parent.plan());
        // As tall as the rows need, up to what the game window has room for
        w = Math.min(320, width - 16);
        maxRows = Math.max(1, (Math.min(320, height - 16) - ABOVE - below() - 2) / ROW_H);
        visibleRows = Math.min(maxRows, Math.max(MIN_ROWS, rows.size()));
        layoutRows = visibleRows;
        layoutLines = totalLines();
        listH = visibleRows * ROW_H + 2;
        h = ABOVE + listH + below();
        listX = left() + 8;
        listY = top() + ABOVE;
        listW = w - 16 - SCROLL_W - 2;
        scroller.resize(listH + HEADER_H);
        scroller.place(listX + listW + 2, listY - HEADER_H);
        int by = top() + h - 26;
        // Back, then Start on the right, as on the Request Crafting screen
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(left() + w / 2 - 68, by, 64, 18).build());
        startButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.craft.start"), b -> parent.start())
                .bounds(left() + w / 2 + 4, by, 64, 18).build());
        startButton.active = parent.canStart();
    }

    @Override
    public void tick() {
        super.tick();
        parent.tick();
        if (parent.plan() != rowsFor) rebuild(parent.plan());
        // A new preview with more or fewer rows (or fluids now) resizes the window to fit
        if (layoutRows != Math.min(Math.max(MIN_ROWS, rows.size()), maxRows) || layoutLines != totalLines()) rebuildWidgets();
        startButton.active = parent.canStart();
    }

    /** One row per item or fluid: problems first, then what's crafted (in the order it's made), then what's only taken. */
    private void rebuild(@Nullable CraftPlanPayload plan) {
        rowsFor = plan;
        if (plan == null) {
            rows = List.of();
            items = fluids = Totals.ZERO;
            return;
        }
        Map<Resource, long[]> byResource = new LinkedHashMap<>();
        for (ResourceEntry e : plan.missing()) byResource.computeIfAbsent(e.resource(), r -> new long[3])[2] += e.amount();
        for (ResourceEntry e : plan.crafted()) {
            if (e.resource().equals(plan.resource())) continue; // the request itself is the heading
            byResource.computeIfAbsent(e.resource(), r -> new long[3])[1] += e.amount();
        }
        for (ResourceEntry e : plan.used()) byResource.computeIfAbsent(e.resource(), r -> new long[3])[0] += e.amount();
        List<Row> built = new ArrayList<>();
        byResource.forEach((r, a) -> built.add(new Row(r, a[0], a[1], a[2])));
        rows = built;
        Totals itemTotals = Totals.ZERO;
        Totals fluidTotals = Totals.ZERO;
        for (Row row : built) {
            if (Resources.isFluid(row.resource())) fluidTotals = fluidTotals.plus(row);
            else itemTotals = itemTotals.plus(row);
        }
        items = itemTotals;
        fluids = fluidTotals;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        CraftPlanPayload plan = parent.plan();
        if (plan != rowsFor) rebuild(plan);
        int x = left();
        int y = top();
        boolean s7 = GuiUtil.system7();
        int text = s7 ? 0xFF000000 : 0xFFFFFFFF;
        int dim = 0xFF808080;
        int red = s7 ? 0xFFB01010 : 0xFFFF5555;
        int green = s7 ? 0xFF107010 : 0xFF55FF55;
        GuiUtil.window(g, font, x, y, w, h, title, false, mouseX, mouseY);

        // The request: what it makes and how many
        GuiUtil.slot(g, x + 8, y + TOP + 2);
        ItemStack target = parent.icon();
        g.item(target, x + 9, y + TOP + 3);
        int amount = plan == null ? parent.amount() : plan.amount();
        GuiUtil.fittedText(g, font, Resources.line(plan == null ? parent.resource() : plan.resource(), amount), x + 30, y + TOP + 7,
                w - 38, GuiUtil.label());

        // Column headings, then the rows in a scrolling well
        int hy = listY - HEADER_H + 2;
        g.text(font, Component.translatable("gui.ironvault.craft.preview.item"), listX + 2, hy, GuiUtil.label(), false);
        heading(g, "gui.ironvault.craft.preview.storage", 0, hy);
        heading(g, "gui.ironvault.craft.preview.crafted", 1, hy);
        heading(g, "gui.ironvault.craft.preview.missing", 2, hy);
        GuiUtil.well(g, listX, listY, listW, listH);
        scroller.setRows(rows.size(), visibleRows);
        scroller.draw(g);
        if (plan == null || rows.isEmpty()) {
            Component empty = plan == null ? Component.translatable("gui.ironvault.craft.calculating")
                    : Component.translatable("gui.ironvault.craft.preview.nothing");
            GuiUtil.centeredWrapped(g, font, empty, listX + listW / 2, listY + listH / 2, listW - 8, GuiUtil.hint());
        }
        int line = s7 ? 0xFFE0E0E0 : 0xFF3A3A3A;
        int nameW = listW - 22 - 3 * COL_W - 4;
        @Nullable Row hovered = null;
        for (int r = 0; r < visibleRows; r++) {
            int index = scroller.offset() + r;
            if (index >= rows.size()) break;
            Row row = rows.get(index);
            int ry = listY + 1 + r * ROW_H;
            if (r > 0) g.fill(listX + 1, ry - 1, listX + listW - 1, ry, line);
            if (row.missing() > 0) g.fill(listX + 1, ry, listX + listW - 1, ry + ROW_H - 1, s7 ? 0xFFFBE3E3 : 0xFF4A2020);
            if (row.resource() instanceof FluidResource fluid) FluidRender.icon(g, fluid, listX + 3, ry + 1);
            else g.item(Resources.icon(row.resource()), listX + 3, ry + 1);
            GuiUtil.fittedText(g, font, Resources.name(row.resource()), listX + 22, ry + 5, nameW, text);
            amount(g, row.resource(), row.storage(), 0, ry + 5, text);
            amount(g, row.resource(), row.crafted(), 1, ry + 5, green);
            amount(g, row.resource(), row.missing(), 2, ry + 5, red);
            if (mouseX >= listX && mouseX < listX + listW && mouseY >= ry && mouseY < ry + ROW_H - 1) hovered = row;
        }

        // Totals: items, and fluids on a line of their own (they're counted in millibuckets)
        int ty = listY + listH + 3;
        int kinds = rows.size();
        g.fill(listX + listW - 3 * COL_W - 2, ty - 1, listX + listW, ty, s7 ? 0xFF000000 : 0xFF8B8B8B);
        if (items.any() || !fluids.any()) {
            g.text(font, Component.translatable("gui.ironvault.craft.preview.total", kinds), listX + 2, ty + 2, GuiUtil.label(), false);
            totals(g, items, false, ty + 2, text, green, red);
            ty += 10;
        }
        if (fluids.any()) {
            g.text(font, Component.translatable(items.any() ? "gui.ironvault.craft.preview.total_fluid" : "gui.ironvault.craft.preview.total",
                    kinds), listX + 2, ty + 2, GuiUtil.label(), false);
            totals(g, fluids, true, ty + 2, text, green, red);
        }

        // Where the job stands
        Component status = status(plan);
        if (status != null) {
            boolean ok = plan != null && plan.state() == CraftPlanPayload.OK;
            GuiUtil.fittedText(g, font, status, x + (w - Math.min(font.width(status), w - 16)) / 2, y + h - 39, w - 16, ok ? green : red);
        }
        if (hovered != null) {
            if (hovered.resource() instanceof FluidResource fluid) {
                g.setTooltipForNextFrame(font, Component.literal(fluid.getHoverName().getString()), mouseX, mouseY);
            } else {
                g.setTooltipForNextFrame(font, Resources.icon(hovered.resource()), mouseX, mouseY);
            }
        }
    }

    private int colRight(int col) {
        return listX + listW - 4 - (2 - col) * COL_W;
    }

    private void heading(GuiGraphicsExtractor g, String key, int col, int y) {
        Component text = Component.translatable(key);
        int width = Math.min(font.width(text), COL_W - 2);
        GuiUtil.fittedText(g, font, text, colRight(col) - width, y, COL_W - 2, GuiUtil.label());
    }

    private void amount(GuiGraphicsExtractor g, Resource resource, long amount, int col, int y, int color) {
        if (amount <= 0) return;
        String s = Resources.amount(resource, amount);
        g.text(font, s, colRight(col) - font.width(s), y, color, false);
    }

    private void totals(GuiGraphicsExtractor g, Totals totals, boolean fluid, int y, int text, int green, int red) {
        long[] values = {totals.storage(), totals.crafted(), totals.missing()};
        int[] colors = {text, green, red};
        for (int col = 0; col < 3; col++) {
            String s = values[col] <= 0 ? "-" : fluid ? Resources.fluidAmount(values[col]) : String.format(Locale.ROOT, "%,d", values[col]);
            g.text(font, s, colRight(col) - font.width(s), y, values[col] <= 0 ? 0xFF808080 : colors[col], false);
        }
    }

    /** One line on whether the job can start, and if not, why. */
    private static @Nullable Component status(@Nullable CraftPlanPayload plan) {
        if (plan == null) return null;
        return switch (plan.state()) {
            case CraftPlanPayload.OK -> Component.translatable("gui.ironvault.craft.preview.ready");
            case CraftPlanPayload.MISSING -> Component.translatable("gui.ironvault.craft.preview.short");
            case CraftPlanPayload.NO_NETWORK -> Component.translatable("gui.ironvault.craft.no_network");
            case CraftPlanPayload.NO_CRAFTER -> Component.translatable("gui.ironvault.craft.no_crafter");
            case CraftPlanPayload.NO_AUTOCRAFTER -> Component.translatable("gui.ironvault.craft.preview.no_autocrafter");
            case CraftPlanPayload.CHANGED -> Component.translatable("gui.ironvault.craft.changed");
            case CraftPlanPayload.NO_MEMORY -> Component.translatable("gui.ironvault.craft.no_memory");
            default -> null;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (GuiUtil.onCloseBox(event.x(), event.y(), left(), top())) {
                onClose();
                return true;
            }
            if (scroller.clicked(event.x(), event.y())) return true;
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

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((event.key() == 257 || event.key() == 335) && startButton.active) { // Enter
            parent.start();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Back to the Request Crafting screen. */
    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
