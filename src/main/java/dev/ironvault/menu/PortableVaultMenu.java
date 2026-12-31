package dev.ironvault.menu;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** A Portable Vault's screen: the Vault Chest's, a terminal over the disk in the side panel's slot. */
public class PortableVaultMenu extends GridMenu {
    private final @Nullable Runnable onClose;

    public PortableVaultMenu(int id, Inventory inventory, @Nullable GridHost host, Container disk, @Nullable Runnable onClose) {
        super(ModMenus.PORTABLE_VAULT.get(), id, inventory, host);
        this.onClose = onClose;
        addPlayerSlots();
        addDiskSlot(disk);
    }

    public static PortableVaultMenu client(int id, Inventory inventory) {
        return new PortableVaultMenu(id, inventory, null, new SimpleContainer(1), null);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (onClose != null) onClose.run();
    }
}
