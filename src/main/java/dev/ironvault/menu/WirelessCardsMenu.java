package dev.ironvault.menu;

import dev.ironvault.item.TerminalSlot;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A wireless terminal's card slots on their own, over the player's inventory: what sneak-using the terminal in the air
 * opens. Every wireless terminal has them, including those whose screens have no room for the card panel (Pattern
 * Access, Crafting Status). The terminal stays put while this is open.
 */
public class WirelessCardsMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176;
    public static final int INVENTORY_Y = 84;

    private final Container cards;
    private final @Nullable TerminalSlot slot;
    private final @Nullable WirelessTerminalItem item;
    /** The terminal's inventory slot, which can't be clicked while this is open (-1 if it isn't in the inventory). */
    private final int terminalSlot;
    /** The Magnet Card's mode, as the client last heard it. */
    private int magnetMode;

    public WirelessCardsMenu(int id, Inventory inventory, TerminalSlot slot, WirelessTerminalItem item) {
        this(id, inventory, new ItemUpgradeContainer(inventory.player, slot), slot, item, slot.inventorySlot());
    }

    private WirelessCardsMenu(int id, Inventory inventory, Container cards, @Nullable TerminalSlot slot, @Nullable WirelessTerminalItem item,
                              int terminalSlot) {
        super(ModMenus.WIRELESS_CARDS.get(), id);
        this.cards = cards;
        this.slot = slot;
        this.item = item;
        this.terminalSlot = terminalSlot;
        for (int i = 0; i < WirelessTerminalItem.SLOTS; i++) {
            addSlot(new UpgradeSlot(cards, i, UpgradePanel.slotX(WIDTH), UpgradePanel.slotY(i), UpgradeItem.Type::forTerminal));
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return cards instanceof ItemUpgradeContainer c ? WirelessCards.magnetMode(c.stack()) : magnetMode;
            }

            @Override
            public void set(int value) {
                magnetMode = value;
            }
        });
    }

    /** Client side: the opener writes the terminal's inventory slot. */
    public static WirelessCardsMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new WirelessCardsMenu(id, inventory, new SimpleContainer(WirelessTerminalItem.SLOTS), null, null, buf.readVarInt());
    }

    public Container cards() {
        return cards;
    }

    public boolean hasCard(UpgradeItem.Type type) {
        return UpgradeItem.count(cards, type) > 0;
    }

    /** The Magnet Card's mode (see {@link WirelessCards#magnetMode}). */
    public int magnetMode() {
        return magnetMode;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == GridMenu.BUTTON_AUTO_STOCK && hasCard(UpgradeItem.Type.AUTO_STOCK)) {
            if (slot != null && player instanceof net.minecraft.server.level.ServerPlayer sp) dev.ironvault.item.WirelessTerminalItem.openAutoStock(sp, slot);
            return true;
        }
        if (id != GridMenu.BUTTON_MAGNET || !hasCard(UpgradeItem.Type.MAGNET)) return false;
        if (cards instanceof ItemUpgradeContainer c) {
            ItemStack terminal = c.stack();
            terminal.set(ModComponents.MAGNET_MODE.get(), (WirelessCards.magnetMode(terminal) + 1) % WirelessCards.MAGNET_MODES);
        }
        return true;
    }

    /** The cards are kept on the terminal, so it must not move while this is open. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (terminalSlot >= 0) {
            if (input == ContainerInput.SWAP && button == terminalSlot) return;
            if (slotIndex >= 0 && slotIndex < slots.size()) {
                Slot s = slots.get(slotIndex);
                if (s.container == player.getInventory() && s.getContainerSlot() == terminalSlot) return;
            }
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot s = slots.get(slotIndex);
        ItemStack stack = s.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int cardEnd = WirelessTerminalItem.SLOTS;
        if (slotIndex < cardEnd) {
            moveItemStackTo(stack, cardEnd, cardEnd + 36, true);
        } else if (stack.getItem() instanceof UpgradeItem) {
            UpgradeSlot.distribute(stack, slots, 0, cardEnd);
        }
        s.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return slot == null || slot.stack(player).getItem() == item;
    }
}
