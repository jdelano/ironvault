package dev.ironvault.client;

import dev.ironvault.client.widget.Icons;
import dev.ironvault.setup.ModItems;
import dev.ironvault.wireless.WirelessClientBlockEntity.Status;
import dev.ironvault.wireless.WirelessClientItem;
import dev.ironvault.wireless.WirelessHubBlockEntity;
import dev.ironvault.wireless.WirelessHubMenu;
import dev.ironvault.wireless.WirelessHubMenu.Entry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** A Wireless Hub: upgrade slots, its range and places, and the clients linked to it. */
public class WirelessHubScreen extends IronvaultScreen<WirelessHubMenu> {
    private static final int LIST_X = 8;
    private static final int LIST_Y = 74;
    private static final int ROW_H = 20;
    private static final int ROWS = 3;
    private static final int SCROLL_W = 12;
    private static final int LIST_W = WirelessHubMenu.WIDTH - 16 - SCROLL_W - 2;
    private static final int LIST_H = ROWS * ROW_H + 1;
    private static final int UNLINK = 12;
    private static final int OK = 0xFF3FA34D;
    private static final int WARN = 0xFFC08000;
    private static final int BAD = 0xFFC03020;

    private final ListScroller scroller = new ListScroller(SCROLL_W, LIST_H);

