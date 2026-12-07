package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.TerminalLayout;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.packet.GridEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Screen for every terminal (Terminal, Crafting and Pattern Encoding Terminals, wireless terminals,
 * Vault Chest). From the top: title, a row with the search box and a toolbar (sort, direction, JEI
 * sync, height, width), the item grid with its scrollbar, an optional section added by subclasses,
 * and the player's inventory. Height and width follow the client config and can change live.
 */
public class GridScreen<T extends GridMenu> extends IronvaultScreen<T> {
    private enum SortMode {
        COUNT(Icons.SORT_COUNT), NAME(Icons.SORT_NAME), MOD(Icons.SORT_MOD);

        final String[] icon;

        SortMode(String[] icon) {
            this.icon = icon;
        }

        SortMode next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private record ViewEntry(GridEntry entry, ItemStack stack, String name, String modId, boolean craftable) {
    }

    // Remembered across screens for the session, like most storage mods.
    private static SortMode sortMode = SortMode.COUNT;
    private static boolean descending = true;
    private static String lastSearch = "";

    private static final int TOOL = 12;
    private static final int TOOL_STEP = 14;

    protected TerminalLayout layout;
    private EditBox search;
    private IconButton clearSearch;
    private int searchFieldW;
    private @Nullable String lastSyncedText;
    private List<ViewEntry> view = List.of();
    private int viewVersion = -1;
    private int scrollRow;
    private boolean draggingScroll;

