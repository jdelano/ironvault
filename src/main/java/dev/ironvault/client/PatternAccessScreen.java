package dev.ironvault.client;

import dev.ironvault.menu.PatternAccessMenu;
import dev.ironvault.menu.PatternHolder;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.ironvault.menu.PatternAccessMenu.*;

/**
 * The Pattern Access Terminal: every pattern holder on the network (icon, name, its pattern slots: one grid of rows
 * for an Advanced Autocrafter), as many as fit, above the player's inventory.
 */
public class PatternAccessScreen extends IronvaultScreen<PatternAccessMenu> {
    private static final int SCROLL_W = 12;

    /** Layout: the list's height, how far right the list and inventory sit, and the inventory's top. */
    private int listH = VISIBLE_ROWS * ROW_H - SEARCH_H;
    private int dx;
    private int inventoryY = INVENTORY_Y;
    private final ListScroller scroller = new ListScroller(SCROLL_W, VISIBLE_ROWS * ROW_H - SEARCH_H);
    private int shown = -1;
    /** The search, kept for the session (as the terminals keep theirs). */
    private static String lastSearch = "";
    private net.minecraft.client.gui.components.EditBox search;
    private dev.ironvault.storage.SearchQuery query = dev.ironvault.storage.SearchQuery.parse("");
    /** Which holders the search kept, to notice when the patterns arriving from the server change that. */
    private java.util.BitSet kept = new java.util.BitSet();

