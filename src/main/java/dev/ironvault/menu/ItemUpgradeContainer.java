package dev.ironvault.menu;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.setup.ModComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The upgrade slots of a wireless terminal, saved on the item itself. */
public class ItemUpgradeContainer extends SimpleContainer {
    private final Player player;
    private final InteractionHand hand;

    public ItemUpgradeContainer(Player player, InteractionHand hand) {
        super(dev.ironvault.item.WirelessTerminalItem.SLOTS);
        this.player = player;
        this.hand = hand;
        ItemContainerContents contents = player.getItemInHand(hand).getOrDefault(ModComponents.UPGRADES.get(), ItemContainerContents.EMPTY);
        contents.copyInto(getItems());
    }

    /** The terminal these slots belong to. */
    public ItemStack stack() {
        return player.getItemInHand(hand);
    }

    public static SimpleContainer read(ItemStack stack) {
        SimpleContainer c = new SimpleContainer(dev.ironvault.item.WirelessTerminalItem.SLOTS);
        stack.getOrDefault(ModComponents.UPGRADES.get(), ItemContainerContents.EMPTY).copyInto(c.getItems());
        return c;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) held.set(ModComponents.UPGRADES.get(), ItemContainerContents.fromItems(getItems()));
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
