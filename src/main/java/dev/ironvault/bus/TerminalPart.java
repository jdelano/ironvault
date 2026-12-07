package dev.ironvault.bus;

import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.network.StorageNetwork;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/** A Terminal or Crafting Terminal mounted on a cable: the same screen as the block, in a thin panel. */
public class TerminalPart extends Part implements MenuProvider, GridHost {
    private final boolean crafting;

    public TerminalPart(CableBusBlockEntity host, Direction side, boolean crafting) {
        super(host, side);
        this.crafting = crafting;
    }

    @Override
    public PartType type() {
        return crafting ? PartType.CRAFTING_TERMINAL : PartType.TERMINAL;
    }

    /** Same upkeep as the block: 1 FE/t, or 2 for a Crafting Terminal. */
    @Override
    public int energyUpkeep() {
        return crafting ? 2 : 1;
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> buf.writeBoolean(false));
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(crafting ? "block.ironvault.crafting_terminal" : "block.ironvault.terminal");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return crafting ? new CraftingTerminalMenu(id, inventory, this, null) : new GridMenu(id, inventory, this, null);
    }

    @Override
    public @Nullable StorageNetwork getNetwork() {
        return network();
    }

    @Override
    public boolean isStillValid(Player player) {
        return stillValid(player);
    }
}
