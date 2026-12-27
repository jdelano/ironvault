package dev.ironvault.client;

import dev.ironvault.client.widget.Icons;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.PatternTree;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.packet.PatternTreePayload;
import dev.ironvault.packet.PatternTreeRequestPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * The pattern tree behind the Pattern Encoding Terminal's grid, to check before encoding it: one row per part, indented
 * under what needs it, ticked if it gets a new pattern. Raw materials, things only a furnace makes and things the
 * network can already craft are left unticked by the rules; a tick box changes that, and arrows pick another recipe.
 * Encode writes the ticked patterns into the player's inventory. The terminal stays open underneath; Back returns to it.
 */
public class PatternTreeScreen extends Screen {
    private static final int TOP = 18;
    private static final int ROW_H = 18;
    private static final int SCROLL_W = 12;
    private static final int INDENT = 8;
    private static final int MAX_INDENT = 6;
    /** Above the list: the title bar and the line about the root. */
    private static final int ABOVE = TOP + 24;
    /** Below the list: two status lines and the buttons. */
    private static final int BELOW = 4 + 40 + 30;
    private static final int MIN_ROWS = 4;

    private final Screen parent;
    private final PatternTerminalMenu menu;
    private final ListScroller scroller = new ListScroller(SCROLL_W, 50);
    /** The player's changes, by item: tick (1) or untick (2), and which recipe (-1: the rules'). */
    private final Map<ItemResource, int[]> choices = new LinkedHashMap<>();
    private @Nullable PatternTreePayload tree;
    private Button encodeButton;
    private int w;
    private int h;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int visibleRows;
    private int maxRows = 1;
    private int layoutRows = -1;