    public PatternAccessScreen(PatternAccessMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        if (menu.universalTab() != null) {
            // Same window as the Universal Terminal's other tabs: the inventory where theirs is, the rows above it
            var layout = GridScreen.universalLayout(width, height, menu.wireless());
            imageWidth = layout.width();
            imageHeight = layout.height();
            dx = layout.sectionX() - SLOTS_X;
            inventoryY = layout.invY();
            listH = inventoryY - 19 - LIST_Y;
            menu.applyLayout(listH, dx, inventoryY);
            shown = -1;
        }
        inventoryLabelX = SLOTS_X + dx;
        inventoryLabelY = inventoryY - 11;
        super.init();
        addTerminalTabs();
        scroller.resize(listH);
        scroller.place(leftPos + SCROLL_X + dx, topPos + LIST_Y);
        // The search box over the list: a pattern's output or ingredients (name, @mod, #tag), or the machine's name
        search = new net.minecraft.client.gui.components.EditBox(font, leftPos + LIST_X + dx + 1, topPos + LIST_Y - SEARCH_H + 1,
                SCROLL_X + SCROLL_W - LIST_X - 4, 9, Component.translatable("gui.ironvault.access.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setTextColor(GuiUtil.fieldText());
        search.setTextShadow(!GuiUtil.system7());
        if (!GuiUtil.system7()) {
            search.setHint(Component.translatable("gui.ironvault.access.search").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        search.setValue(lastSearch);
        search.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.ironvault.access.search.tooltip")));
        search.setTooltipDelay(java.time.Duration.ofMillis(700));
        search.setResponder(text -> {
            lastSearch = text;
            query = dev.ironvault.storage.SearchQuery.parse(text);
            applySearch(true);
        });
        addRenderableWidget(search);
        query = dev.ironvault.storage.SearchQuery.parse(lastSearch);
        applySearch(true);
    }

    /** Keeps the machines the search matches (all of them with no search) and fits the scroll bar to what's left. */
    private void applySearch(boolean force) {
        java.util.BitSet keep = new java.util.BitSet();
        List<PatternHolder> holders = menu.holders();
        int start = 0;
        while (start < holders.size()) {
            // A machine is its first holder and the rows that continue it
            int end = start + 1;
            while (end < holders.size() && holders.get(end).continued()) end++;
            boolean match = query.isEmpty() || query.matches(holders.get(start).name().getString(), "", java.util.stream.Stream::empty);
            for (int h = start; h < end && !match; h++) {
                for (int i = 0; i < PatternHolder.SLOTS && !match; i++) match = patternMatches(holders.get(h).patterns().getItem(i));
            }
            if (match) keep.set(start, end);
            start = end;
        }
        if (!force && keep.equals(kept)) return;
        kept = keep;
        menu.filter(kept::get);
        // The scroll bar reaches the first row from which the rest all fit
        scroller.setRows(menu.shownCount(), menu.shownCount() - menu.lastFirst());
        shown = -1;
        syncRows();
    }

    /** Whether a pattern makes or uses something the search names. */
    private boolean patternMatches(net.minecraft.world.item.ItemStack stack) {
        if (query.isEmpty()) return true;
        var data = dev.ironvault.crafting.PatternItem.data(stack);
        if (data == null) return false;
        java.util.Set<net.neoforged.neoforge.transfer.resource.Resource> all = new java.util.LinkedHashSet<>(data.results().keySet());
        all.addAll(data.ingredients().keySet());
        for (var r : all) {
            if (r.isEmpty()) continue;
            String id = dev.ironvault.crafting.Resources.id(r);
            String mod = id.indexOf(':') > 0 ? id.substring(0, id.indexOf(':')) : "minecraft";
            java.util.function.Supplier<java.util.stream.Stream<net.minecraft.resources.Identifier>> tags =
                    r instanceof net.neoforged.neoforge.transfer.item.ItemResource item ? () -> item.typeHolder().tags().map(net.minecraft.tags.TagKey::location)
                    : r instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid ? () -> fluid.typeHolder().tags().map(net.minecraft.tags.TagKey::location)
                    : java.util.stream.Stream::empty;
            if (query.matches(dev.ironvault.crafting.Resources.name(r).getString(), mod, tags)) return true;
        }
        return false;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // Patterns come from the server after the window opens and change as they're moved: keep the search's list current
        if (!query.isEmpty()) applySearch(false);
    }

    /** Moves the slots to match the scroll position. */
    private void syncRows() {
        if (shown != scroller.offset()) {
            shown = scroller.offset();
            menu.showRows(shown);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        syncRows();
        extractWindow(g);
        GuiUtil.textField(g, leftPos + LIST_X + dx - 2, topPos + LIST_Y - SEARCH_H - 1, SCROLL_X + SCROLL_W - LIST_X + 2, 12);
        if (GuiUtil.system7() && search.getValue().isEmpty() && !search.isFocused()) {
            g.text(font, Component.translatable("gui.ironvault.access.search").withStyle(ChatFormatting.ITALIC), search.getX(), search.getY(), 0xFF808080, false);
        }
        int x = leftPos + LIST_X + dx - 2;
        int y = topPos + LIST_Y - 2;
        GuiUtil.well(g, x, y, SCROLL_X - LIST_X, listH + 2);
        scroller.draw(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        List<PatternHolder> holders = menu.holders();
        if (holders.isEmpty() || menu.shownCount() == 0) {
            GuiUtil.centeredWrapped(g, font, Component.translatable(holders.isEmpty() ? "gui.ironvault.access.none" : "gui.ironvault.access.no_match"),
                    x + (SCROLL_X - LIST_X) / 2, y + listH / 2, SCROLL_X - LIST_X - 8, GuiUtil.hint());
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int text = GuiUtil.system7() ? 0xFF000000 : 0xFFE0E0E0;
        int first = scroller.offset();
        int[] tops = menu.rowTops(first);
        for (int index = first; index < menu.shownCount() && tops[index] >= 0; index++) {
            // A machine's name and icon go on its first row (or the top row, when its first is scrolled away)
            if (!menu.hasName(index, first)) continue;
            PatternHolder holder = menu.shown(index);
            int ry = LIST_Y + tops[index];
            g.item(holder.icon(), LIST_X + dx, ry + ROW_SLOT_Y);
            GuiUtil.fittedText(g, font, holder.name(), SLOTS_X + dx, ry + 1, PatternHolder.SLOTS * 18, text);
        }
    }

    /**
     * A pattern draws as what it makes (with how many, if more than one), so you can see at a glance which
     * pattern makes what. Its tooltip is still the pattern's.
     */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, net.minecraft.world.inventory.Slot slot,
                                      @org.jspecify.annotations.Nullable String itemCount) {
        if (!(slot instanceof PatternSlot) || !GuiUtil.patternAsOutput(g, font, stack, slot.x, slot.y)) super.renderSlotContents(g, stack, slot, itemCount);
        // With a search, the machine's other patterns fade
        if (slot instanceof PatternSlot && !stack.isEmpty() && !query.isEmpty() && !patternMatches(stack)) {
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, GuiUtil.system7() ? 0xB0DDDDDD : 0xB08B8B8B);
        }
    }

    /** The holder whose icon or name is under the mouse, or -1. */
    private int holderAt(double mx, double my) {
        double x = mx - leftPos - dx;
        double y = my - topPos - LIST_Y;
        if (y < 0 || y >= listH) return -1;
        int first = scroller.offset();
        int[] tops = menu.rowTops(first);
        for (int index = first; index < menu.shownCount() && tops[index] >= 0; index++) {
            if (!menu.hasName(index, first)) continue;
            double inRow = y - tops[index];
            boolean onIcon = x >= LIST_X && x < LIST_X + 16 && inRow >= ROW_SLOT_Y && inRow < ROW_SLOT_Y + 16;
            boolean onName = x >= SLOTS_X && x < SLOTS_X + PatternHolder.SLOTS * 18 && inRow >= 0 && inRow < ROW_SLOT_Y - 1;
            if (onIcon || onName) return index;
        }
        return -1;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        int index = holderAt(mouseX, mouseY);
        if (index < 0) return;
        PatternHolder holder = menu.shown(index);
        BlockPos pos = holder.pos();
        g.setTooltipForNextFrame(font, List.<net.minecraft.util.FormattedCharSequence>of(
                holder.name().getVisualOrderText(),
                Component.translatable("gui.ironvault.access.at", pos.getX(), pos.getY(), pos.getZ())
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText(),
                Component.translatable(holder.processing() ? "gui.ironvault.access.processing" : "gui.ironvault.access.crafting")
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText(),
                Component.translatable("gui.ironvault.access.locate").withStyle(ChatFormatting.YELLOW).getVisualOrderText()), mouseX, mouseY, null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && scroller.clicked(event.x(), event.y())) {
            syncRows();
            return true;
        }
        int index = event.button() == 0 && menu.getCarried().isEmpty() ? holderAt(event.x(), event.y()) : -1;
        if (index >= 0) {
            locate(menu.shown(index));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Outlines the machine in the world, says where it is, and closes the window so it can be seen. */
    private void locate(PatternHolder holder) {
        var player = minecraft.player;
        if (player == null) return;
        BlockPos pos = holder.pos();
        // A provider's row is named after its machine; what gets outlined is the provider itself
        Component own = holder.icon().getHoverName();
        Component what = holder.processing() && !own.getString().equals(holder.name().getString())
                ? Component.translatable("gui.ironvault.access.provider_by", own, holder.name()) : holder.name();
        if (!holder.dimension().equals(player.level().dimension())) {
            player.sendSystemMessage(Component.translatable("message.ironvault.access.elsewhere", what, pos.getX(), pos.getY(), pos.getZ(),
                    holder.dimension().identifier().toString()));
            return;
        }
        BlockHighlight.show(holder.dimension(), pos, what.getString());
        int distance = (int) Math.round(Math.sqrt(player.blockPosition().distSqr(pos)));
        player.sendSystemMessage(Component.translatable("message.ironvault.access.located", what, pos.getX(), pos.getY(), pos.getZ(),
                distance, BlockHighlight.SECONDS));
        player.closeContainer();
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        // While typing a search, keys go to the box (the inventory key types its letter instead of closing the window)
        if (search != null && search.isFocused() && !event.isEscape()) {
            search.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (scroller.dragged(event.y())) {
            syncRows();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        scroller.released();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseY < topPos + inventoryY - 12 && scroller.scrolled(scrollY)) {
            syncRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
