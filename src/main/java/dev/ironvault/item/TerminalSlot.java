package dev.ironvault.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Where a wireless terminal is kept: a slot of the player's inventory, or (with Curios) a Curios slot. The terminal keeps
 * its cards, tab and pattern grid on the item, so whatever opened it reads and writes the stack here.
 */
public interface TerminalSlot {
    /** The terminal (or whatever is in the slot now); changes to it are changes to the slot's item. */
    ItemStack stack(Player player);

    /** The inventory slot, or -1 for a slot outside the inventory (which no inventory screen shows). */
    default int inventorySlot() {
        return -1;
    }

    static TerminalSlot inventory(int slot) {
        return new Inventory(slot);
    }

    /** A slot of the player's inventory (hotbar, main inventory, armour or off hand). */
    record Inventory(int slot) implements TerminalSlot {
        @Override
        public ItemStack stack(Player player) {
            return player.getInventory().getItem(slot);
        }

        @Override
        public int inventorySlot() {
            return slot;
        }
    }
}
