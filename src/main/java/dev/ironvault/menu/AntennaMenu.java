package dev.ironvault.menu;

import dev.ironvault.block.entity.AntennaBlockEntity;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class AntennaMenu extends AbstractContainerMenu {
    public static final int UPGRADE_X = 53;
    public static final int UPGRADE_Y = 22;

    private final Container upgrades;
    private final @Nullable AntennaBlockEntity antenna;

    public AntennaMenu(int id, Inventory inventory, Container upgrades, @Nullable AntennaBlockEntity antenna) {
        super(ModMenus.ANTENNA.get(), id);
        this.upgrades = upgrades;
        this.antenna = antenna;
        for (int i = 0; i < UpgradeItem.SLOTS; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X + i * 18, UPGRADE_Y, UpgradeItem.Type::forWireless));
        }
        addStandardInventorySlots(inventory, 8, 84);
    }

    public static AntennaMenu client(int id, Inventory inventory) {
        return new AntennaMenu(id, inventory, new SimpleContainer(UpgradeItem.SLOTS), null);
    }

    public Container upgrades() {
        return upgrades;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (slotIndex < UpgradeItem.SLOTS) {
            moveItemStackTo(stack, UpgradeItem.SLOTS, UpgradeItem.SLOTS + 36, true);
        } else if (stack.getItem() instanceof UpgradeItem) {
            UpgradeSlot.distribute(stack, slots, 0, UpgradeItem.SLOTS);
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return antenna == null || antenna.stillValid(player);
    }
}