    static {
        PatternTreePayload.clientHandler = payload -> {
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof PatternTreeScreen screen) screen.onTree(payload);
        };
    }

    public PatternTreeScreen(Screen parent, PatternTerminalMenu menu) {
        super(Component.translatable("gui.ironvault.tree.title"));
        this.parent = parent;
        this.menu = menu;
        send(false);
    }

    private void send(boolean encode) {
        List<PatternTreeRequestPayload.Entry> list = new ArrayList<>();
        choices.forEach((item, c) -> list.add(new PatternTreeRequestPayload.Entry(item.toStack(1), c[0], c[1])));
        ClientPacketDistributor.sendToServer(new PatternTreeRequestPayload(menu.containerId, list, encode));
    }

    private void onTree(PatternTreePayload payload) {
        if (payload.containerId() != menu.containerId) return;
        if (payload.done()) {
            onClose();
            return;
        }
        tree = payload;
        if (minecraft != null && Math.min(Math.max(MIN_ROWS, rows().size()), maxRows) != layoutRows) rebuildWidgets();
        if (encodeButton != null) updateButton();
    }

    private List<PatternTreePayload.Row> rows() {
        return tree == null ? List.of() : tree.rows();
    }

    private int left() {
        return (width - w) / 2;
    }

    private int top() {
        return (height - h) / 2;
    }

    @Override
    protected void init() {
        w = Math.min(320, width - 16);
        maxRows = Math.max(1, (Math.min(300, height - 16) - ABOVE - BELOW - 2) / ROW_H);
        visibleRows = Math.min(maxRows, Math.max(MIN_ROWS, rows().size()));
        layoutRows = visibleRows;
        listH = visibleRows * ROW_H + 2;
        h = ABOVE + listH + BELOW;
        listX = left() + 8;
        listY = top() + ABOVE;
        listW = w - 16 - SCROLL_W - 2;
        scroller.resize(listH);
        scroller.place(listX + listW + 2, listY);
        int by = top() + h - 26;
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(left() + w / 2 - 78, by, 74, 18).build());
        encodeButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.tree.encode", 0), b -> send(true))
                .bounds(left() + w / 2 + 4, by, 74, 18).build());
        // Encode and upload, as in the terminal: the switch is the terminal's
        addRenderableWidget(new dev.ironvault.client.widget.IconButton(left() + 8, by + 2, 14, 14, () -> dev.ironvault.client.widget.Icons.UPLOAD,
                null, menu::upload, () -> Component.translatable(menu.upload() ? "gui.ironvault.pattern.upload.on" : "gui.ironvault.pattern.upload.off")
                .append("\n").append(Component.translatable("gui.ironvault.tree.upload.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY)),
                b -> {
                    if (minecraft != null && menu.clickMenuButton(minecraft.player, PatternTerminalMenu.BUTTON_UPLOAD)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PatternTerminalMenu.BUTTON_UPLOAD);
                    }
                    send(false);
                }));
        updateButton();
    }

    private void updateButton() {
        int needed = tree == null ? 0 : tree.blanksNeeded();
        encodeButton.setMessage(Component.translatable("gui.ironvault.tree.encode", needed));
        encodeButton.active = tree != null && needed > 0 && tree.blanksHave() >= needed;
    }

    // ------------------------------------------------------------------ drawing

    private static String statusKey(int status) {
        return "gui.ironvault.tree.status." + PatternTree.Status.values()[Math.clamp(status, 0, PatternTree.Status.values().length - 1)]
                .name().toLowerCase(java.util.Locale.ROOT);
    }

    private static PatternTree.Status status(PatternTreePayload.Row row) {
        return PatternTree.Status.values()[Math.clamp(row.status(), 0, PatternTree.Status.values().length - 1)];
    }

    private static String[] kindIcon(int kind) {
        return switch (kind) {
            case PatternTreePayload.PROCESSING -> Icons.MODE_PROCESSING;
            case PatternTreePayload.STONECUTTING -> Icons.MODE_STONECUTTING;
            case PatternTreePayload.SMITHING -> Icons.MODE_SMITHING;
            default -> Icons.MODE_CRAFTING;
        };
    }

    private int indent(PatternTreePayload.Row row) {
        return Math.min(row.depth(), MAX_INDENT) * INDENT;
    }

    /** The tick box's left edge, for a row. */
    private int boxX(PatternTreePayload.Row row) {
        return listX + 3 + indent(row);
    }

    /** Where the recipe arrows sit: "<", then the count, then ">" at the right of the row. */
    private int arrowsRight() {
        return listX + listW - 4;
    }

    private static final int ARROW_W = 7;
    private static final int COUNT_W = 26;

    private int prevArrowX() {
        return arrowsRight() - ARROW_W * 2 - COUNT_W;
    }

    private int nextArrowX() {
        return arrowsRight() - ARROW_W;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        boolean s7 = GuiUtil.system7();
        int text = s7 ? 0xFF000000 : 0xFFFFFFFF;
        int dim = 0xFF808080;
        int green = s7 ? 0xFF107010 : 0xFF55FF55;
        int red = s7 ? 0xFFB01010 : 0xFFFF5555;
        GuiUtil.window(g, font, x, y, w, h, title, false, mouseX, mouseY);
        List<PatternTreePayload.Row> rows = rows();
        Component head = tree == null ? Component.translatable("gui.ironvault.tree.calculating")
                : rows.isEmpty() ? Component.translatable("gui.ironvault.tree.empty")
                : Component.translatable(tree.blanksNeeded() == 1 ? "gui.ironvault.tree.heading.one" : "gui.ironvault.tree.heading",
                        rows.getFirst().item().getHoverName(), tree.blanksNeeded());
        GuiUtil.fittedText(g, font, head, x + 8, y + TOP + 6, w - 16, GuiUtil.label());

        GuiUtil.well(g, listX, listY, listW, listH);
        scroller.setRows(rows.size(), visibleRows);
        scroller.draw(g);
        int line = s7 ? 0xFFE0E0E0 : 0xFF3A3A3A;
        PatternTreePayload.@Nullable Row hovered = null;
        for (int r = 0; r < visibleRows; r++) {
            int index = scroller.offset() + r;
            if (index >= rows.size()) break;
            PatternTreePayload.Row row = rows.get(index);
            PatternTree.Status status = status(row);
            int ry = listY + 1 + r * ROW_H;
            if (r > 0) g.fill(listX + 1, ry - 1, listX + listW - 1, ry, line);
            int bx = boxX(row);
            // Tree lines: a short tick to the left of every row below the top one
            if (row.depth() > 0) g.fill(bx - 5, ry + 8, bx - 1, ry + 9, dim);
            GuiUtil.checkbox(g, bx, ry + 4, 9, status == PatternTree.Status.ENCODE, status.toggleable(row.recipes()));
            g.item(row.item(), bx + 12, ry + 1);
            boolean encodes = status == PatternTree.Status.ENCODE;
            int nameX = bx + 31;
            // Right side: the recipe arrows (when there's a choice), the kind of pattern, and why a row has no new pattern
            int right = arrowsRight();
            if (row.recipes() > 1 && row.status() != PatternTree.Status.HAS_PATTERN.ordinal()) {
                String count = (row.recipe() + 1) + "/" + row.recipes();
                g.text(font, "<", prevArrowX() + 1, ry + 5, onArrow(mouseX, mouseY, ry, true) ? green : text, false);
                g.text(font, count, prevArrowX() + ARROW_W + (COUNT_W - font.width(count)) / 2, ry + 5, dim, false);
                g.text(font, ">", nextArrowX() + 1, ry + 5, onArrow(mouseX, mouseY, ry, false) ? green : text, false);
                right = prevArrowX() - 3;
            }
            if (encodes || status == PatternTree.Status.RAW || status == PatternTree.Status.FURNACE || status == PatternTree.Status.EXCLUDED) {
                GuiUtil.icon(g, kindIcon(row.kind()), right - 10, ry + 4, 9, 9, encodes ? text : dim);
                right -= 13;
            }
            if (!encodes) {
                Component why = Component.translatable(statusKey(row.status()));
                int ww = Math.min(font.width(why), 90);
                GuiUtil.fittedText(g, font, why, right - ww, ry + 5, ww, status == PatternTree.Status.LOOP ? red : dim);
                right -= ww + 4;
            }
            GuiUtil.fittedText(g, font, row.item().getHoverName(), nameX, ry + 5, Math.max(10, right - nameX), encodes ? text : dim);
            if (mouseX >= listX && mouseX < listX + listW && mouseY >= ry && mouseY < ry + ROW_H - 1) hovered = row;
        }
        if (tree != null && rows.isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.tree.empty"), listX + listW / 2, listY + listH / 2, listW - 8, GuiUtil.hint());
        }

        // How many Blank Patterns it takes, and whether the list goes on past what's shown
        if (tree != null && !rows.isEmpty()) {
            int sy = listY + listH + 4;
            boolean enough = tree.blanksHave() >= tree.blanksNeeded();
            Component blanks = tree.blanksNeeded() == 0 ? Component.translatable("gui.ironvault.tree.nothing")
                    : Component.translatable(enough ? "gui.ironvault.tree.blanks" : "gui.ironvault.tree.blanks_short", tree.blanksNeeded(), tree.blanksHave());
            GuiUtil.fittedText(g, font, blanks, x + 8, sy, w - 16, enough ? GuiUtil.hint() : red);
            // Where they go: the inventory, or with upload on, Autocrafters and providers (and the inventory for what
            // doesn't fit, with how many slots are short)
            int shortBy = tree.craftingShort() + tree.processingShort();
            int footY = sy + 10;
            if (!tree.upload()) {
                GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.tree.into_inventory"), x + 8, footY, w - 16, GuiUtil.hint());
            } else if (shortBy == 0) {
                GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.tree.upload_all"), x + 8, footY, w - 16, GuiUtil.hint());
            } else {
                GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.tree.upload_short", tree.uploadFits(), tree.uploadFits() + shortBy), x + 8, footY, w - 16, red);
                footY += 10;
                Component why = tree.craftingShort() > 0 && tree.processingShort() > 0
                        ? Component.translatable("gui.ironvault.tree.short_both", tree.craftingShort(), tree.processingShort())
                        : tree.craftingShort() > 0 ? Component.translatable("gui.ironvault.tree.short_crafting", tree.craftingShort())
                        : Component.translatable("gui.ironvault.tree.short_furnace", tree.processingShort());
                GuiUtil.fittedText(g, font, why, x + 8, footY, w - 16, red);
            }
            if (tree.truncated()) GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.tree.truncated"), x + 8, footY + 10, w - 16, red);
        }
        if (hovered != null) tooltip(g, hovered, mouseX, mouseY);
    }

    private void tooltip(GuiGraphicsExtractor g, PatternTreePayload.Row row, int mouseX, int mouseY) {
        PatternTree.Status status = status(row);
        List<Component> lines = new ArrayList<>();
        lines.add(row.item().getHoverName());
        lines.add(Component.translatable(statusKey(row.status())).withStyle(status == PatternTree.Status.ENCODE ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        lines.add(Component.translatable(statusKey(row.status()) + ".tooltip").withStyle(ChatFormatting.GRAY));
        if (!row.inputs().isEmpty()) {
            Component kind = Component.translatable("gui.ironvault.tree.kind." + row.kind());
            lines.add(row.recipes() > 1 ? Component.translatable("gui.ironvault.tree.recipe", kind, row.recipe() + 1, row.recipes()).withStyle(ChatFormatting.AQUA)
                    : kind.copy().withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("gui.ironvault.tree.takes").withStyle(ChatFormatting.GRAY));
            for (var in : row.inputs()) {
                lines.add(Component.literal("  " + in.getCount() + "x ").append(in.getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        if (row.stored() > 0) lines.add(Component.translatable("gui.ironvault.tree.stored", GuiUtil.formatCount(row.stored())).withStyle(ChatFormatting.GRAY));
        if (status.toggleable(row.recipes())) lines.add(Component.translatable("gui.ironvault.tree.toggle_hint").withStyle(ChatFormatting.DARK_GRAY));
        if (row.recipes() > 1 && status != PatternTree.Status.HAS_PATTERN) {
            lines.add(Component.translatable("gui.ironvault.tree.recipe_hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        List<FormattedCharSequence> split = new ArrayList<>();
        for (Component c : lines) split.addAll(font.split(c, 220));
        g.setTooltipForNextFrame(font, split, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ input

    private boolean onArrow(double mx, double my, int ry, boolean prev) {
        int ax = prev ? prevArrowX() : nextArrowX();
        return mx >= ax - 1 && mx < ax + ARROW_W && my >= ry && my < ry + ROW_H - 1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (GuiUtil.onCloseBox(event.x(), event.y(), left(), top())) {
                onClose();
                return true;
            }
            if (scroller.clicked(event.x(), event.y())) return true;
            List<PatternTreePayload.Row> rows = rows();
            for (int r = 0; r < visibleRows; r++) {
                int index = scroller.offset() + r;
                if (index >= rows.size()) break;
                PatternTreePayload.Row row = rows.get(index);
                int ry = listY + 1 + r * ROW_H;
                if (event.y() < ry || event.y() >= ry + ROW_H - 1) continue;
                PatternTree.Status status = status(row);
                ItemResource item = ItemResource.of(row.item());
                int[] c = choices.computeIfAbsent(item, k -> new int[]{0, -1});
                int bx = boxX(row);
                if (event.x() >= bx - 2 && event.x() < bx + 30 && status.toggleable(row.recipes())) {
                    c[0] = status == PatternTree.Status.ENCODE ? 2 : 1;
                    send(false);
                    return true;
                }
                if (row.recipes() > 1 && status != PatternTree.Status.HAS_PATTERN && (onArrow(event.x(), event.y(), ry, true) || onArrow(event.x(), event.y(), ry, false))) {
                    int step = onArrow(event.x(), event.y(), ry, true) ? -1 : 1;
                    c[1] = Math.floorMod(row.recipe() + step, row.recipes());
                    send(false);
                    return true;
                }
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

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Back to the terminal. */
    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