    public GridScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.defaultLayout().width(), menu.defaultLayout().height());
        this.layout = menu.defaultLayout();
    }

    /** The layout for the player's chosen height and width, shrunk to fit the game window. */
    protected TerminalLayout computeLayout() {
        int columns = ClientConfig.terminalWidth().columns;
        int sideRoom = menu.hasSidePanel() ? 30 : 0;
        while (columns > 9 && TerminalLayout.widthFor(columns) + 2 * sideRoom + 8 > width) columns -= 3;
        int section = menu.sectionHeight();
        int fixed = TerminalLayout.of(columns, 0, section).height();
        int maxRows = Mth.clamp((height - 8 - fixed) / 18, TerminalLayout.MIN_ROWS, TerminalLayout.MAX_ROWS);
        ClientConfig.TerminalHeight choice = ClientConfig.terminalHeight();
        int rows = choice == ClientConfig.TerminalHeight.AUTO ? maxRows
                : Mth.clamp(choice.rows - (section > 0 ? 2 : 0), TerminalLayout.MIN_ROWS, maxRows);
        return TerminalLayout.of(columns, rows, section);
    }

    @Override
    protected void init() {
        layout = computeLayout();
        imageWidth = layout.width();
        imageHeight = layout.height();
        inventoryLabelX = layout.dx() + 8;
        inventoryLabelY = layout.invY() - 11;
        menu.applyLayout(layout);
        super.init();

        // Toolbar, right-aligned with the scrollbar: [sort][direction][JEI sync][height][width]
        int right = leftPos + layout.scrollX() + TerminalLayout.SCROLL_W;
        int y = topPos + TerminalLayout.SEARCH_Y;
        int x = right - TOOL;
        addRenderableWidget(IconButton.of(x, y, Icons.WIDTH, () -> Component.translatable("gui.ironvault.width",
                ClientConfig.terminalWidth().columns), b -> {
            ClientConfig.setTerminalWidth(ClientConfig.terminalWidth().next());
            rebuildWidgets();
        }));
        x -= TOOL_STEP;
        addRenderableWidget(IconButton.of(x, y, Icons.HEIGHT, () -> Component.translatable("gui.ironvault.height",
                Component.translatable("gui.ironvault.height." + ClientConfig.terminalHeight().name().toLowerCase(Locale.ROOT))), b -> {
            ClientConfig.setTerminalHeight(ClientConfig.terminalHeight().next());
            rebuildWidgets();
        }));
        if (SearchSync.available()) {
            x -= TOOL_STEP;
            addRenderableWidget(new IconButton(x, y, TOOL, TOOL, () -> Icons.SYNC, null, ClientConfig::jeiSync,
                    () -> Component.translatable(ClientConfig.jeiSync() ? "gui.ironvault.jei_sync.on" : "gui.ironvault.jei_sync.off")
                            .append("\n").append(Component.translatable("gui.ironvault.jei_sync.tooltip").withStyle(ChatFormatting.GRAY)), b -> {
                ClientConfig.setJeiSync(!ClientConfig.jeiSync());
                if (ClientConfig.jeiSync()) {
                    lastSyncedText = search.getValue();
                    SearchSync.set(search.getValue());
                }
            }));
        }
        x -= TOOL_STEP;
        addRenderableWidget(new IconButton(x, y, TOOL, TOOL, () -> descending ? Icons.DESCENDING : Icons.ASCENDING, null, () -> false,
                () -> Component.translatable(descending ? "gui.ironvault.sort.descending" : "gui.ironvault.sort.ascending"), b -> {
            descending = !descending;
            rebuildView();
        }));
        x -= TOOL_STEP;
        addRenderableWidget(new IconButton(x, y, TOOL, TOOL, () -> sortMode.icon, null, () -> false,
                () -> Component.translatable("gui.ironvault.sort.by",
                        Component.translatable("gui.ironvault.sort." + sortMode.name().toLowerCase(Locale.ROOT))), b -> {
            sortMode = sortMode.next();
            rebuildView();
        }));

        // Search box, filling the rest of the row, with a clear button at its right end
        int fieldX = leftPos + TerminalLayout.GRID_X;
        searchFieldW = x - 3 - fieldX;
        search = new EditBox(font, fieldX + 3, y + 2, searchFieldW - 14, 9, Component.translatable("gui.ironvault.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setTextColor(GuiUtil.fieldText());
        search.setHint(Component.translatable("gui.ironvault.search").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        search.setValue(lastSearch);
        search.setResponder(s -> {
            lastSearch = s;
            scrollRow = 0;
            rebuildView();
            if (ClientConfig.jeiSync() && SearchSync.available() && !s.equals(SearchSync.get())) {
                lastSyncedText = s;
                SearchSync.set(s);
            }
        });
        if (ClientConfig.jeiSync() && SearchSync.available()) {
            String jei = SearchSync.get();
            if (jei != null && !jei.isEmpty() && !jei.equals(search.getValue())) search.setValue(jei);
            lastSyncedText = search.getValue();
        }
        addRenderableWidget(search);
        clearSearch = IconButton.of(fieldX + searchFieldW - 11, y + 1, Icons.CLEAR,
                () -> Component.translatable("gui.ironvault.search.clear"), b -> {
                    search.setValue("");
                    setFocused(search);
                }).frameless();
        clearSearch.setWidth(10);
        clearSearch.setHeight(10);
        clearSearch.visible = !search.getValue().isEmpty();
        addRenderableWidget(clearSearch);

        initSection();
        rebuildView();
    }

    /** Adds widgets for the section between grid and inventory. Positions: leftPos + layout.dx(), topPos + layout.sectionY(). */
    protected void initSection() {
    }

    /** Draws the section's background (slot frames are already drawn). */
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
    }

    /** Pulls changes made in JEI's search bar into the terminal while sync is on. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (!ClientConfig.jeiSync() || !SearchSync.available()) return;
        String jei = SearchSync.get();
        if (jei != null && !jei.equals(lastSyncedText) && !jei.equals(search.getValue())) {
            lastSyncedText = jei;
            search.setValue(jei);
        }
    }

    // ------------------------------------------------------------------ view

    private void rebuildView() {
        viewVersion = menu.getClientVersion();
        String query = lastSearch.trim().toLowerCase(Locale.ROOT);
        boolean byMod = query.startsWith("@");
        if (byMod) query = query.substring(1);
        List<ViewEntry> list = new ArrayList<>();
        java.util.Set<ItemResource> craftables = menu.getClientCraftables();
        List<GridEntry> all = new ArrayList<>(menu.getClientEntries());
        java.util.Set<ItemResource> stored = new java.util.HashSet<>();
        for (GridEntry e : all) stored.add(e.resource());
        for (ItemResource c : craftables) if (!stored.contains(c)) all.add(new GridEntry(c, 0));
        for (GridEntry e : all) {
            ItemStack stack = e.resource().toStack(1);
            String name = stack.getHoverName().getString();
            String mod = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
            if (!query.isEmpty()) {
                String hay = byMod ? mod : name.toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            list.add(new ViewEntry(e, stack, name, mod, craftables.contains(e.resource())));
        }
        Comparator<ViewEntry> byName = Comparator.comparing(v -> v.name().toLowerCase(Locale.ROOT));
        Comparator<ViewEntry> cmp = switch (sortMode) {
            case COUNT -> Comparator.<ViewEntry>comparingLong(v -> v.entry().amount()).thenComparing(byName.reversed());
            case NAME -> byName.reversed();
            case MOD -> Comparator.comparing(ViewEntry::modId).thenComparing(byName).reversed();
        };
        if (descending) cmp = cmp.reversed();
        list.sort(cmp);
        view = list;
        scrollRow = Mth.clamp(scrollRow, 0, maxScroll());
    }

    private int totalRows() {
        return (view.size() + layout.columns() - 1) / layout.columns();
    }

    private int maxScroll() {
        return Math.max(0, totalRows() - layout.rows());
    }

    private @Nullable ViewEntry entryAt(double mouseX, double mouseY) {
        int index = gridIndexAt(mouseX, mouseY);
        return index >= 0 && index < view.size() ? view.get(index) : null;
    }

    /** Index into the view list under the mouse, or -1 when outside the grid. */
    private int gridIndexAt(double mouseX, double mouseY) {
        if (!inGrid(mouseX, mouseY)) return -1;
        double x = mouseX - leftPos - TerminalLayout.GRID_X;
        double y = mouseY - topPos - TerminalLayout.GRID_Y;
        return ((int) y / 18 + scrollRow) * layout.columns() + (int) x / 18;
    }

    private boolean inGrid(double mouseX, double mouseY) {
        double x = mouseX - leftPos - TerminalLayout.GRID_X;
        double y = mouseY - topPos - TerminalLayout.GRID_Y;
        return x >= 0 && y >= 0 && x < layout.gridWidth() && y < layout.rows() * 18;
    }

    private boolean inScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - layout.scrollX();
        double y = mouseY - topPos - TerminalLayout.GRID_Y;
        return x >= 0 && x < TerminalLayout.SCROLL_W && y >= 0 && y < layout.rows() * 18;
    }

    // ------------------------------------------------------- JEI integration

    /** The item shown in the grid cell under the mouse, if any (used for JEI's R/U lookup). */
    public @Nullable ItemStack getStackUnderMouse(double mouseX, double mouseY) {
        ViewEntry v = entryAt(mouseX, mouseY);
        return v == null ? null : v.stack();
    }

    /** Screen-space origin (top-left) of the grid cell under the mouse. */
    public int[] getCellOrigin(double mouseX, double mouseY) {
        int cx = (int) (mouseX - leftPos - TerminalLayout.GRID_X) / 18;
        int cy = (int) (mouseY - topPos - TerminalLayout.GRID_Y) / 18;
        return new int[]{leftPos + TerminalLayout.GRID_X + cx * 18, topPos + TerminalLayout.GRID_Y + cy * 18};
    }

    /** Upgrade side panel (wireless terminals, Vault Chest), left of the window. */
    private static final int PANEL_X = GridMenu.UPGRADE_X - 7;
    private static final int PANEL_W = 28;
    private static final int PANEL_Y = 10;

    private int panelHeight() {
        return menu.sideSlotCount() * 18 + 24;
    }

    /** Areas outside the main window that the screen uses (the side panel), so JEI can avoid them. */
    public List<Rect2i> getExtraAreas() {
        List<Rect2i> areas = new ArrayList<>();
        if (menu.hasSidePanel()) areas.add(new Rect2i(leftPos + PANEL_X, topPos + PANEL_Y, PANEL_W + 1, panelHeight() + 1));
        return areas;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        boolean inPanel = menu.hasSidePanel() && mx >= xo + PANEL_X && mx < xo + PANEL_X + PANEL_W
                && my >= yo + PANEL_Y && my < yo + PANEL_Y + panelHeight();
        return !inPanel && super.hasClickedOutside(mx, my, xo, yo);
    }

    // --------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        if (viewVersion != menu.getClientVersion()) rebuildView();
        int x = leftPos;
        int y = topPos;
        if (menu.hasSidePanel()) GuiUtil.panel(g, x + PANEL_X, y + PANEL_Y, PANEL_W, panelHeight());
        extractWindow(g);
        GuiUtil.textField(g, x + TerminalLayout.GRID_X, y + TerminalLayout.SEARCH_Y, searchFieldW, TerminalLayout.SEARCH_H);
        clearSearch.visible = !search.getValue().isEmpty();

        // Item grid
        int gx = x + TerminalLayout.GRID_X;
        int gy = y + TerminalLayout.GRID_Y;
        int columns = layout.columns();
        int rows = layout.rows();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) GuiUtil.slot(g, gx + c * 18 - 1, gy + r * 18 - 1);
        }
        int hovered = gridIndexAt(mouseX, mouseY);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                int index = (r + scrollRow) * columns + c;
                if (index >= view.size()) break;
                ViewEntry v = view.get(index);
                int ix = gx + c * 18;
                int iy = gy + r * 18;
                g.fakeItem(v.stack(), ix, iy);
                g.itemDecorations(font, v.stack(), ix, iy, "");
                GuiUtil.smallCount(g, font, v.entry().amount() == 0 ? I18nText.CRAFT : GuiUtil.formatCount(v.entry().amount()), ix, iy);
                if (v.craftable()) g.fill(ix, iy, ix + 2, iy + 2, 0xFF3FD14A);
                if (index == hovered) g.fill(ix, iy, ix + 16, iy + 16, 0x80FFFFFF);
            }
        }
        int cx = gx + columns * 9;
        int cy = gy + rows * 9;
        if (!menu.isClientConnected()) {
            g.fill(gx, gy, gx + columns * 18 - 2, gy + rows * 18 - 2, 0xA0000000);
            g.centeredText(font, Component.translatable("gui.ironvault.no_network"), cx, cy - 4, 0xFFFF5555);
        } else if (!menu.isClientPowered()) {
            g.fill(gx, gy, gx + columns * 18 - 2, gy + rows * 18 - 2, 0xA0000000);
            g.centeredText(font, Component.translatable("gui.ironvault.no_power"), cx, cy - 10, 0xFFFF5555);
            g.centeredText(font, Component.translatable("gui.ironvault.no_power.hint"), cx, cy + 2, 0xFFE0E0E0);
        } else if (view.isEmpty()) {
            Component msg = lastSearch.isBlank() ? Component.translatable("gui.ironvault.empty") : Component.translatable("gui.ironvault.no_results");
            int mw = font.width(msg) / 2 + 4;
            g.fill(cx - mw, cy - 7, cx + mw, cy + 7, 0xC0303030);
            g.centeredText(font, msg, cx, cy - 4, 0xFFE0E0E0);
        }

        extractScrollbar(g, x + layout.scrollX(), gy, rows * 18);
        GuiUtil.slots(g, menu, x, y);
        extractSection(g, mouseX, mouseY);
    }

    private void extractScrollbar(GuiGraphicsExtractor g, int sx, int top, int trackH) {
        int w = TerminalLayout.SCROLL_W;
        int thumbH = 15;
        int max = maxScroll();
        int thumbY = top + (max == 0 ? 0 : (trackH - thumbH - 1) * scrollRow / max);
        if (GuiUtil.system7()) {
            // Classic Mac scroll bar: grey track, white thumb (hidden when there is nothing to scroll).
            g.outline(sx, top - 1, w, trackH + 1, 0xFF000000);
            g.fill(sx + 1, top, sx + w - 1, top + trackH - 1, max == 0 ? 0xFFFFFFFF : 0xFFBBBBBB);
            if (max > 0) {
                g.outline(sx, thumbY - 1, w, thumbH + 1, 0xFF000000);
                g.fill(sx + 1, thumbY, sx + w - 1, thumbY + thumbH - 1, 0xFFFFFFFF);
                for (int i = 0; i < 3; i++) g.fill(sx + 3, thumbY + 5 + i * 2, sx + w - 3, thumbY + 6 + i * 2, 0xFF000000);
            }
            return;
        }
        GuiUtil.inset(g, sx, top - 1, w, trackH + 1);
        int thumbColor = max == 0 ? 0xFFA0A0A0 : 0xFFE0E0E0;
        g.fill(sx + 1, thumbY, sx + w - 1, thumbY + thumbH, 0xFF555555);
        g.fill(sx + 1, thumbY, sx + w - 2, thumbY + thumbH - 1, thumbColor);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        ViewEntry v = entryAt(mouseX, mouseY);
        if (v == null) return;
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, v.stack()));
        lines.add(Component.translatable("gui.ironvault.stored", String.format("%,d", v.entry().amount())).withStyle(ChatFormatting.GRAY));
        if (v.craftable()) {
            lines.add(Component.translatable(v.entry().amount() == 0 ? "gui.ironvault.craftable.click" : "gui.ironvault.craftable.ctrl")
                    .withStyle(ChatFormatting.GREEN));
        }
        g.setTooltipForNextFrame(font, lines, v.stack().getTooltipImage(), v.stack(), mouseX, mouseY);
    }

    // ----------------------------------------------------------------- input

    protected void sendAction(ItemResource resource, int action) {
        ClientPacketDistributor.sendToServer(new GridActionPayload(menu.containerId, resource, action));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (search.isMouseOver(mx, my) && event.button() == 1) {
            search.setValue("");
            return true;
        }
        if (inScrollbar(mx, my)) {
            draggingScroll = true;
            scrollTo(my);
            return true;
        }
        if (inGrid(mx, my) && menu.isClientConnected() && menu.isClientPowered()) {
            int button = event.button();
            if (button != 0 && button != 1) return true;
            if (!menu.getCarried().isEmpty()) {
                sendAction(ItemResource.EMPTY, button == 0 ? GridActionPayload.INSERT_CARRIED : GridActionPayload.INSERT_ONE);
            } else {
                ViewEntry v = entryAt(mx, my);
                if (v != null && v.craftable() && (v.entry().amount() == 0 || event.hasControlDown())) {
                    minecraft.setScreen(new CraftAmountScreen(this, menu, v.entry().resource()));
                    return true;
                }
                if (v != null) {
                    int action = event.hasShiftDown() ? GridActionPayload.MOVE_TO_INVENTORY
                            : button == 0 ? GridActionPayload.PICKUP_STACK : GridActionPayload.PICKUP_HALF;
                    sendAction(v.entry().resource(), action);
                }
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingScroll) {
            scrollTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingScroll = false;
        return super.mouseReleased(event);
    }

    private void scrollTo(double mouseY) {
        double rel = (mouseY - topPos - TerminalLayout.GRID_Y - 7) / (layout.rows() * 18 - 15.0);
        scrollRow = Mth.clamp((int) Math.round(rel * maxScroll()), 0, maxScroll());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inGrid(mouseX, mouseY) || inScrollbar(mouseX, mouseY)) {
            scrollRow = Mth.clamp(scrollRow - (int) Math.signum(scrollY), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && !event.isEscape()) {
            search.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }
}
