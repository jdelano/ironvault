package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.TerminalLayout;
import dev.ironvault.packet.FluidActionPayload;
import dev.ironvault.packet.FluidEntry;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.packet.GridEntry;
import dev.ironvault.storage.Fluids;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Screen for every terminal (Terminal, Crafting and Pattern Encoding Terminals, wireless terminals,
 * Vault Chest). A column of tool buttons (sort, direction, recipe viewer sync, height, width) runs down the
 * left. To its right: the "Storage" label with the search box, the item grid with its scrollbar,
 * an optional section added by subclasses, and the player's inventory. Height and width follow the
 * client config and change live; the zoom box changes them too.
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

    /** Which items the grid shows: all of them, only those the Autocrafters can make, or only the others. */
    private enum CraftFilter {
        ALL(Icons.SHOW_ALL), CRAFTABLE(Icons.SHOW_CRAFTABLE), NOT_CRAFTABLE(Icons.SHOW_NOT_CRAFTABLE);

        final String[] icon;

        CraftFilter(String[] icon) {
            this.icon = icon;
        }

        CraftFilter next() {
            return values()[(ordinal() + 1) % values().length];
        }

        boolean shows(boolean craftable) {
            return this == ALL || (this == CRAFTABLE) == craftable;
        }
    }

    /** A grid cell: an item, a fluid or a Mekanism chemical (the last two with {@code item} null and {@code stack} empty). */
    private record ViewEntry(@Nullable ItemResource item, @Nullable FluidResource fluid, dev.ironvault.storage.@Nullable ChemicalResource chemical,
                             long amount, ItemStack stack, String name, String modId, boolean craftable) {
        /** Counted in millibuckets: a fluid or a chemical. */
        boolean isFluid() {
            return fluid != null || chemical != null;
        }

        /** Weight when sorting by count: a bucket counts as one item. */
        double weight() {
            return isFluid() ? amount / 1_000.0 : amount;
        }
    }

    // The sort order, its direction and the filter are saved in the client config (every terminal, block or wireless,
    // opens with them, after a restart too); the search is remembered across screens for the session.
    private static SortMode sortMode = SortMode.COUNT;
    private static boolean descending = true;
    private static CraftFilter craftFilter = CraftFilter.ALL;
    private static String lastSearch = "";

    /** Picks up the saved sort order, direction and filter (they may have been changed on the Mods screen meanwhile). */
    private static void loadView() {
        sortMode = SortMode.valueOf(ClientConfig.terminalSort().name());
        descending = ClientConfig.terminalSortDescending();
        craftFilter = CraftFilter.valueOf(ClientConfig.terminalShow().name());
    }

    private static void saveView() {
        ClientConfig.setTerminalView(ClientConfig.TerminalSort.valueOf(sortMode.name()), descending,
                ClientConfig.TerminalShow.valueOf(craftFilter.name()));
    }
    /** Size to go back to when the zoom box is clicked again. */
    private static ClientConfig.@Nullable TerminalWidth unzoomedWidth;
    private static ClientConfig.@Nullable TerminalHeight unzoomedHeight;

    /** Ticks before a held scroll arrow starts repeating. */
    private static final int REPEAT_DELAY = 6;

    protected TerminalLayout layout;
    private EditBox search;
    private IconButton clearSearch;
    private int searchFieldX;
    private int searchFieldW;
    private @Nullable String lastSyncedText;
    private List<ViewEntry> view = List.of();
    private int viewVersion = -1;
    private int scrollRow;

    /** Scrollbar interaction: dragging the thumb (with the grab offset), or holding an arrow (-1 up, 1 down). */
    private boolean draggingThumb;
    private int thumbGrab;
    private int heldArrow;
    private int heldTicks;

    public GridScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.defaultLayout().width(), menu.defaultLayout().height());
        this.layout = menu.defaultLayout();
    }

    /** The layout for a height and width choice, shrunk to fit the game window. */
    protected TerminalLayout computeLayout(ClientConfig.TerminalWidth widthChoice, ClientConfig.TerminalHeight heightChoice) {
        return layoutFor(widthChoice, heightChoice, menu.sectionHeight(),
                sideRoom(menu.universalTab() != null, menu.hasSidePanel() || menu.wireless()), width, height);
    }

    /** Room the window needs on each side (it's centred): the tab column hangs off the left, the card panel off the right. */
    private static int sideRoom(boolean tabs, boolean panel) {
        return tabs || panel ? 30 : 0;
    }

    /** The layout for a size choice and a section height, shrunk to fit a game window of {@code screenW} x {@code screenH}. */
    public static TerminalLayout layoutFor(ClientConfig.TerminalWidth widthChoice, ClientConfig.TerminalHeight heightChoice,
                                           int section, int sideRoom, int screenW, int screenH) {
        int columns = widthChoice.columns;
        while (columns > 9 && TerminalLayout.widthFor(columns) + 2 * sideRoom + 8 > screenW) columns -= 3;
        int fixed = TerminalLayout.of(columns, 0, section).height();
        int maxRows = Mth.clamp((screenH - 8 - fixed) / 18, TerminalLayout.MIN_ROWS, TerminalLayout.MAX_ROWS);
        int rows = heightChoice == ClientConfig.TerminalHeight.AUTO ? maxRows
                : Mth.clamp(heightChoice.rows - (section > 0 ? 2 : 0), TerminalLayout.MIN_ROWS, maxRows);
        return TerminalLayout.of(columns, rows, section);
    }

    /**
     * The window every tab of a Universal Terminal uses: the size its Crafting tab has, so switching tabs
     * never moves the tab column or resizes the window.
     */
    public static TerminalLayout universalLayout(int screenW, int screenH, boolean wireless) {
        return layoutFor(ClientConfig.terminalWidth(), ClientConfig.terminalHeight(),
                dev.ironvault.menu.CraftingTerminalMenu.SECTION_H, sideRoom(true, wireless), screenW, screenH);
    }

    @Override
    protected void init() {
        loadView();
        layout = computeLayout(ClientConfig.terminalWidth(), ClientConfig.terminalHeight());
        imageWidth = layout.width();
        imageHeight = layout.height();
        inventoryLabelX = layout.sectionX() - 1;
        inventoryLabelY = layout.invLabelY();
        menu.applyLayout(layout);
        super.init();
        addTerminalTabs();
        if (menu.hasSidePanel()) {
            magnetButton = addRenderableWidget(IconButton.tool(leftPos + GridMenu.sideSlotX(imageWidth) - 1,
                    topPos + GridMenu.UPGRADE_Y + menu.sideSlotCount() * 18 + 2, this::magnetIcon,
                    () -> menu.magnetMode() != WirelessCards.MAGNET_OFF, this::magnetTooltip, b -> {
                        if (menu.clickMenuButton(minecraft.player, GridMenu.BUTTON_MAGNET)) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GridMenu.BUTTON_MAGNET);
                        }
                    }));
            magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
            autoStockButton = addRenderableWidget(IconButton.tool(leftPos + GridMenu.sideSlotX(imageWidth) - 1,
                    topPos + GridMenu.UPGRADE_Y + menu.sideSlotCount() * 18 + 2, () -> dev.ironvault.client.widget.Icons.AUTO_STOCK, () -> false,
                    () -> Component.translatable("gui.ironvault.auto_stock.open").append("\n")
                            .append(Component.translatable("gui.ironvault.auto_stock.open.tooltip").withStyle(ChatFormatting.GRAY)),
                    b -> {
                        if (menu.clickMenuButton(minecraft.player, GridMenu.BUTTON_AUTO_STOCK)) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GridMenu.BUTTON_AUTO_STOCK);
                        }
                    }));
            placeAutoStockButton();
        }
        draggingThumb = false;
        heldArrow = 0;

        // Tool column: [sort][direction][craftable filter][viewer sync][height][width]
        int tx = leftPos + TerminalLayout.TOOL_X;
        int[] ty = {topPos + TerminalLayout.GRID_Y - 1};
        tool(tx, ty, () -> sortMode.icon, () -> false, () -> Component.translatable("gui.ironvault.sort.by",
                Component.translatable("gui.ironvault.sort." + sortMode.name().toLowerCase(Locale.ROOT)))
                .append("\n").append(Component.translatable("gui.ironvault.sort.tooltip").withStyle(ChatFormatting.GRAY)), () -> {
            sortMode = sortMode.next();
            saveView();
            rebuildView();
        });
        tool(tx, ty, () -> descending ? Icons.DESCENDING : Icons.ASCENDING, () -> false,
                () -> Component.translatable(descending ? "gui.ironvault.sort.descending" : "gui.ironvault.sort.ascending"), () -> {
                    descending = !descending;
                    saveView();
                    rebuildView();
                });
        tool(tx, ty, () -> craftFilter.icon, () -> craftFilter != CraftFilter.ALL, () -> Component.translatable("gui.ironvault.show",
                Component.translatable("gui.ironvault.show." + craftFilter.name().toLowerCase(Locale.ROOT)))
                .append("\n").append(Component.translatable("gui.ironvault.show.tooltip").withStyle(ChatFormatting.GRAY)), () -> {
            craftFilter = craftFilter.next();
            saveView();
            scrollRow = 0;
            rebuildView();
        });
        if (SearchSync.available()) {
            tool(tx, ty, () -> Icons.SYNC, ClientConfig::jeiSync,
                    () -> Component.translatable(ClientConfig.jeiSync() ? "gui.ironvault.jei_sync.on" : "gui.ironvault.jei_sync.off")
                            .append("\n").append(Component.translatable("gui.ironvault.jei_sync.tooltip").withStyle(ChatFormatting.GRAY)), () -> {
                        ClientConfig.setJeiSync(!ClientConfig.jeiSync());
                        if (ClientConfig.jeiSync()) {
                            lastSyncedText = search.getValue();
                            SearchSync.set(search.getValue());
                        }
                    });
        }
        tool(tx, ty, () -> Icons.HEIGHT, () -> false, () -> Component.translatable("gui.ironvault.height",
                ClientConfig.terminalHeight().getTranslatedName()), () -> {
            ClientConfig.setTerminalHeight(ClientConfig.terminalHeight().next());
            rebuildWidgets();
        });
        tool(tx, ty, () -> Icons.WIDTH, () -> false, () -> Component.translatable("gui.ironvault.width",
                ClientConfig.terminalWidth().getTranslatedName()), () -> {
            ClientConfig.setTerminalWidth(ClientConfig.terminalWidth().next());
            rebuildWidgets();
        });

        // "Storage" label, then the search box to the right edge of the scrollbar, with a clear button inside
        int y = topPos + TerminalLayout.SEARCH_Y;
        searchFieldX = leftPos + TerminalLayout.GRID_X - 1 + font.width(storageLabel()) + 6;
        searchFieldW = leftPos + layout.contentRight() - searchFieldX;
        search = new EditBox(font, searchFieldX + 3, y + 2, searchFieldW - 16, 9, Component.translatable("gui.ironvault.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setTextColor(GuiUtil.fieldText());
        search.setTextShadow(!GuiUtil.system7());
        // EditBox always draws its hint with a shadow; the System 7 look draws its own, flat (see extractBackground)
        if (!GuiUtil.system7()) {
            search.setHint(Component.translatable("gui.ironvault.search").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        search.setValue(lastSearch);
        // How to search, once the mouse has rested on the box for a moment (it would be in the way while typing)
        search.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.ironvault.search.tooltip")));
        search.setTooltipDelay(java.time.Duration.ofMillis(700));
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
        clearSearch = new IconButton(searchFieldX + searchFieldW - 12, y + 1, 10, 10, () -> Icons.CLEAR, null, () -> false,
                () -> Component.translatable("gui.ironvault.search.clear"), b -> {
            search.setValue("");
            setFocused(search);
        }).frameless();
        clearSearch.visible = !search.getValue().isEmpty();
        addRenderableWidget(clearSearch);

        initSection();
        rebuildView();
    }

    /** Adds the next button of the tool column at (x, y[0]) and moves y[0] down. */
    private void tool(int x, int[] y, Supplier<String[]> icon, BooleanSupplier on, Supplier<Component> tooltip, Runnable action) {
        addRenderableWidget(IconButton.tool(x, y[0], icon, on, tooltip, b -> action.run()));
        y[0] += TerminalLayout.TOOL_STEP;
    }

    protected Component storageLabel() {
        return Component.translatable("gui.ironvault.storage");
    }

    /** Label above the section panel, if the screen has a section. */
    protected @Nullable Component sectionLabel() {
        return null;
    }

    /** Adds widgets for the section. Its contents start at leftPos + layout.sectionX(), topPos + layout.sectionY(). */
    protected void initSection() {
    }

    /** Draws the section's background over its panel (slot frames are already drawn). */
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
    }

    /** The Magnet Card's mode button, under the card slots (shown while a Magnet Card is in them). */
    private @Nullable IconButton magnetButton;

    private String[] magnetIcon() {
        return switch (menu.magnetMode()) {
            case WirelessCards.MAGNET_OFF -> Icons.MAGNET_OFF;
            case WirelessCards.MAGNET_NETWORK -> Icons.MAGNET_NETWORK;
            default -> Icons.MAGNET_INVENTORY;
        };
    }

    private Component magnetTooltip() {
        String mode = switch (menu.magnetMode()) {
            case WirelessCards.MAGNET_OFF -> "off";
            case WirelessCards.MAGNET_NETWORK -> "network";
            default -> "inventory";
        };
        return Component.translatable("gui.ironvault.magnet." + mode).append("\n")
                .append(Component.translatable("gui.ironvault.magnet." + mode + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private boolean showsMagnet() {
        return magnetButton != null && magnetButton.visible;
    }

    private @Nullable IconButton autoStockButton;

    /** The Auto-stock button: under the magnet's, or in its place without a Magnet Card. */
    private void placeAutoStockButton() {
        if (autoStockButton == null) return;
        autoStockButton.visible = menu.hasCard(UpgradeItem.Type.AUTO_STOCK);
        autoStockButton.setY(topPos + GridMenu.UPGRADE_Y + menu.sideSlotCount() * 18 + 2 + (showsMagnet() ? 20 : 0));
    }

    private boolean showsAutoStock() {
        return autoStockButton != null && autoStockButton.visible;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (magnetButton != null) magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
        placeAutoStockButton();
        if (heldArrow != 0 && ++heldTicks > REPEAT_DELAY) scrollRow = Mth.clamp(scrollRow + heldArrow, 0, maxScroll());
        // Pull changes made in the recipe viewer's search bar into the terminal while sync is on
        if (!ClientConfig.jeiSync() || !SearchSync.available()) return;
        String jei = SearchSync.get();
        if (jei != null && !jei.equals(lastSyncedText) && !jei.equals(search.getValue())) {
            lastSyncedText = jei;
            search.setValue(jei);
        }
    }

    // ------------------------------------------------------------------ zoom

    @Override
    protected boolean hasZoomBox() {
        return true;
    }

    /** Toggles between the largest window that fits and the size chosen before. */
    @Override
    protected void zoom() {
        TerminalLayout max = computeLayout(ClientConfig.TerminalWidth.WIDE, ClientConfig.TerminalHeight.AUTO);
        boolean zoomed = layout.columns() == max.columns() && layout.rows() == max.rows();
        if (zoomed) {
            ClientConfig.setTerminalWidth(unzoomedWidth != null ? unzoomedWidth : ClientConfig.TerminalWidth.NARROW);
            ClientConfig.setTerminalHeight(unzoomedHeight != null ? unzoomedHeight : ClientConfig.TerminalHeight.MEDIUM);
        } else {
            unzoomedWidth = ClientConfig.terminalWidth();
            unzoomedHeight = ClientConfig.terminalHeight();
            ClientConfig.setTerminalWidth(ClientConfig.TerminalWidth.WIDE);
            ClientConfig.setTerminalHeight(ClientConfig.TerminalHeight.AUTO);
        }
        rebuildWidgets();
    }

    // ------------------------------------------------------------------ view

    /** Items' tooltips as text, for {@code ~} searches: worked out once per item while the screen is open. */
    private final java.util.Map<ItemResource, String> tooltips = new java.util.HashMap<>();
    private boolean tooltipsAdvanced;

    private String tooltipText(ItemResource resource, ItemStack stack) {
        // What you'd see on hover, so advanced tooltips (F3+H) can be searched too
        boolean advanced = minecraft.options.advancedItemTooltips;
        if (advanced != tooltipsAdvanced) {
            tooltips.clear();
            tooltipsAdvanced = advanced;
        }
        return tooltips.computeIfAbsent(resource, r -> dev.ironvault.storage.SearchQuery.tooltipText(stack,
                net.minecraft.world.item.Item.TooltipContext.of(minecraft.level), minecraft.player, advanced));
    }

    private void rebuildView() {
        viewVersion = menu.getClientVersion();
        dev.ironvault.storage.SearchQuery query = dev.ironvault.storage.SearchQuery.parse(lastSearch);
        List<ViewEntry> list = new ArrayList<>();
        Set<net.neoforged.neoforge.transfer.resource.Resource> craftables = menu.getClientCraftables();
        List<GridEntry> all = new ArrayList<>(menu.getClientEntries());
        Set<ItemResource> stored = new HashSet<>();
        for (GridEntry e : all) stored.add(e.resource());
        // What the network can craft but holds none of shows too, with "Craft" for its amount: items, fluids, chemicals
        List<FluidEntry> fluids = new ArrayList<>(menu.getClientFluids());
        List<dev.ironvault.packet.ChemicalEntry> chemicals = new ArrayList<>(menu.getClientChemicals());
        Set<FluidResource> storedFluids = new HashSet<>();
        for (FluidEntry f : fluids) storedFluids.add(f.resource());
        Set<dev.ironvault.storage.ChemicalResource> storedChemicals = new HashSet<>();
        for (dev.ironvault.packet.ChemicalEntry c : chemicals) storedChemicals.add(c.resource());
        for (net.neoforged.neoforge.transfer.resource.Resource c : craftables) {
            if (c instanceof ItemResource item && !stored.contains(item)) all.add(new GridEntry(item, 0));
            else if (c instanceof FluidResource fluid && !storedFluids.contains(fluid)) fluids.add(new FluidEntry(fluid, 0));
            else if (c instanceof dev.ironvault.storage.ChemicalResource chemical && !storedChemicals.contains(chemical)) {
                chemicals.add(new dev.ironvault.packet.ChemicalEntry(chemical, 0));
            }
        }
        for (GridEntry e : all) {
            ItemResource resource = e.resource();
            if (!craftFilter.shows(craftables.contains(resource))) continue;
            ItemStack stack = resource.toStack(1);
            String name = stack.getHoverName().getString();
            String mod = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
            if (!query.matches(name, mod, () -> resource.typeHolder().tags().map(net.minecraft.tags.TagKey::location), () -> tooltipText(resource, stack))) continue;
            list.add(new ViewEntry(e.resource(), null, null, e.amount(), stack, name, mod, craftables.contains(e.resource())));
        }
        for (FluidEntry f : fluids) {
            boolean craftable = craftables.contains(f.resource());
            if (!craftFilter.shows(craftable)) continue;
            String name = f.resource().getHoverName().getString();
            String mod = BuiltInRegistries.FLUID.getKey(f.resource().getFluid()).getNamespace();
            if (!query.matches(name, mod, () -> f.resource().typeHolder().tags().map(net.minecraft.tags.TagKey::location))) continue;
            list.add(new ViewEntry(null, f.resource(), null, f.amount(), ItemStack.EMPTY, name, mod, craftable));
        }
        for (dev.ironvault.packet.ChemicalEntry c : chemicals) {
            boolean craftable = craftables.contains(c.resource());
            if (!craftFilter.shows(craftable)) continue;
            String name = c.resource().name().getString();
            String mod = c.resource().id().getNamespace();
            if (!query.matches(name, mod, java.util.stream.Stream::empty)) continue;
            list.add(new ViewEntry(null, null, c.resource(), c.amount(), ItemStack.EMPTY, name, mod, craftable));
        }
        Comparator<ViewEntry> byName = Comparator.comparing(v -> v.name().toLowerCase(Locale.ROOT));
        Comparator<ViewEntry> cmp = switch (sortMode) {
            case COUNT -> Comparator.<ViewEntry>comparingDouble(ViewEntry::weight).thenComparing(byName.reversed());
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

    // Scrollbar geometry (absolute): it runs alongside the grid's outline.
    private int scrollTop() {
        return topPos + TerminalLayout.GRID_Y - 1;
    }

    private int scrollHeight() {
        return layout.rows() * 18;
    }

    private boolean inScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - layout.scrollX();
        double y = mouseY - scrollTop();
        return x >= 0 && x < TerminalLayout.SCROLL_W && y >= 0 && y < scrollHeight();
    }

    private int thumbY() {
        int max = maxScroll();
        return GuiUtil.scrollThumbY(scrollTop(), TerminalLayout.SCROLL_W, scrollHeight(), max == 0 ? 0 : (float) scrollRow / max);
    }

    // ------------------------------------------------------- JEI integration

    /** The item shown in the grid cell under the mouse, if any (used for JEI's R/U lookup). */
    public @Nullable ItemStack getStackUnderMouse(double mouseX, double mouseY) {
        ViewEntry v = entryAt(mouseX, mouseY);
        return v == null || v.isFluid() ? null : v.stack();
    }

    /** The fluid shown in the grid cell under the mouse, if any (used for JEI's R/U lookup). */
    public @Nullable FluidStack getFluidUnderMouse(double mouseX, double mouseY) {
        ViewEntry v = entryAt(mouseX, mouseY);
        return v == null || v.fluid() == null ? null : v.fluid().toStack(FluidType.BUCKET_VOLUME);
    }

    /** Screen-space origin (top-left) of the grid cell under the mouse. */
    public int[] getCellOrigin(double mouseX, double mouseY) {
        int cx = (int) (mouseX - leftPos - TerminalLayout.GRID_X) / 18;
        int cy = (int) (mouseY - topPos - TerminalLayout.GRID_Y) / 18;
        return new int[]{leftPos + TerminalLayout.GRID_X + cx * 18, topPos + TerminalLayout.GRID_Y + cy * 18};
    }

    /** The Magnet Card's mode button under the cards in the upgrade panel (wireless terminals, Vault Chest). */
    @Override
    protected int upgradePanelExtra() {
        return (showsMagnet() ? 20 : 0) + (showsAutoStock() ? 20 : 0);
    }

    // --------------------------------------------------------------- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        if (viewVersion != menu.getClientVersion()) rebuildView();
        boolean s7 = GuiUtil.system7();
        int x = leftPos;
        int y = topPos;
        extractWindow(g);
        GuiUtil.textField(g, searchFieldX, y + TerminalLayout.SEARCH_Y, searchFieldW, TerminalLayout.SEARCH_H);
        clearSearch.visible = !search.getValue().isEmpty();
        if (s7 && search.getValue().isEmpty() && !search.isFocused()) {
            g.text(font, Component.translatable("gui.ironvault.search").withStyle(ChatFormatting.ITALIC),
                    search.getX(), search.getY(), 0xFF808080, false);
        }

        // Item grid
        int gx = x + TerminalLayout.GRID_X;
        int gy = y + TerminalLayout.GRID_Y;
        int columns = layout.columns();
        int rows = layout.rows();
        GuiUtil.cellGrid(g, gx, gy, columns, rows);
        boolean working = menu.isClientConnected() && menu.isClientPowered();
        int hovered = gridIndexAt(mouseX, mouseY);
        if (working || !s7) {
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < columns; c++) {
                    int index = (r + scrollRow) * columns + c;
                    if (index >= view.size()) break;
                    ViewEntry v = view.get(index);
                    int ix = gx + c * 18;
                    int iy = gy + r * 18;
                    if (v.fluid() != null) {
                        FluidRender.icon(g, v.fluid(), ix, iy);
                        GuiUtil.smallCount(g, font, v.amount() == 0 ? I18nText.craft() : FluidRender.shortAmount(v.amount()), ix, iy);
                    } else if (v.chemical() != null) {
                        ChemicalRender.icon(g, v.chemical(), ix, iy);
                        GuiUtil.smallCount(g, font, v.amount() == 0 ? I18nText.craft() : FluidRender.shortAmount(v.amount()), ix, iy);
                    } else {
                        g.fakeItem(v.stack(), ix, iy);
                        g.itemDecorations(font, v.stack(), ix, iy, "");
                        GuiUtil.smallCount(g, font, v.amount() == 0 ? I18nText.craft() : GuiUtil.formatCount(v.amount()), ix, iy);
                    }
                    if (v.craftable()) g.fill(ix, iy, ix + 2, iy + 2, 0xFF3FD14A);
                    if (index == hovered) g.fill(ix, iy, ix + 16, iy + 16, 0x80FFFFFF);
                }
            }
        }
        extractGridMessage(g, gx, gy, columns, rows);

        int max = maxScroll();
        GuiUtil.scrollbar(g, x + layout.scrollX(), scrollTop(), TerminalLayout.SCROLL_W, scrollHeight(),
                max == 0 ? -1 : (float) scrollRow / max, heldArrow);

        if (layout.hasSection()) GuiUtil.sunken(g, x + layout.panelX(), y + layout.panelY(), layout.panelWidth(), layout.panelHeight());
        GuiUtil.slots(g, menu, x, y);
        extractSection(g, mouseX, mouseY);
    }

    /** "No network", "No power", "No storage", "Empty" or "No results", centred over the grid. */
    private void extractGridMessage(GuiGraphicsExtractor g, int gx, int gy, int columns, int rows) {
        int cx = gx + columns * 9 - 1;
        int cy = gy + rows * 9 - 1;
        boolean s7 = GuiUtil.system7();
        if (!menu.isClientConnected() || !menu.isClientPowered()) {
            boolean power = menu.isClientConnected();
            if (!s7) g.fill(gx, gy, gx + columns * 18 - 2, gy + rows * 18 - 2, 0xA0000000);
            Component msg = Component.translatable(power ? "gui.ironvault.no_power" : "gui.ironvault.no_network");
            GuiUtil.centeredText(g, font, msg, cx, cy - 14, GuiUtil.alert());
            Component hint = Component.translatable(power ? "gui.ironvault.no_power.hint" : "gui.ironvault.no_network.hint");
            GuiUtil.centeredWrapped(g, font, hint, cx, cy + 4, columns * 18 - 12, s7 ? 0xFF000000 : 0xFFE0E0E0);
        } else if (view.isEmpty() && !menu.hasClientStorage()) {
            // Nothing to show because there's nowhere to keep anything, not because the storage is empty
            if (!s7) g.fill(gx, gy, gx + columns * 18 - 2, gy + rows * 18 - 2, 0xA0000000);
            GuiUtil.centeredText(g, font, Component.translatable("gui.ironvault.no_storage"), cx, cy - 14, GuiUtil.alert());
            GuiUtil.centeredWrapped(g, font, Component.translatable(menu instanceof dev.ironvault.menu.PortableVaultMenu
                            ? "gui.ironvault.no_storage.portable_hint" : "gui.ironvault.no_storage.hint"), cx, cy + 4,
                    columns * 18 - 12, s7 ? 0xFF000000 : 0xFFE0E0E0);
        } else if (view.isEmpty()) {
            Component msg = !lastSearch.isBlank() ? Component.translatable("gui.ironvault.no_results")
                    : Component.translatable(menu instanceof dev.ironvault.menu.PortableVaultMenu ? "gui.ironvault.empty.portable" : "gui.ironvault.empty");
            if (!s7) {
                int mw = font.width(msg) / 2 + 4;
                g.fill(cx - mw, cy - 7, cx + mw, cy + 7, 0xC0303030);
            }
            GuiUtil.centeredText(g, font, msg, cx, cy - 4, s7 ? 0xFF000000 : 0xFFE0E0E0);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        g.text(font, storageLabel(), TerminalLayout.GRID_X - 1, TerminalLayout.SEARCH_Y + 2, GuiUtil.label(), false);
        Component section = sectionLabel();
        if (section != null && layout.hasSection()) {
            g.text(font, section, layout.panelX(), layout.panelY() - 10, GuiUtil.label(), false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        if (!menu.isClientConnected() || !menu.isClientPowered()) return;
        ViewEntry v = entryAt(mouseX, mouseY);
        if (v == null) return;
        if (v.fluid() != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(v.fluid().getHoverName());
            lines.add(Component.translatable("gui.ironvault.stored", FluidRender.longAmount(v.amount())).withStyle(ChatFormatting.GRAY));
            if (v.amount() > 0) lines.add(Component.translatable("gui.ironvault.fluid.fill").withStyle(ChatFormatting.GRAY));
            if (v.craftable()) lines.add(Component.translatable("gui.ironvault.craftable.click").withStyle(ChatFormatting.GREEN));
            g.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            return;
        }
        if (v.chemical() != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(v.chemical().name());
            lines.add(Component.translatable("gui.ironvault.stored", FluidRender.longAmount(v.amount())).withStyle(ChatFormatting.GRAY));
            if (v.amount() > 0 || !dev.ironvault.storage.Chemicals.available()) {
                lines.add(Component.translatable(dev.ironvault.storage.Chemicals.available() ? "gui.ironvault.chemical.fill" : "gui.ironvault.chemical.no_mekanism")
                        .withStyle(ChatFormatting.GRAY));
            }
            if (v.craftable()) lines.add(Component.translatable("gui.ironvault.craftable.click").withStyle(ChatFormatting.GREEN));
            // The mod's display name, as item tooltips and JEI show it ("Modern Mekanism"), not its id
            String ns = v.chemical().id().getNamespace();
            String modName = net.neoforged.fml.ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(ns);
            lines.add(Component.literal(modName).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
            g.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            return;
        }
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, v.stack()));
        lines.add(Component.translatable("gui.ironvault.stored", GuiUtil.fullCount(v.amount())).withStyle(ChatFormatting.GRAY));
        if (v.craftable()) {
            lines.add(Component.translatable(v.amount() == 0 ? "gui.ironvault.craftable.click" : "gui.ironvault.craftable.ctrl")
                    .withStyle(ChatFormatting.GREEN));
        }
        g.setTooltipForNextFrame(font, lines, v.stack().getTooltipImage(), v.stack(), mouseX, mouseY);
    }

    // ----------------------------------------------------------------- input

    protected void sendAction(ItemResource resource, int action) {
        ClientPacketDistributor.sendToServer(new GridActionPayload(menu.containerId, resource, action));
    }

    protected void sendFluidAction(FluidResource resource, int action) {
        ClientPacketDistributor.sendToServer(new FluidActionPayload(menu.containerId, resource, action));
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
            if (event.button() == 0) clickScrollbar(my);
            return true;
        }
        if (inGrid(mx, my) && menu.isClientConnected() && menu.isClientPowered()) {
            int button = event.button();
            if (button != 0 && button != 1) return true;
            ItemStack carried = menu.getCarried();
            ViewEntry v = entryAt(mx, my);
            if (!carried.isEmpty()) {
                // With a bucket or tank: left-click a fluid to fill it, right-click anywhere to empty it.
                // A Mekanism chemical tank the same way: left-click a chemical to fill it, right-click to empty it.
                if (button == 0 && v != null && v.chemical() != null && dev.ironvault.storage.Chemicals.isContainer(carried)) {
                    ClientPacketDistributor.sendToServer(new dev.ironvault.packet.ChemicalActionPayload(menu.containerId, v.chemical(),
                            dev.ironvault.packet.ChemicalActionPayload.FILL));
                } else if (button == 1 && !dev.ironvault.storage.Chemicals.contained(carried).isEmpty()) {
                    ClientPacketDistributor.sendToServer(new dev.ironvault.packet.ChemicalActionPayload(menu.containerId,
                            dev.ironvault.storage.ChemicalResource.EMPTY, dev.ironvault.packet.ChemicalActionPayload.EMPTY));
                } else if (button == 0 && v != null && v.fluid() != null && Fluids.isContainer(carried)) {
                    sendFluidAction(v.fluid(), FluidActionPayload.FILL);
                } else if (button == 1 && !Fluids.contained(carried).isEmpty()) {
                    sendFluidAction(FluidResource.EMPTY, FluidActionPayload.EMPTY);
                } else {
                    sendAction(ItemResource.EMPTY, button == 0 ? GridActionPayload.INSERT_CARRIED : GridActionPayload.INSERT_ONE);
                }
            } else if (v != null && (v.fluid() != null || v.chemical() != null)) {
                // With an empty hand a fluid or chemical can't be taken, so a click asks for more of it, if it's craftable
                if (v.craftable() && button == 0) minecraft.setScreen(new CraftAmountScreen(this, menu, v.fluid() != null ? v.fluid() : v.chemical()));
            } else if (v != null && v.item() != null) {
                if (v.craftable() && (v.amount() == 0 || event.hasControlDown())) {
                    minecraft.setScreen(new CraftAmountScreen(this, menu, v.item()));
                    return true;
                }
                int action = event.hasShiftDown() ? GridActionPayload.MOVE_TO_INVENTORY
                        : button == 0 ? GridActionPayload.PICKUP_STACK : GridActionPayload.PICKUP_HALF;
                sendAction(v.item(), action);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Arrow boxes scroll one row (repeating while held), the track pages, the thumb drags. */
    private void clickScrollbar(double my) {
        int w = TerminalLayout.SCROLL_W;
        int top = scrollTop();
        int bottom = top + scrollHeight();
        int max = maxScroll();
        if (my < top + w || my >= bottom - w) {
            heldArrow = my < top + w ? -1 : 1;
            heldTicks = 0;
            scrollRow = Mth.clamp(scrollRow + heldArrow, 0, max);
            return;
        }
        if (max == 0) return;
        int thumb = thumbY();
        if (my < thumb) {
            scrollRow = Math.max(0, scrollRow - layout.rows());
        } else if (my >= thumb + w) {
            scrollRow = Math.min(max, scrollRow + layout.rows());
        } else {
            draggingThumb = true;
            thumbGrab = (int) my - thumb;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingThumb) {
            int w = TerminalLayout.SCROLL_W;
            int min = GuiUtil.scrollThumbY(scrollTop(), w, scrollHeight(), 0);
            int maxY = GuiUtil.scrollThumbY(scrollTop(), w, scrollHeight(), 1);
            double rel = maxY == min ? 0 : (event.y() - thumbGrab - min) / (maxY - min);
            scrollRow = Mth.clamp((int) Math.round(rel * maxScroll()), 0, maxScroll());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingThumb = false;
        heldArrow = 0;
        return super.mouseReleased(event);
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
