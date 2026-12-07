package dev.ironvault.client;

import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.packet.GridEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Screen for the Terminal, Crafting Terminal and Wireless Terminal. */
public class GridScreen<T extends GridMenu> extends AbstractContainerScreen<T> {
    private enum SortMode {
        COUNT, NAME, MOD;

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

    private static final int SCROLL_X = GridMenu.GRID_X + GridMenu.COLUMNS * 18 + 4;
    private static final int SCROLL_W = 12;

    private final boolean crafting;
    private final int rows;
    private EditBox search;
    private Button sortButton;
    private Button directionButton;
    private @Nullable Button syncButton;
    private @Nullable String lastSyncedText;
    private List<ViewEntry> view = List.of();
    private int viewVersion = -1;
    private int scrollRow;
    private boolean draggingScroll;

    public GridScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 193, imageHeight(menu));
        this.crafting = menu instanceof CraftingTerminalMenu;
        this.rows = menu.rows();
        this.inventoryLabelY = menu.slots.get(menu.playerSlotStart()).y - 11;
    }

    private static int imageHeight(GridMenu menu) {
        return menu.slots.get(menu.playerSlotStart()).y + 58 + 16 + 7;
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(font, leftPos + 83, topPos + 6, 88, 9, Component.translatable("gui.ironvault.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setTextColor(0xFFFFFFFF);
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

        sortButton = addRenderableWidget(Button.builder(sortLabel(), b -> {
            sortMode = sortMode.next();
            b.setMessage(sortLabel());
            rebuildView();
        }).bounds(leftPos + imageWidth + 2, topPos + 18, 46, 18).tooltip(Tooltip.create(Component.translatable("gui.ironvault.sort.tooltip"))).build());
        directionButton = addRenderableWidget(Button.builder(directionLabel(), b -> {
            descending = !descending;
            b.setMessage(directionLabel());
            rebuildView();
        }).bounds(leftPos + imageWidth + 2, topPos + 38, 46, 18).build());

        if (SearchSync.available()) {
            syncButton = addRenderableWidget(Button.builder(syncLabel(), b -> {
                ClientConfig.setJeiSync(!ClientConfig.jeiSync());
                b.setMessage(syncLabel());
                if (ClientConfig.jeiSync()) {
                    lastSyncedText = search.getValue();
                    SearchSync.set(search.getValue());
                }
            }).bounds(leftPos + imageWidth + 2, topPos + 58, 46, 18)
                    .tooltip(Tooltip.create(Component.translatable("gui.ironvault.jei_sync.tooltip"))).build());
        }

        if (crafting) {
            addRenderableWidget(Button.builder(Component.translatable("gui.ironvault.encode"), b -> {
                if (menu.clickMenuButton(minecraft.player, CraftingTerminalMenu.BUTTON_ENCODE)) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CraftingTerminalMenu.BUTTON_ENCODE);
                }
            }).bounds(leftPos + CraftingTerminalMenu.PATTERN_X - 14, topPos + CraftingTerminalMenu.CRAFT_Y, 42, 14)
                    .tooltip(Tooltip.create(Component.translatable("gui.ironvault.encode.tooltip"))).build());
            addRenderableWidget(Button.builder(Component.literal("x"), b -> sendAction(ItemResource.EMPTY, GridActionPayload.CLEAR_CRAFTING_GRID))
                    .bounds(leftPos + CraftingTerminalMenu.CRAFT_X - 14, topPos + CraftingTerminalMenu.CRAFT_Y, 11, 11)
                    .tooltip(Tooltip.create(Component.translatable("gui.ironvault.clear_grid"))).build());
        }
        rebuildView();
    }

    private static Component syncLabel() {
        return Component.translatable(ClientConfig.jeiSync() ? "gui.ironvault.jei_sync.on" : "gui.ironvault.jei_sync.off");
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

    private static Component sortLabel() {
        return Component.translatable("gui.ironvault.sort." + sortMode.name().toLowerCase(Locale.ROOT));
    }

    private static Component directionLabel() {
        return Component.translatable(descending ? "gui.ironvault.sort.descending" : "gui.ironvault.sort.ascending");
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
        return (view.size() + GridMenu.COLUMNS - 1) / GridMenu.COLUMNS;
    }

    private int maxScroll() {
        return Math.max(0, totalRows() - rows);
    }

    private @Nullable ViewEntry entryAt(double mouseX, double mouseY) {
        int index = gridIndexAt(mouseX, mouseY);
        return index >= 0 && index < view.size() ? view.get(index) : null;
    }

    /** Index into the view list under the mouse, or -1 when outside the grid. */
    private int gridIndexAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos - GridMenu.GRID_X;
        double y = mouseY - topPos - GridMenu.GRID_Y;
        if (x < 0 || y < 0 || x >= GridMenu.COLUMNS * 18 || y >= rows * 18) return -1;
        return ((int) y / 18 + scrollRow) * GridMenu.COLUMNS + (int) x / 18;
    }

    private boolean inGrid(double mouseX, double mouseY) {
        double x = mouseX - leftPos - GridMenu.GRID_X;
        double y = mouseY - topPos - GridMenu.GRID_Y;
        return x >= 0 && y >= 0 && x < GridMenu.COLUMNS * 18 && y < rows * 18;
    }

    private boolean inScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - SCROLL_X;
        double y = mouseY - topPos - GridMenu.GRID_Y;
        return x >= 0 && x < SCROLL_W && y >= 0 && y < rows * 18;
    }

    // ------------------------------------------------------- JEI integration

    /** The item shown in the grid cell under the mouse, if any (used for JEI's R/U lookup). */
    public @Nullable ItemStack getStackUnderMouse(double mouseX, double mouseY) {
        ViewEntry v = entryAt(mouseX, mouseY);
        return v == null ? null : v.stack();
    }

    /** Screen-space origin (top-left) of the grid cell under the mouse. */
    public int[] getCellOrigin(double mouseX, double mouseY) {
        int cx = (int) (mouseX - leftPos - GridMenu.GRID_X) / 18;
        int cy = (int) (mouseY - topPos - GridMenu.GRID_Y) / 18;
        return new int[]{leftPos + GridMenu.GRID_X + cx * 18, topPos + GridMenu.GRID_Y + cy * 18};
    }

    /** Upgrade side panel (wireless terminals only), left of the window. */
    private static final int PANEL_X = GridMenu.UPGRADE_X - 7;
    private static final int PANEL_W = 28;

    private int panelHeight() {
        return menu.sideSlotCount() * 18 + 24;
    }


    /** Areas outside the main window that the screen uses (sort buttons, upgrade panel), so JEI can avoid them. */
    public java.util.List<net.minecraft.client.renderer.Rect2i> getExtraAreas() {
        java.util.List<net.minecraft.client.renderer.Rect2i> areas = new java.util.ArrayList<>();
        areas.add(new net.minecraft.client.renderer.Rect2i(leftPos + imageWidth, topPos + 16, 50, 62));
        if (menu.hasSidePanel()) areas.add(new net.minecraft.client.renderer.Rect2i(leftPos + PANEL_X, topPos + 10, PANEL_W, panelHeight()));
        return areas;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        boolean inPanel = menu.hasSidePanel() && mx >= xo + PANEL_X && mx < xo + PANEL_X + PANEL_W
                && my >= yo + 10 && my < yo + 10 + panelHeight();
        return !inPanel && super.hasClickedOutside(mx, my, xo, yo);
    }

    // --------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        if (viewVersion != menu.getClientVersion()) rebuildView();
        int x = leftPos;
        int y = topPos;
        if (menu.hasSidePanel()) GuiUtil.panel(g, x + PANEL_X, y + 10, PANEL_W, panelHeight());
        GuiUtil.panel(g, x, y, imageWidth, imageHeight);

        // Search field
        g.fill(x + 81, y + 4, x + 173, y + 16, 0xFF000000);
        g.fill(x + 82, y + 5, x + 172, y + 15, 0xFF2B2B2B);

        // Item grid
        GuiUtil.inset(g, x + GridMenu.GRID_X - 1, y + GridMenu.GRID_Y - 1, GridMenu.COLUMNS * 18 + 1, rows * 18 + 1);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < GridMenu.COLUMNS; c++) {
                GuiUtil.slot(g, x + GridMenu.GRID_X + c * 18 - 1, y + GridMenu.GRID_Y + r * 18 - 1);
            }
        }
        int hovered = gridIndexAt(mouseX, mouseY);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < GridMenu.COLUMNS; c++) {
                int index = (r + scrollRow) * GridMenu.COLUMNS + c;
                if (index >= view.size()) break;
                ViewEntry v = view.get(index);
                int ix = x + GridMenu.GRID_X + c * 18;
                int iy = y + GridMenu.GRID_Y + r * 18;
                g.fakeItem(v.stack(), ix, iy);
                g.itemDecorations(font, v.stack(), ix, iy, "");
                if (v.entry().amount() == 0) {
                    GuiUtil.smallCount(g, font, I18nText.CRAFT, ix, iy);
                } else {
                    GuiUtil.smallCount(g, font, GuiUtil.formatCount(v.entry().amount()), ix, iy);
                }
                if (v.craftable()) g.fill(ix, iy, ix + 2, iy + 2, 0xFF3FD14A);
                if (index == hovered) g.fill(ix, iy, ix + 16, iy + 16, 0x80FFFFFF);
            }
        }
        if (!menu.isClientConnected()) {
            g.fill(x + GridMenu.GRID_X, y + GridMenu.GRID_Y, x + GridMenu.GRID_X + GridMenu.COLUMNS * 18 - 2, y + GridMenu.GRID_Y + rows * 18 - 2, 0xA0000000);
            g.centeredText(font, Component.translatable("gui.ironvault.no_network"), x + GridMenu.GRID_X + GridMenu.COLUMNS * 9, y + GridMenu.GRID_Y + rows * 9 - 4, 0xFFFF5555);
        } else if (!menu.isClientPowered()) {
            g.fill(x + GridMenu.GRID_X, y + GridMenu.GRID_Y, x + GridMenu.GRID_X + GridMenu.COLUMNS * 18 - 2, y + GridMenu.GRID_Y + rows * 18 - 2, 0xA0000000);
            int cx = x + GridMenu.GRID_X + GridMenu.COLUMNS * 9;
            int cy = y + GridMenu.GRID_Y + rows * 9;
            g.centeredText(font, Component.translatable("gui.ironvault.no_power"), cx, cy - 10, 0xFFFF5555);
            g.centeredText(font, Component.translatable("gui.ironvault.no_power.hint"), cx, cy + 2, 0xFFE0E0E0);
        } else if (view.isEmpty()) {
            Component msg = lastSearch.isBlank() ? Component.translatable("gui.ironvault.empty") : Component.translatable("gui.ironvault.no_results");
            int mw = font.width(msg) / 2 + 4;
            int mcx = x + GridMenu.GRID_X + GridMenu.COLUMNS * 9;
            int mcy = y + GridMenu.GRID_Y + rows * 9 - 4;
            g.fill(mcx - mw, mcy - 3, mcx + mw, mcy + 11, 0xC0303030);
            g.centeredText(font, msg, x + GridMenu.GRID_X + GridMenu.COLUMNS * 9, y + GridMenu.GRID_Y + rows * 9 - 4, 0xFFE0E0E0);
        }

        // Scrollbar
        int trackH = rows * 18;
        GuiUtil.inset(g, x + SCROLL_X, y + GridMenu.GRID_Y - 1, SCROLL_W, trackH + 1);
        int thumbH = 15;
        int max = maxScroll();
        int thumbY = y + GridMenu.GRID_Y + (max == 0 ? 0 : (trackH - thumbH - 1) * scrollRow / max);
        int thumbColor = max == 0 ? 0xFFA0A0A0 : 0xFFE0E0E0;
        g.fill(x + SCROLL_X + 1, thumbY, x + SCROLL_X + SCROLL_W - 1, thumbY + thumbH, 0xFF555555);
        g.fill(x + SCROLL_X + 1, thumbY, x + SCROLL_X + SCROLL_W - 2, thumbY + thumbH - 1, thumbColor);

        GuiUtil.slots(g, menu, x, y);
        if (crafting) {
            int ax = x + CraftingTerminalMenu.RESULT_X - 24;
            int ay = y + CraftingTerminalMenu.RESULT_Y + 4;
            g.text(font, "→", ax + 4, ay, GuiUtil.LABEL, false);
            // Large vanilla-style result slot
            GuiUtil.inset(g, x + CraftingTerminalMenu.RESULT_X - 5, y + CraftingTerminalMenu.RESULT_Y - 5, 26, 26);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // Long titles (e.g. "Crafting Terminal") are shortened so they never run under the search box.
        int maxWidth = 81 - titleLabelX - 3;
        String text = title.getString();
        if (font.width(text) > maxWidth) text = font.plainSubstrByWidth(text, maxWidth - font.width("...")) + "...";
        g.text(font, text, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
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

    private void sendAction(ItemResource resource, int action) {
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
        double rel = (mouseY - topPos - GridMenu.GRID_Y - 7) / (rows * 18 - 15.0);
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
