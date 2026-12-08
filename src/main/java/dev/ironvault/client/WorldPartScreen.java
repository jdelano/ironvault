package dev.ironvault.client;

import dev.ironvault.bus.TransferPart;
import dev.ironvault.bus.WorldPart;
import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.menu.WorldPartMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/** Block Breaker and Block Placer: the tool slot or the list of blocks, a status line, and the upgrade panel. */
public class WorldPartScreen extends IronvaultScreen<WorldPartMenu> {
    private static final int PANEL_X = TransferScreen.PANEL_X;
    private static final int PANEL_W = TransferScreen.PANEL_W;
    private static final int PANEL_H = TransferScreen.PANEL_H;
    private static final int REDSTONE_H = 22;
    private static final net.minecraft.world.item.ItemStack TOOL_GHOST = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
    private static final net.minecraft.world.item.ItemStack PATTERN_GHOST = new net.minecraft.world.item.ItemStack(dev.ironvault.setup.ModItems.ENCODED_PATTERN.get());

    private IconButton redstoneButton;

    public WorldPartScreen(WorldPartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, WorldPartMenu.INVENTORY_Y + 82);
        this.inventoryLabelY = WorldPartMenu.INVENTORY_Y - 11;
    }

    private String key(String suffix) {
        return "gui.ironvault." + (menu.isBreaker() ? "block_breaker." : "block_placer.") + suffix;
    }

    @Override
    protected void init() {
        super.init();
        redstoneButton = addRenderableWidget(IconButton.tool(leftPos + WorldPartMenu.UPGRADE_X - 1, topPos + PANEL_H + 1,
                this::redstoneIcon, () -> false, this::redstoneTooltip, b -> press(WorldPartMenu.BUTTON_REDSTONE)));
        redstoneButton.visible = menu.hasRedstoneCard();
        if (!menu.isBreaker()) {
            addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.clear_filter"), b -> press(WorldPartMenu.BUTTON_CLEAR))
                    .bounds(leftPos + imageWidth - 41, topPos + 16, 34, 12).build());
        }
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

    private void press(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        redstoneButton.visible = menu.hasRedstoneCard();
    }

    private int panelHeight() {
        return PANEL_H + (menu.hasRedstoneCard() ? REDSTONE_H : 0);
    }

    @Override
    public List<Rect2i> getExtraAreas() {
        return List.of(new Rect2i(leftPos + PANEL_X, topPos, PANEL_W, panelHeight()));
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        boolean inPanel = mx >= xo + PANEL_X && mx < xo + PANEL_X + PANEL_W && my >= yo && my < yo + panelHeight();
        return !inPanel && super.hasClickedOutside(mx, my, xo, yo);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GuiUtil.panel(g, leftPos + PANEL_X, topPos, PANEL_W, panelHeight());
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        // The placer's Clear button sits at the right of the label line
        int labelW = menu.isBreaker() ? imageWidth - 16 : imageWidth - 41 - 4 - 8;
        GuiUtil.fittedText(g, font, Component.translatable(key("label")), 8, 19, labelW, GuiUtil.label());
        if (menu.isBreaker()) {
            boolean pattern = menu.slots.get(dev.ironvault.bus.BlockBreakerPart.PATTERN_SLOT).isActive();
            int hintX = (pattern ? WorldPartMenu.PATTERN_X : WorldPartMenu.TOOL_X) + 22;
            String hint = pattern ? "gui.ironvault.block_breaker.pattern_hint" : "gui.ironvault.block_breaker.tool_hint";
            List<FormattedCharSequence> lines = font.split(Component.translatable(hint), imageWidth - hintX - 8);
            for (int i = 0; i < lines.size() && i < 2; i++) {
                g.text(font, lines.get(i), hintX, WorldPartMenu.ROW_Y + 1 + i * 10, GuiUtil.hint(), false);
            }
        }
        int status = menu.status();
        boolean pulse = menu.hasRedstoneCard() && menu.redstone() == TransferPart.Redstone.PULSE;
        String textKey = WorldPart.statusKey(status, menu.isBreaker(), pulse);
        boolean ok = !WorldPart.isAlert(status);
        Component text = Component.translatable(textKey);
        boolean cut = GuiUtil.fittedText(g, font, text, 8, WorldPartMenu.STATUS_Y, imageWidth - 16, ok ? GuiUtil.hint() : GuiUtil.alert());
        if (cut && mouseX >= leftPos + 8 && mouseX < leftPos + imageWidth - 8 && mouseY >= topPos + WorldPartMenu.STATUS_Y - 1
                && mouseY < topPos + WorldPartMenu.STATUS_Y + 9) {
            g.setTooltipForNextFrame(font, text, mouseX, mouseY);
        }
    }

    @Override
    protected net.minecraft.world.item.ItemStack slotGhost(net.minecraft.world.inventory.Slot slot) {
        if (menu.isBreaker() && slot.index == dev.ironvault.bus.BlockBreakerPart.TOOL_SLOT) return TOOL_GHOST;
        if (menu.isBreaker() && slot.index == dev.ironvault.bus.BlockBreakerPart.PATTERN_SLOT) return PATTERN_GHOST;
        return super.slotGhost(slot);
    }

    @Override
    protected @org.jspecify.annotations.Nullable Component slotGhostTooltip(net.minecraft.world.inventory.Slot slot) {
        if (menu.isBreaker() && slot.index == dev.ironvault.bus.BlockBreakerPart.TOOL_SLOT) return Component.translatable("gui.ironvault.block_breaker.tool_slot");
        if (menu.isBreaker() && slot.index == dev.ironvault.bus.BlockBreakerPart.PATTERN_SLOT) return Component.translatable("gui.ironvault.block_breaker.pattern_slot");
        return super.slotGhostTooltip(slot);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.isBreaker() && menu.getCarried().isEmpty() && hoveredSlot != null && menu.slots.indexOf(hoveredSlot) < dev.ironvault.bus.BlockPlacerPart.FILTER_SLOTS && !hoveredSlot.hasItem()) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.block_placer.slot"), 200), mouseX, mouseY);
        }
    }
}
