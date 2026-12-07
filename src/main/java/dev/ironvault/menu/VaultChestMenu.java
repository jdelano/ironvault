package dev.ironvault.menu;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/** The Vault Chest screen: a full terminal with the chest's disk slot in the side panel. */
public class VaultChestMenu extends GridMenu {
    public VaultChestMenu(int id, Inventory inventory, @Nullable GridHost host, Container disk) {
        super(ModMenus.VAULT_CHEST.get(), id, inventory, host);
        addPlayerSlots();
        addDiskSlot(disk);
    }

    public static VaultChestMenu client(int id, Inventory inventory) {
        return new VaultChestMenu(id, inventory, null, new SimpleContainer(1));
    }
}
