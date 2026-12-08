package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.packet.MenuTextPayload;
import dev.ironvault.security.NetworkLockMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * A Network Lock: its owner, the players they trust with their roles (user or admin), and for the owner a field to
 * trust someone else (as a user), a button per player to switch their role, and one to remove them.
 */
public class NetworkLockScreen extends IronvaultScreen<NetworkLockMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 190;
    private static final int LIST_X = 8;
    /** The summary under the owner's name: up to this many lines, from HINT_Y down. */
    private static final int HINT_Y = 32;
    private static final int HINT_LINES = 4;
    private static final int LIST_Y = 88;
    private static final int ROW_H = 12;
    private static final int ROWS = 6;
    private static final int SCROLL_W = 12;
    private static final int LIST_W = WIDTH - 16 - SCROLL_W - 2;
    private static final int LIST_H = ROWS * ROW_H + 2;
    private static final int REMOVE = 10;
    private static final int ROLE_W = 34;
    private static final int FIELD_Y = 168;
    private static final int FIELD_W = WIDTH - 16 - 18;

    private final ListScroller scroller = new ListScroller(SCROLL_W, LIST_H);
    private @Nullable EditBox field;

    public NetworkLockScreen(NetworkLockMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        scroller.place(leftPos + LIST_X + LIST_W + 2, topPos + LIST_Y);
        if (!menu.canEdit()) return;
        field = new dev.ironvault.client.widget.FlatEditBox(font, leftPos + LIST_X + 3, topPos + FIELD_Y + 2, FIELD_W - 5, 10, Component.translatable("gui.ironvault.lock.add"));
        field.setBordered(false);
        field.setTextColor(GuiUtil.fieldText());
        field.setMaxLength(16);
        field.setHint(Component.translatable("gui.ironvault.lock.add.hint").withStyle(ChatFormatting.GRAY));
        addRenderableWidget(field);
        addRenderableWidget(IconButton.of(leftPos + LIST_X + FIELD_W + 3, topPos + FIELD_Y, Icons.PLUS,
                () -> Component.translatable("gui.ironvault.lock.add.tooltip"), b -> add()));
    }

    private void add() {
        if (field == null || field.getValue().isBlank()) return;
        ClientPacketDistributor.sendToServer(new MenuTextPayload(menu.containerId, NetworkLockMenu.FIELD_ADD, field.getValue().trim()));
        field.setValue("");
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        GuiUtil.well(g, x, y, LIST_W, LIST_H);
        List<NetworkLockMenu.Entry> names = menu.trusted();
        scroller.setRows(names.size(), ROWS);
        scroller.draw(g);
        if (field != null) GuiUtil.textField(g, x, topPos + FIELD_Y, FIELD_W, 13);
        if (names.isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.lock.nobody"), x + LIST_W / 2, y + LIST_H / 2, LIST_W - 8, GuiUtil.hint());
            return;
        }
        int text = GuiUtil.system7() ? 0xFF000000 : 0xFFFFFFFF;
        for (int r = 0; r < ROWS; r++) {
            int index = scroller.offset() + r;
            if (index >= names.size()) break;
            int ry = y + 2 + r * ROW_H;
            NetworkLockMenu.Entry entry = names.get(index);
            GuiUtil.fittedText(g, font, Component.literal(entry.name()), x + 4, ry + 1, LIST_W - 8 - REMOVE - ROLE_W - 6, text);
            Component role = roleLabel(entry);
            int rx = roleX();
            if (!menu.canEdit()) {
                GuiUtil.centeredText(g, font, role, rx + ROLE_W / 2, ry + 1, GuiUtil.hint());
                continue;
            }
            boolean onRole = mouseX >= rx && mouseX < rx + ROLE_W && mouseY >= ry && mouseY < ry + REMOVE;
            int roleColor = GuiUtil.toolFace(g, rx, ry, ROLE_W, REMOVE, true, onRole, onRole && Minecraft.getInstance().mouseHandler.isLeftPressed(), entry.admin());
            GuiUtil.centeredText(g, font, role, rx + ROLE_W / 2, ry + 1, roleColor);
            int cx = x + LIST_W - REMOVE - 3;
            boolean hovered = mouseX >= cx && mouseX < cx + REMOVE && mouseY >= ry && mouseY < ry + REMOVE;
            boolean pressed = hovered && Minecraft.getInstance().mouseHandler.isLeftPressed();
            int color = GuiUtil.toolFace(g, cx, ry, REMOVE, REMOVE, true, hovered, pressed, false);
            GuiUtil.icon(g, Icons.CLEAR, cx, ry, REMOVE, REMOVE, color);
        }
    }

    private static Component roleLabel(NetworkLockMenu.Entry entry) {
        return Component.translatable(entry.admin() ? "gui.ironvault.lock.role.admin" : "gui.ironvault.lock.role.user");
    }

    /** Where a row's role button starts (screen x), just left of its remove button. */
    private int roleX() {
        return leftPos + LIST_X + LIST_W - REMOVE - 3 - 2 - ROLE_W;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // No inventory: the owner, then the summary under it (top down, so the lines never run into each other)
        Component owner = menu.owner().isEmpty() ? Component.translatable("gui.ironvault.lock.no_owner")
                : Component.translatable("gui.ironvault.lock.owner", menu.owner());
        GuiUtil.centeredText(g, font, owner, imageWidth / 2, 20, GuiUtil.label());
        Component what = !menu.enabled() ? Component.translatable("gui.ironvault.lock.disabled")
                : menu.owner().isEmpty() ? Component.translatable("gui.ironvault.lock.no_owner.hint")
                : Component.translatable("gui.ironvault.lock.hint", menu.owner());
        var lines = font.split(what, imageWidth - 16);
        for (int i = 0; i < Math.min(HINT_LINES, lines.size()); i++) {
            var line = lines.get(i);
            g.text(font, line, (imageWidth - font.width(line)) / 2, HINT_Y + i * (font.lineHeight + 1), GuiUtil.hint(), false);
        }
        g.text(font, Component.translatable("gui.ironvault.lock.trusted"), LIST_X, LIST_Y - 10, GuiUtil.label(), false);
        if (!menu.canEdit() && !menu.owner().isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.lock.not_yours"), imageWidth / 2, FIELD_Y + 8, imageWidth - 16,
                    GuiUtil.hint());
        }
    }

    private int rowAt(double mx, double my) {
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y + 2;
        if (mx < x || mx >= x + LIST_W || my < y || my >= y + ROWS * ROW_H) return -1;
        int index = scroller.offset() + (int) ((my - y) / ROW_H);
        return index < menu.trusted().size() ? index : -1;
    }

    private boolean onRole(double mx, double my, int index) {
        int r = index - scroller.offset();
        int cx = roleX();
        int cy = topPos + LIST_Y + 2 + r * ROW_H;
        return mx >= cx && mx < cx + ROLE_W && my >= cy && my < cy + REMOVE;
    }

    private boolean onRemove(double mx, double my, int index) {
        int r = index - scroller.offset();
        int cx = leftPos + LIST_X + LIST_W - REMOVE - 3;
        int cy = topPos + LIST_Y + 2 + r * ROW_H;
        return mx >= cx && mx < cx + REMOVE && my >= cy && my < cy + REMOVE;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        int index = rowAt(mouseX, mouseY);
        if (index >= 0 && menu.canEdit() && onRemove(mouseX, mouseY, index)) {
            g.setTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.lock.remove", menu.trusted().get(index).name())),
                    java.util.Optional.empty(), mouseX, mouseY);
        } else if (index >= 0 && onRole(mouseX, mouseY, index)) {
            NetworkLockMenu.Entry entry = menu.trusted().get(index);
            String key = "gui.ironvault.lock.role." + (entry.admin() ? "admin" : "user") + ".tooltip";
            List<net.minecraft.util.FormattedCharSequence> lines = new java.util.ArrayList<>(font.split(Component.translatable(key), 200));
            if (menu.canEdit()) {
                lines.addAll(font.split(Component.translatable(entry.admin() ? "gui.ironvault.lock.role.make_user" : "gui.ironvault.lock.role.make_admin")
                        .withStyle(ChatFormatting.GRAY), 200));
            }
            g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (scroller.clicked(event.x(), event.y())) return true;
            int index = rowAt(event.x(), event.y());
            if (index >= 0 && menu.canEdit() && onRemove(event.x(), event.y(), index)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
                menu.trusted().remove(index);
                return true;
            }
            if (index >= 0 && menu.canEdit() && onRole(event.x(), event.y(), index)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, NetworkLockMenu.ROLE_BUTTONS + index);
                NetworkLockMenu.Entry entry = menu.trusted().get(index);
                menu.trusted().set(index, new NetworkLockMenu.Entry(entry.name(), !entry.admin()));
                return true;
            }
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        if (field != null) field.setFocused(field.isMouseOver(event.x(), event.y()));
        return handled;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (field != null && field.isFocused()) {
            if (event.key() == 257 || event.key() == 335) { // Enter, keypad Enter
                add();
                return true;
            }
            if (event.key() == 256) return super.keyPressed(event); // Escape
            field.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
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
