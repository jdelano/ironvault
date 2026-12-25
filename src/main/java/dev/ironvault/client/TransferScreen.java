package dev.ironvault.client;

import dev.ironvault.bus.TransferPart;
import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.storage.TagFilter;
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

/**
 * Filter screen for the Importer and Exporter: allow or block mode, nine filter slots, a tag and mod filter, and
 * for the Exporter a keep amount and craft-if-missing. With a Redstone Card a button under the cards picks the
 * redstone mode.
 */
public class TransferScreen extends IronvaultScreen<TransferMenu> {
    /** Height the Redstone Card's mode button adds under the cards in the upgrade panel. */
    static final int REDSTONE_H = 20;
    private static final int STATUS_LINES = 2;

    private static String lineText(net.minecraft.util.FormattedCharSequence line) {
        StringBuilder sb = new StringBuilder();
        line.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }
    private static final int KEEP_X = 34;
    private static final int KEEP_W = 40;
    private static final int CRAFT_X = 78;

    private Button modeButton;
    private IconButton redstoneButton;
    private final FieldSet fields;

    public TransferScreen(TransferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, TransferMenu.inventoryY(menu.isImporter()) + 82);
        fields = new FieldSet(menu.containerId);
    }

    @Override
    protected void init() {
        super.init();
        modeButton = addRenderableWidget(ThemedButton.builder(modeLabel(), b -> pressButton(TransferMenu.BUTTON_TOGGLE_MODE))
                .bounds(leftPos + 7, topPos + 17, 110, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.ironvault.mode.tooltip"))).build());
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.clear_filter"), b -> pressButton(TransferMenu.BUTTON_CLEAR))
                .bounds(leftPos + imageWidth - 55, topPos + 17, 48, 16).build());
        redstoneButton = addRenderableWidget(IconButton.tool(leftPos + TransferMenu.UPGRADE_X - 1,
                topPos + dev.ironvault.menu.UpgradePanel.controlsY(dev.ironvault.item.UpgradeItem.SLOTS),
                this::redstoneIcon, () -> false, this::redstoneTooltip, b -> pressButton(TransferMenu.BUTTON_REDSTONE)));
        redstoneButton.visible = menu.hasRedstoneCard();
        EditBox tags = addRenderableWidget(fields.add(font, leftPos + 7, topPos + TransferMenu.TAGS_Y, imageWidth - 14, TransferMenu.FIELD_TAGS,
                menu.tags(), TagFilter.MAX_LENGTH, s -> true, Component.translatable("gui.ironvault.tags")));
        tags.setHint(Component.translatable("gui.ironvault.tags.hint").withStyle(ChatFormatting.GRAY));
        tags.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.tags.tooltip")));
        if (!menu.isImporter()) {
            EditBox keep = addRenderableWidget(fields.add(font, leftPos + KEEP_X, topPos + TransferMenu.EXPORT_Y, KEEP_W, TransferMenu.FIELD_KEEP,
                    menu.keep() > 0 ? Integer.toString(menu.keep()) : "", 6, s -> s.isEmpty() || s.matches("\\d+"),
                    Component.translatable("gui.ironvault.exporter.keep")));
            keep.setHint(Component.translatable("gui.ironvault.exporter.keep.any").withStyle(ChatFormatting.GRAY));
            keep.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.exporter.keep.tooltip")));
        }
    }

    private Component modeLabel() {
        return Component.translatable(menu.isWhitelist() ? "gui.ironvault.mode.whitelist" : "gui.ironvault.mode.blacklist");
    }

    private String[] redstoneIcon() {
        return switch (menu.redstone()) {
            case IGNORE -> Icons.REDSTONE_IGNORE;
            case HIGH -> Icons.REDSTONE_HIGH;
            case LOW -> Icons.REDSTONE_LOW;
            case PULSE -> Icons.REDSTONE_PULSE;
        };
    }

    private Component redstoneTooltip() {
        String mode = menu.redstone().name().toLowerCase(Locale.ROOT);
        return Component.translatable("gui.ironvault.redstone." + mode).append("\n")
                .append(Component.translatable("gui.ironvault.redstone." + mode + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private void pressButton(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        modeButton.setMessage(modeLabel());
        redstoneButton.visible = menu.hasRedstoneCard();
        fields.tick();
    }

    @Override
    public void removed() {
        fields.flush();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (fields.keyPressed(event, this)) return true;
        return super.keyPressed(event);
    }

    private boolean onCraftBox(double mx, double my) {
        return !menu.isImporter() && isHovering(CRAFT_X, TransferMenu.EXPORT_Y + 1, 12 + font.width(Component.translatable("gui.ironvault.exporter.craft")),
                11, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        fields.mouseClicked(event);
        if (event.button() == 0 && onCraftBox(event.x(), event.y())) {
            pressButton(TransferMenu.BUTTON_CRAFT);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected int upgradePanelExtra() {
        return menu.hasRedstoneCard() ? REDSTONE_H : 0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        fields.drawFrames(g);
        if (!menu.isImporter()) GuiUtil.checkbox(g, leftPos + CRAFT_X, topPos + TransferMenu.EXPORT_Y + 2, 9, menu.crafts(), true);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        if (!menu.isImporter()) {
            g.text(font, Component.translatable("gui.ironvault.exporter.keep"), 8, TransferMenu.EXPORT_Y + 3, GuiUtil.label(), false);
            g.text(font, Component.translatable("gui.ironvault.exporter.craft"), CRAFT_X + 13, TransferMenu.EXPORT_Y + 3, GuiUtil.label(), false);
        }
        int ty = menu.isImporter() ? TransferMenu.EXPORT_Y + 1 : TransferMenu.EXPORT_Y + 17;
        int status = menu.status();
        Component text;
        int color;
        if (status == TransferPart.STATUS_OK || status == TransferPart.STATUS_CRAFTING || status == TransferPart.STATUS_REDSTONE) {
            String key = status == TransferPart.STATUS_CRAFTING ? "gui.ironvault.exporter.crafting"
                    : status == TransferPart.STATUS_REDSTONE ? "gui.ironvault.status.redstone"
                    : menu.hasRedstoneCard() && menu.redstone() == TransferPart.Redstone.PULSE ? "gui.ironvault.status.pulse"
                    : "gui.ironvault.transfer.hint";
            text = Component.translatable(key);
            color = GuiUtil.hint();
        } else {
            text = Component.translatable(switch (status) {
                case TransferPart.STATUS_NO_INVENTORY -> "gui.ironvault.status.no_inventory";
                case TransferPart.STATUS_NO_NETWORK -> "gui.ironvault.status.no_network";
                default -> "gui.ironvault.status.no_power";
            });
            color = GuiUtil.alert();
        }
        // Up to two lines; anything longer is cut short, the whole of it on hover
        java.util.List<net.minecraft.util.FormattedCharSequence> lines = font.split(text, imageWidth - 16);
        boolean cut = lines.size() > STATUS_LINES;
        for (int i = 0; i < Math.min(STATUS_LINES, lines.size()); i++) {
            if (cut && i == STATUS_LINES - 1) {
                GuiUtil.fittedText(g, font, Component.literal(lineText(lines.get(i)) + " ..."), 8, ty + i * 10, imageWidth - 16, color);
            } else {
                g.text(font, lines.get(i), 8, ty + i * 10, color, false);
            }
        }
        if (cut && mouseX >= leftPos + 8 && mouseX < leftPos + imageWidth - 8 && mouseY >= topPos + ty - 1 && mouseY < topPos + ty + STATUS_LINES * 10) {
            g.setTooltipForNextFrame(font, font.split(text, 200), mouseX, mouseY);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && onCraftBox(mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.exporter.craft.tooltip"), 200), mouseX, mouseY);
        }
    }
}
