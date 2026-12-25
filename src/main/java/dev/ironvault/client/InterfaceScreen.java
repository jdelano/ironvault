package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.Resources;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.iface.InterfaceMenu;
import dev.ironvault.packet.InterfaceEditPayload;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.TagFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import static dev.ironvault.iface.InterfaceLogic.COLUMNS;
import static dev.ironvault.iface.InterfaceLogic.MAX_ENTRIES;
import static dev.ironvault.iface.InterfaceMenu.*;

/**
 * An Interface: a row of entries, each showing what it keeps ready for the blocks next to it and how much it holds now.
 * The Advanced Interface adds rows (Stack Upgrades), the chosen entry's amounts on the right, and the filter on what
 * can be put in under the entries.
 */
public class InterfaceScreen extends IronvaultScreen<InterfaceMenu> {
    private static final int ADVANCED_H = 240;
    private static final int EDITOR_X = 180;
    private static final int EDITOR_W = ADVANCED_W - 8 - EDITOR_X;
    /** The mode button under the entry's name, then a row for each field the mode uses. */
    private static final int MODE_Y = 34;
    private static final int[] FIELD_Y = {62, 88, 114};
    private static final String[] FIELD_KEYS = {"keep", "min", "limit"};
    /** Where the entry's amounts read out, under its fields. */
    private static final int HELD_Y = 132;
    private static final int FILTER_Y = 112;
    private static final int TAGS_Y = 133;
    /** The Advanced Interface's status of its cards, bottom right. */
    private static final int STATUS_Y = 166;
    /** Where the filter row (the Accepts button, then the Exact box and its label) ends: the grid's right edge. */
    private static final int FILTER_END = 7 + COLUMNS * 18 + 1;
    private static final int TYPING_PAUSE = 8;
    private static final int SELECTED = 0xFF2A5DB0;

    private final EditBox[] fields = new EditBox[3];
    private final FieldSet textFields;
    private @Nullable Button acceptButton;
    private @Nullable Button modeButton;
    /** The Exact box's x: its label ends at FILTER_END, so it never runs into the divider, however long it is. */
    private int exactX;
    private int selected;
    private int editIn = -1;
    private int hold;
    private boolean loading;
    private int shownEntry = -1;
    private @Nullable PriorityControl priority;

