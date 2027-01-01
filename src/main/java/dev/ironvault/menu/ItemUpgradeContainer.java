package dev.ironvault.menu;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.setup.ModComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The upgrade slots of a wireless terminal, saved on the item itself. */
public class ItemUpgradeContainer extends SimpleContainer {
    private final Player player;
    /** Where the terminal is: an inventory slot or a Curios slot. */
    private final dev.ironvault.item.TerminalSlot slot;

    public ItemUpgradeContainer(Player player, dev.ironvault.item.TerminalSlot slot) {
        super(dev.ironvault.item.WirelessTerminalItem.SLOTS);
        this.player = player;
        this.slot = slot;
        ItemContainerContents contents = stack().getOrDefault(ModComponents.UPGRADES.get(), ItemContainerContents.EMPTY);
        contents.copyInto(getItems());
    }

    /** The terminal these slots belong to. */
    public ItemStack stack() {
        return slot.stack(player);
    }

    /** Where the terminal is kept. */
    public dev.ironvault.item.TerminalSlot slot() {
        return slot;
    }

    public static SimpleContainer read(ItemStack stack) {
        SimpleContainer c = new SimpleContainer(dev.ironvault.item.WirelessTerminalItem.SLOTS);
        stack.getOrDefault(ModComponents.UPGRADES.get(), ItemContainerContents.EMPTY).copyInto(c.getItems());
        return c;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        ItemStack held = stack();
        if (!held.isEmpty()) held.set(ModComponents.UPGRADES.get(), ItemContainerContents.fromItems(getItems()));
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
