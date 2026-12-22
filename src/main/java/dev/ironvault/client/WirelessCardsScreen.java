package dev.ironvault.client;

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
        super(menu, inventory, title, 176, WirelessCardsMenu.INVENTORY_Y + 82);
    }

    @Override
    protected void init() {
        super.init();
        magnetButton = addRenderableWidget(IconButton.tool(leftPos + WirelessCardsMenu.CARDS_X + WirelessTerminalItem.SLOTS * 18 + 3,
                topPos + WirelessCardsMenu.CARDS_Y - 1, this::magnetIcon, () -> menu.magnetMode() != WirelessCards.MAGNET_OFF,
                this::magnetTooltip, b -> {
                    if (menu.clickMenuButton(minecraft.player, GridMenu.BUTTON_MAGNET)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GridMenu.BUTTON_MAGNET);
                    }
                }));
        magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (magnetButton != null) magnetButton.visible = menu.hasCard(UpgradeItem.Type.MAGNET);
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
        g.text(font, text, (imageWidth - font.width(text)) / 2, 46, GuiUtil.label(), false);
        Component hint = Component.translatable("gui.ironvault.wireless_cards.hint");
        g.text(font, hint, (imageWidth - font.width(hint)) / 2, 58, GuiUtil.hint(), false);
    }
}