    public InterfaceScreen(InterfaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.advanced() ? ADVANCED_W : BASIC_W,
                menu.advanced() ? ADVANCED_H : BASIC_INVENTORY_Y + 82);
        textFields = new FieldSet(menu.containerId);
    }

    @Override
    protected void init() {
        super.init();
        priority = new PriorityControl(leftPos, topPos, imageWidth, menu.advanced() ? InterfaceLogic.UPGRADE_SLOTS + 1 : 1, menu::hasEnergyCard,
                menu::priority, delta -> pressPriority(switch (delta) {
                    case 1 -> InterfaceMenu.BUTTON_PRIORITY_UP;
                    case -1 -> InterfaceMenu.BUTTON_PRIORITY_DOWN;
                    case 10 -> InterfaceMenu.BUTTON_PRIORITY_UP_10;
                    default -> InterfaceMenu.BUTTON_PRIORITY_DOWN_10;
                }), this::addRenderableWidget);
        if (!menu.advanced()) return;
        for (int i = 0; i < fields.length; i++) {
            EditBox box = new dev.ironvault.client.widget.FlatEditBox(font, leftPos + EDITOR_X + 3, topPos + FIELD_Y[i] + 2, EDITOR_W - 5, 10,
                    Component.translatable("gui.ironvault.interface." + FIELD_KEYS[i] + ".keep"));
            box.setBordered(false);
            box.setTextColor(GuiUtil.fieldText());
            box.setTextShadow(!GuiUtil.system7());
            box.setMaxLength(9);
            box.setFilter(s -> s.isEmpty() || s.matches("\\d+"));
            box.setResponder(s -> {
                if (!loading) editIn = TYPING_PAUSE;
            });
            fields[i] = addRenderableWidget(box);
        }
        modeButton = addRenderableWidget(ThemedButton.builder(Component.empty(), b -> pressButton(InterfaceMenu.BUTTON_MODE + selected))
                .bounds(leftPos + EDITOR_X, topPos + MODE_Y, EDITOR_W, 14).build());
        exactX = FILTER_END - 11 - font.width(Component.translatable("gui.ironvault.interface.exact"));
        acceptButton = addRenderableWidget(ThemedButton.builder(acceptLabel(), b -> pressButton(BUTTON_ACCEPT))
                .bounds(leftPos + 7, topPos + FILTER_Y, exactX - 4 - 7, 16).build());
        EditBox tags = addRenderableWidget(textFields.add(font, leftPos + 7, topPos + TAGS_Y, COLUMNS * 18 + 1, FIELD_TAGS,
                menu.tags(), TagFilter.MAX_LENGTH, s -> true, Component.translatable("gui.ironvault.tags")));
        tags.setHint(Component.translatable("gui.ironvault.tags.hint").withStyle(ChatFormatting.GRAY));
        tags.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.interface.tags.tooltip")));
        shownEntry = -1;
    }

    private Component acceptLabel() {
        return Component.translatable("gui.ironvault.interface.accept." + menu.accept().name().toLowerCase(Locale.ROOT));
    }

    private void pressButton(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    // ------------------------------------------------------------------ editing (Advanced Interface)

    private boolean hasTarget(int entry) {
        return entry >= 0 && entry < menu.unlockedEntries() && !menu.target(entry).isEmpty();
    }

    private boolean isFluid(int entry) {
        return GhostFluid.isFluid(menu.target(entry));
    }

    private void pressPriority(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected int upgradePanelExtra() {
        return menu.hasEnergyCard() ? PriorityControl.HEIGHT : 0;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (priority != null) priority.tick();
        if (!menu.advanced()) return;
        textFields.tick();
        if (acceptButton != null) {
            acceptButton.setMessage(acceptLabel());
            acceptButton.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.interface.accept."
                    + menu.accept().name().toLowerCase(Locale.ROOT) + ".tooltip")));
        }
        if (selected >= menu.unlockedEntries()) select(0);
        boolean editable = hasTarget(selected);
        InterfaceLogic.Mode mode = menu.entry(selected).modeValue();
        for (int i = 0; i < fields.length; i++) {
            int row = row(mode, i);
            fields[i].visible = editable && row >= 0;
            fields[i].setEditable(editable && row >= 0);
            if (row >= 0) fields[i].setY(topPos + FIELD_Y[row] + 2);
        }
        if (modeButton != null) {
            modeButton.visible = editable;
            modeButton.setMessage(Component.translatable("gui.ironvault.interface.mode." + modeKey(mode)));
            modeButton.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.interface.mode." + modeKey(mode) + ".tooltip")
                    .append("\n").append(Component.translatable("gui.ironvault.interface.mode.click").withStyle(ChatFormatting.DARK_GRAY))));
        }
        if (editIn > 0 && --editIn == 0) sendEdit();
        if (hold > 0) hold--;
        InterfaceMenu.EntryView entry = menu.entry(selected);
        int[] values = {entry.keep(), entry.min(), entry.limit()};
        boolean reload = shownEntry != selected;
        loading = true;
        for (int i = 0; i < fields.length; i++) {
            String text = Integer.toString(values[i]);
            if ((reload || !fields[i].isFocused() && editIn < 0 && hold == 0) && !fields[i].getValue().equals(text)) fields[i].setValue(text);
        }
        loading = false;
        if (reload) {
            shownEntry = selected;
            editIn = -1;
        }
    }

    private static String modeKey(InterfaceLogic.Mode mode) {
        return mode.name().toLowerCase(Locale.ROOT);
    }

    /** The fields each mode uses, in order (keep, min, limit): Push has no use for a limit, Pull none for a minimum. */
    private static int row(InterfaceLogic.Mode mode, int field) {
        return switch (mode) {
            case KEEP -> field;
            case PUSH -> field == 2 ? -1 : field;
            case PULL -> field == 1 ? -1 : field == 2 ? 1 : 0;
        };
    }

    /** "Keep ready (max)", "Keep in machine"...: a field's label in the entry's mode. */
    private Component fieldLabel(InterfaceLogic.Mode mode, int field, boolean fluid) {
        Component label = Component.translatable("gui.ironvault.interface." + FIELD_KEYS[field] + "." + modeKey(mode));
        return fluid ? label.copy().append(" (mB)") : label;
    }

    /** "Holding 12 of 64" for an entry kept ready; what the attached blocks hold for one that pushes or pulls. */
    private Component heldText(int entry, InterfaceMenu.EntryView view) {
        return view.modeValue() == InterfaceLogic.Mode.KEEP
                ? Component.translatable("gui.ironvault.interface.held", amount(entry, view.held()), amount(entry, view.keep()))
                : Component.translatable("gui.ironvault.interface.in_machine", amount(entry, view.held()));
    }

    private void select(int entry) {
        if (entry == selected) return;
        if (editIn > 0) sendEdit();
        hold = 0;
        selected = entry;
        for (EditBox box : fields) box.setFocused(false);
        setFocused(null);
    }

    private void sendEdit() {
        editIn = -1;
        hold = 20;
        if (!hasTarget(selected)) return;
        InterfaceMenu.EntryView entry = menu.entry(selected);
        int[] values = {entry.keep(), entry.min(), entry.limit()};
        for (int i = 0; i < fields.length; i++) {
            String text = fields[i].getValue();
            if (text.isEmpty()) continue;
            try {
                values[i] = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                values[i] = Integer.MAX_VALUE;
            }
        }
        ClientPacketDistributor.sendToServer(new InterfaceEditPayload(menu.containerId, selected, values[0], values[1], values[2]));
    }

    @Override
    public void removed() {
        if (editIn > 0) sendEdit();
        textFields.flush();
        super.removed();
    }

    private boolean typingAmount() {
        for (EditBox box : fields) if (box != null && box.isFocused()) return true;
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (textFields.keyPressed(event, this)) return true;
        if (typingAmount() && !event.isEscape()) {
            if (event.key() == 257 || event.key() == 335 || event.key() == 258) { // Enter, keypad Enter, Tab
                if (editIn > 0) sendEdit();
                int at = -1;
                for (int i = 0; i < fields.length; i++) if (fields[i].isFocused()) at = i;
                for (EditBox box : fields) box.setFocused(false);
                if (event.key() == 258 && at >= 0) {
                    EditBox next = fields[(at + 1) % fields.length];
                    setFocused(next);
                    next.setFocused(true);
                } else {
                    setFocused(null);
                }
                return true;
            }
            for (EditBox box : fields) if (box.isFocused()) box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private boolean onExactBox(double mx, double my) {
        return menu.advanced() && isHovering(exactX, FILTER_Y + 3, 11 + font.width(Component.translatable("gui.ironvault.interface.exact")), 11, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!menu.advanced()) return super.mouseClicked(event, doubleClick);
        textFields.mouseClicked(event);
        if (event.button() == 0 && onExactBox(event.x(), event.y())) {
            pressButton(BUTTON_EXACT);
            return true;
        }
        int entry = entryAt(event.x(), event.y());
        if (entry >= 0) select(entry);
        boolean onField = false;
        for (EditBox f : fields) if (f.visible && f.isMouseOver(event.x(), event.y())) onField = true;
        if (!onField) {
            if (editIn > 0) sendEdit();
            for (EditBox f : fields) f.setFocused(false);
        }
        return super.mouseClicked(event, doubleClick);
    }

    private int entryAt(double mx, double my) {
        for (int i = 0; i < menu.unlockedEntries(); i++) {
            Slot s = menu.slots.get(i);
            if (isHovering(s.x, s.y, 16, 16, mx, my)) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ drawing

    /** An amount of an entry's item ("1,234") or fluid ("1.5 B"). */
    private String amount(int entry, long n) {
        return isFluid(entry) ? Resources.fluidAmount(n) : String.format("%,d", n);
    }

    /** Entries draw their item (or fluid) with how much they hold ready; faded while they hold none. */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, ItemStack stack, Slot slot, @Nullable String itemCount) {
        if (slot.index >= MAX_ENTRIES) {
            super.renderSlotContents(g, stack, slot, itemCount);
            return;
        }
        super.renderSlotContents(g, stack, slot, null);
        // An entry that pushes or pulls gets a badge over its item, and shows what the machines hold, not faded
        InterfaceLogic.Mode mode = menu.advanced() && !stack.isEmpty() ? menu.entry(slot.index).modeValue() : InterfaceLogic.Mode.KEEP;
        if (mode != InterfaceLogic.Mode.KEEP) {
            modeBadge(g, slot.x + 9, slot.y, mode == InterfaceLogic.Mode.PUSH);
            return;
        }
        int held = menu.entry(slot.index).held();
        if (held <= 0) {
            // An entry with nothing ready shows its item faded; an empty entry stays a plain cell
            if (!stack.isEmpty()) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, GuiUtil.system7() ? 0x88DDDDDD : 0x888B8B8B);
            return;
        }
        String text = GhostFluid.isFluid(stack)
                ? (held >= 1000 ? GuiUtil.formatCount(held / 1000) + "B" : held + "mB")
                : GuiUtil.formatCount(held);
        GuiUtil.smallCount(g, font, text, slot.x, slot.y);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        if (!menu.advanced()) return;
        int dividerColor = GuiUtil.system7() ? 0xFF888888 : 0xFF8B8B8B;
        g.fill(leftPos + EDITOR_X - 5, topPos + 18, leftPos + EDITOR_X - 4, topPos + ADVANCED_INVENTORY_Y - 6, dividerColor);
        // Every row as one grid, flat like the inventory; rows a Stack Upgrade hasn't opened are striped over
        GuiUtil.cellGrid(g, leftPos + GRID_X, topPos + ADVANCED_GRID_Y, COLUMNS, InterfaceLogic.MAX_ROWS);
        extractLockedRows(g);
        if (selected < menu.unlockedEntries()) {
            Slot s = menu.slots.get(selected);
            int x = leftPos + s.x;
            int y = topPos + s.y;
            g.outline(x - 1, y - 1, 18, 18, SELECTED);
            g.outline(x, y, 16, 16, SELECTED);
        }
        if (hasTarget(selected)) {
            InterfaceLogic.Mode mode = menu.entry(selected).modeValue();
            for (int i = 0; i < FIELD_KEYS.length; i++) {
                int row = row(mode, i);
                if (row >= 0) GuiUtil.textField(g, leftPos + EDITOR_X, topPos + FIELD_Y[row], EDITOR_W, 13);
            }
        }
        textFields.drawFrames(g);
        GuiUtil.checkbox(g, leftPos + exactX, topPos + FILTER_Y + 4, 9, menu.exact(), true);
    }

    /** A 7x7 badge: an orange arrow pointing out (push) or a blue one pointing in (pull). */
    private static void modeBadge(GuiGraphicsExtractor g, int x, int y, boolean push) {
        int color = push ? 0xFFFFA733 : 0xFF5AAEFF;
        g.fill(x, y, x + 7, y + 7, 0xFF1E1E1E);
        for (int r = 0; r < 5; r++) {
            int w = r <= 2 ? r + 1 : 5 - r; // a triangle, three wide at its middle row
            if (push) g.fill(x + 2, y + 1 + r, x + 2 + w, y + 2 + r, color);
            else g.fill(x + 5 - w, y + 1 + r, x + 5, y + 2 + r, color);
        }
    }

    /** Rows a Stack Upgrade hasn't opened: striped, with any entry left in them faded. */
    private void extractLockedRows(GuiGraphicsExtractor g) {
        boolean s7 = GuiUtil.system7();
        int shade = s7 ? 0xA0DDDDDD : 0xA08B8B8B;
        int stripe = s7 ? 0x40000000 : 0x40373737;
        for (int i = menu.unlockedEntries(); i < MAX_ENTRIES; i++) {
            Slot s = menu.slots.get(i);
            int x = leftPos + s.x;
            int y = topPos + s.y;
            ItemStack target = menu.target(i);
            if (!target.isEmpty()) {
                var fluid = GhostFluid.resource(target);
                if (fluid.isEmpty()) g.item(target, x, y);
                else FluidRender.icon(g, fluid, x, y);
            }
            g.fill(x, y, x + 16, y + 16, shade);
            for (int r = 1; r < 16; r += 2) g.fill(x, y + r, x + 16, y + r + 1, stripe);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (!menu.advanced()) {
            super.extractLabels(g, mouseX, mouseY);
            GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.interface.stock"), 8, 19, imageWidth - 16, GuiUtil.label());
            // Up to three lines under the entries (the window is tall enough for them); anything longer is cut short
            var lines = font.split(Component.translatable("gui.ironvault.interface.basic_hint"), imageWidth - 16);
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                g.text(font, lines.get(i), 8, BASIC_GRID_Y + 21 + i * (font.lineHeight + 1), GuiUtil.hint(), false);
            }
            if (priority != null) priority.extractLabel(g, font);
            return;
        }
        g.text(font, Component.translatable("gui.ironvault.interface.exact"), exactX + 11, FILTER_Y + 5, GuiUtil.label(), false);
        int x = EDITOR_X;
        if (!hasTarget(selected)) {
            int y = 20;
            Component hint = Component.translatable(selected < menu.unlockedEntries() ? "gui.ironvault.interface.empty" : "gui.ironvault.interface.locked");
            for (var line : font.split(hint, EDITOR_W)) {
                g.text(font, line, x, y, GuiUtil.hint(), false);
                y += font.lineHeight + 1;
            }
        } else {
            ItemStack target = menu.target(selected);
            InterfaceMenu.EntryView entry = menu.entry(selected);
            var fluid = GhostFluid.resource(target);
            if (fluid.isEmpty()) g.item(target, x, 18);
            else FluidRender.icon(g, fluid, x, 18);
            GuiUtil.fittedText(g, font, target.getHoverName(), x + 20, 22, EDITOR_W - 20, GuiUtil.label());
            InterfaceLogic.Mode mode = entry.modeValue();
            for (int i = 0; i < FIELD_KEYS.length; i++) {
                int row = row(mode, i);
                if (row >= 0) GuiUtil.fittedText(g, font, fieldLabel(mode, i, isFluid(selected)), x, FIELD_Y[row] - 10, EDITOR_W, GuiUtil.label());
            }
            GuiUtil.fittedText(g, font, heldText(selected, entry), x, HELD_Y, EDITOR_W, GuiUtil.label());
            GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.interface.stored", amount(selected, entry.stored())),
                    x, HELD_Y + 11, EDITOR_W, GuiUtil.hint());
        }
        // What the cards in the upgrade panel do, under the entry's amounts
        int sx = EDITOR_X;
        int sw = EDITOR_W;
        g.text(font, Component.translatable("gui.ironvault.interface.upgrades"), sx, STATUS_Y, GuiUtil.label(), false);
        GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.requester.rows", menu.unlockedRows(), InterfaceLogic.MAX_ROWS),
                sx, STATUS_Y + 13, sw, GuiUtil.hint());
        GuiUtil.fittedText(g, font, Component.translatable(menu.hasAutocraftingCard() ? "gui.ironvault.interface.crafts.on" : "gui.ironvault.interface.crafts.off"),
                sx, STATUS_Y + 24, sw, GuiUtil.hint());
        GuiUtil.fittedText(g, font, menu.hasEnergyCard() ? Component.translatable("gui.ironvault.energy.on", menu.priority())
                : Component.translatable("gui.ironvault.energy.off"), sx, STATUS_Y + 35, sw, GuiUtil.hint());
        if (priority != null) priority.extractLabel(g, font);
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        if (onExactBox(mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.interface.exact.tooltip"), 200), mouseX, mouseY);
            return;
        }
        if (priority != null && priority.hovered(leftPos, topPos, mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(priority.tooltip(), 200), mouseX, mouseY);
            return;
        }
        if (menu.advanced() && hasTarget(selected)) {
            InterfaceLogic.Mode mode = menu.entry(selected).modeValue();
            for (int i = 0; i < FIELD_KEYS.length; i++) {
                int row = row(mode, i);
                if (row >= 0 && isHovering(EDITOR_X, FIELD_Y[row] - 10, EDITOR_W, 23, mouseX, mouseY) && !fields[i].isFocused()) {
                    g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.interface." + FIELD_KEYS[i] + "." + modeKey(mode) + ".tooltip"), 200),
                            mouseX, mouseY);
                    return;
                }
            }
        }
        Slot slot = hoveredSlot;
        if (slot == null || slot.hasItem()) return;
        if (slot.index < MAX_ENTRIES) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.interface.slot"),
                    Component.translatable("gui.ironvault.interface.slot.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot == null || hoveredSlot.index >= MAX_ENTRIES) return lines;
        int index = hoveredSlot.index;
        InterfaceMenu.EntryView entry = menu.entry(index);
        lines = new ArrayList<>(lines.subList(0, 1));
        InterfaceLogic.Mode mode = menu.advanced() ? entry.modeValue() : InterfaceLogic.Mode.KEEP;
        if (menu.advanced()) lines.add(Component.translatable("gui.ironvault.interface.mode." + modeKey(mode)).withStyle(ChatFormatting.YELLOW));
        lines.add(heldText(index, entry).copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.ironvault.interface.stored", amount(index, entry.stored())).withStyle(ChatFormatting.GRAY));
        if (entry.min() > 0 && row(mode, 1) >= 0) {
            lines.add(Component.translatable("gui.ironvault.interface.slot.min", amount(index, entry.min())).withStyle(ChatFormatting.GRAY));
        }
        if (entry.limit() > 0 && row(mode, 2) >= 0) {
            lines.add(Component.translatable("gui.ironvault.interface.slot.limit." + modeKey(mode), amount(index, entry.limit())).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.ironvault.requester.slot.clear").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