    public WirelessHubScreen(WirelessHubMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WirelessHubMenu.WIDTH, WirelessHubMenu.INVENTORY_Y + 82);
        inventoryLabelX = WirelessHubMenu.INVENTORY_X;
    }

    @Override
    protected void init() {
        super.init();
        scroller.place(leftPos + LIST_X + LIST_W + 2, topPos + LIST_Y);
    }

    private List<Entry> entries() {
        return menu.entries();
    }

    /** The link's state as the hub sees it, worked out here so new upgrades show at once. */
    private Component status(int index, Entry entry) {
        int capacity = WirelessHubBlockEntity.capacity(menu.upgrades());
        if (index >= capacity) return Component.translatable("gui.ironvault.wireless_hub.waiting");
        if (!entry.loaded()) return Component.translatable("gui.ironvault.wireless_hub.not_loaded");
        if (menu.advanced() && entry.advanced()) return Component.translatable(Status.CONNECTED.key());
        if (!entry.pos().dimension().equals(menu.hubPos().dimension())) return Component.translatable("gui.ironvault.wireless_hub.needs_advanced");
        double r = WirelessHubBlockEntity.range(menu.upgrades());
        if (entry.pos().pos().distSqr(menu.hubPos().pos()) > r * r) return Component.translatable(Status.OUT_OF_RANGE.key());
        return Component.translatable(Status.CONNECTED.key());
    }

    /** Where a client is: its distance in the hub's own dimension, or the dimension's name. */
    private Component place(Entry entry) {
        var pos = entry.pos().pos();
        if (!entry.pos().dimension().equals(menu.hubPos().dimension())) return WirelessClientItem.where(entry.pos());
        int distance = (int) Math.round(Math.sqrt(pos.distSqr(menu.hubPos().pos())));
        return Component.translatable("gui.ironvault.wireless_hub.near", pos.getX(), pos.getY(), pos.getZ(), distance);
    }

    private int statusColor(int index, Entry entry) {
        Component s = status(index, entry);
        String key = s.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
        if (key.equals(Status.CONNECTED.key())) return OK;
        if (key.startsWith("gui.") && !key.endsWith("needs_advanced")) return WARN;
        return BAD;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y;
        GuiUtil.well(g, x, y, LIST_W, LIST_H);
        List<Entry> entries = entries();
        scroller.setRows(entries.size(), ROWS);
        scroller.draw(g);
        if (entries.isEmpty()) {
            GuiUtil.centeredWrapped(g, font, Component.translatable("gui.ironvault.wireless_hub.none"), x + LIST_W / 2, y + LIST_H / 2, LIST_W - 8,
                    GuiUtil.hint());
            return;
        }
        int line = GuiUtil.system7() ? 0xFFC0C0C0 : 0xFF3A3A3A;
        int text = GuiUtil.system7() ? 0xFF000000 : 0xFFFFFFFF;
        for (int r = 0; r < ROWS; r++) {
            int index = scroller.offset() + r;
            if (index >= entries.size()) break;
            Entry entry = entries.get(index);
            int ry = y + 1 + r * ROW_H;
            if (r > 0) g.fill(x + 1, ry - 1, x + LIST_W - 1, ry, line);
            g.item(new ItemStack(entry.advanced() ? ModItems.ADVANCED_WIRELESS_CLIENT.get() : ModItems.WIRELESS_CLIENT.get()), x + 3, ry + 1);
            int textW = LIST_W - 24 - UNLINK - 6;
            GuiUtil.fittedText(g, font, place(entry), x + 22, ry + 1, textW, text);
            GuiUtil.fittedText(g, font, status(index, entry), x + 22, ry + 10, textW, statusColor(index, entry));
            int cx = x + LIST_W - UNLINK - 3;
            int cy = ry + 3;
            boolean hovered = mouseX >= cx && mouseX < cx + UNLINK && mouseY >= cy && mouseY < cy + UNLINK;
            boolean pressed = hovered && Minecraft.getInstance().mouseHandler.isLeftPressed();
            int color = GuiUtil.toolFace(g, cx, cy, UNLINK, UNLINK, true, hovered, pressed, false);
            GuiUtil.icon(g, Icons.CLEAR, cx, cy, UNLINK, UNLINK, color);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int range = WirelessHubBlockEntity.range(menu.upgrades());
        Component reach = menu.advanced() ? Component.translatable("gui.ironvault.wireless_hub.range_advanced", range)
                : Component.translatable("gui.ironvault.wireless_hub.range", range);
        GuiUtil.centeredText(g, font, reach, imageWidth / 2, 43, GuiUtil.label());
        int capacity = WirelessHubBlockEntity.capacity(menu.upgrades());
        long connected = 0;
        for (int i = 0; i < entries().size(); i++) if (statusColor(i, entries().get(i)) == OK) connected++;
        Component places = Component.translatable("gui.ironvault.wireless_hub.clients", connected, Math.min(entries().size(), capacity), capacity);
        GuiUtil.centeredText(g, font, places, imageWidth / 2, 53, GuiUtil.hint());
        // Basic hubs never cross dimensions; Advanced Hubs keep their network's chunks loaded.
        Component extra = !menu.advanced() ? Component.translatable("gui.ironvault.wireless_hub.same_dimension")
                : menu.chunks() > 0 ? dev.ironvault.wireless.WirelessChunkLoader.describe(menu.chunks())
                : Component.translatable("gui.ironvault.wireless_hub.no_chunks");
        GuiUtil.centeredText(g, font, extra, imageWidth / 2, 63, GuiUtil.hint());
    }

    private int rowAt(double mx, double my) {
        int x = leftPos + LIST_X;
        int y = topPos + LIST_Y + 1;
        if (mx < x || mx >= x + LIST_W || my < y || my >= y + ROWS * ROW_H) return -1;
        int index = scroller.offset() + (int) ((my - y) / ROW_H);
        return index < entries().size() ? index : -1;
    }

    private boolean onUnlink(double mx, double my, int index) {
        int r = index - scroller.offset();
        int cx = leftPos + LIST_X + LIST_W - UNLINK - 3;
        int cy = topPos + LIST_Y + 1 + r * ROW_H + 3;
        return mx >= cx && mx < cx + UNLINK && my >= cy && my < cy + UNLINK;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null && hoveredSlot.index < dev.ironvault.item.UpgradeItem.SLOTS && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            g.setTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.wireless_hub.upgrades"),
                    Component.translatable("gui.ironvault.wireless_hub.upgrades.tooltip").withStyle(ChatFormatting.GRAY)),
                    java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
        int index = rowAt(mouseX, mouseY);
        if (index < 0) return;
        Entry entry = entries().get(index);
        List<Component> lines = onUnlink(mouseX, mouseY, index)
                ? List.of(Component.translatable("gui.ironvault.wireless_hub.unlink"),
                Component.translatable("gui.ironvault.wireless_hub.unlink.tooltip").withStyle(ChatFormatting.GRAY))
                : new java.util.ArrayList<>(List.of(Component.translatable(entry.advanced() ? "block.ironvault.advanced_wireless_client" : "block.ironvault.wireless_client"),
                WirelessClientItem.where(entry.pos()).copy().withStyle(ChatFormatting.GRAY),
                status(index, entry).copy().withStyle(ChatFormatting.GRAY)));
        if (!onUnlink(mouseX, mouseY, index) && entry.chunks() > 0) {
            lines.add(dev.ironvault.wireless.WirelessChunkLoader.describe(entry.chunks()).copy().withStyle(ChatFormatting.GRAY));
        }
        g.setTooltipForNextFrame(font, lines, java.util.Optional.empty(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (scroller.clicked(event.x(), event.y())) return true;
            int index = rowAt(event.x(), event.y());
            if (index >= 0 && onUnlink(event.x(), event.y(), index)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
                menu.entries().remove(index);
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
