package dev.ironvault.client;

import java.util.List;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.WirelessCardsMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/** A wireless terminal's card slots on their own (sneak-use it in the air), with the range they give and the magnet's mode. */
public class WirelessCardsScreen extends IronvaultScreen<WirelessCardsMenu> {
    private @Nullable IconButton magnetButton;

    public WirelessCardsScreen(WirelessCardsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WirelessCardsMenu.WIDTH, WirelessCardsMenu.INVENTORY_Y + 82);
    }

    @Override
    protected void init() {
        super.init();
        // Under the cards in the upgrade panel, as in the terminal's own window
        magnetButton = addRenderableWidget(IconButton.tool(leftPos + dev.ironvault.menu.UpgradePanel.slotX(imageWidth) - 1,
                topPos + dev.ironvault.menu.UpgradePanel.controlsY(WirelessTerminalItem.SLOTS), this::magnetIcon, () -> menu.magnetMode() != WirelessCards.MAGNET_OFF,
                this::magnetTooltip, b -> {
                    if (menu.clickMenuButton(minecraft.player, GridMenu.BUTTON_MAGNET)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GridMenu.BUTTON_MAGNET);
                    }
                }));
        magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
        autoStockButton = addRenderableWidget(IconButton.tool(leftPos + dev.ironvault.menu.UpgradePanel.slotX(imageWidth) - 1,
                topPos + dev.ironvault.menu.UpgradePanel.controlsY(WirelessTerminalItem.SLOTS), () -> Icons.AUTO_STOCK, () -> false,
                () -> Component.translatable("gui.ironvault.auto_stock.open").append("\n")
                        .append(Component.translatable("gui.ironvault.auto_stock.open.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> {
                    if (menu.clickMenuButton(minecraft.player, GridMenu.BUTTON_AUTO_STOCK)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GridMenu.BUTTON_AUTO_STOCK);
                    }
                }));
        placeAutoStockButton();
    }

    private @Nullable IconButton autoStockButton;

    /** The Auto-stock button: under the magnet's, or in its place without a Magnet Card. */
    private void placeAutoStockButton() {
        if (autoStockButton == null) return;
        autoStockButton.visible = menu.hasCard(UpgradeItem.Type.AUTO_STOCK);
        autoStockButton.setY(topPos + dev.ironvault.menu.UpgradePanel.controlsY(WirelessTerminalItem.SLOTS)
                + (menu.hasCard(UpgradeItem.Type.MAGNET) ? 20 : 0));
    }

    @Override
    protected int upgradePanelExtra() {
        return (menu.hasCard(UpgradeItem.Type.MAGNET) ? 20 : 0) + (menu.hasCard(UpgradeItem.Type.AUTO_STOCK) ? 20 : 0);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (magnetButton != null) magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
        placeAutoStockButton();
    }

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

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int bonus = WirelessTerminalItem.bonusRange(menu.cards());
        Component text = bonus < 0 ? Component.translatable("gui.ironvault.wireless_cards.unlimited")
                : bonus == 0 ? Component.translatable("gui.ironvault.wireless_cards.antenna")
                : Component.translatable("gui.ironvault.wireless_cards.range", bonus);
        // Both lines wrap inside the window's border. Between the cards and the Inventory label there's room for three
        // lines, so a long translation shortens the hint (ending it with "...", the whole of it on hover) before the range
        List<String> range = lines(text);
        List<String> hints = lines(hint());
        int rangeLines = Math.min(range.size(), TEXT_LINES);
        int hintLines = Math.max(0, Math.min(hints.size(), TEXT_LINES - rangeLines));
        hintCut = hintLines < hints.size();
        if (hintCut && hintLines > 0) hints.set(hintLines - 1, shortened(hints.get(hintLines - 1)));
        int y = TEXT_TOP + (TEXT_LINES - rangeLines - hintLines) * LINE_H / 2;
        for (int i = 0; i < rangeLines; i++, y += LINE_H) centred(g, range.get(i), y, GuiUtil.label());
        for (int i = 0; i < hintLines; i++, y += LINE_H) centred(g, hints.get(i), y, GuiUtil.hint());
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (hintCut && menu.getCarried().isEmpty() && isHovering(TEXT_MARGIN, TEXT_TOP, imageWidth - 2 * TEXT_MARGIN, TEXT_LINES * LINE_H, mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(hint(), 180), mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
    }

    private static Component hint() {
        return Component.translatable("gui.ironvault.wireless_cards.hint");
    }

    /** A text's lines, wrapped to fit inside the window's border. */
    private List<String> lines(Component text) {
        List<String> lines = new java.util.ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(text, TEXT_W, Style.EMPTY)) lines.add(line.getString());
        return lines;
    }

    /** The last line shown of a hint that goes on: cut so that "..." fits after it. */
    private String shortened(String line) {
        String s = line.stripTrailing();
        while (!s.isEmpty() && font.width(s + "...") > TEXT_W) s = s.substring(0, s.length() - 1).stripTrailing();
        return s + "...";
    }

    private void centred(GuiGraphicsExtractor g, String line, int y, int color) {
        g.text(font, line, (imageWidth - font.width(line)) / 2, y, color, false);
    }

    /** Whether the hint didn't fit, so hovering the text shows it whole. */
    private boolean hintCut;

    /** The text area under the cards: three lines, clear of the cards above and the Inventory label below. */
    private static final int TEXT_TOP = 22;
    private static final int TEXT_LINES = 5;
    private static final int LINE_H = 9;
    private static final int TEXT_MARGIN = 8;
    private static final int TEXT_W = 176 - 2 * TEXT_MARGIN;
}
