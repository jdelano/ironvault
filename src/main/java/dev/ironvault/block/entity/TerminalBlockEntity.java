package dev.ironvault.block.entity;

import dev.ironvault.block.TerminalBlock;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public class TerminalBlockEntity extends BlockEntity implements MenuProvider, GridHost, PowerConsumer {
    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL.get(), pos, state);
    }

    private boolean isCrafting() {
        return getBlockState().getBlock() instanceof TerminalBlock t && t.isCrafting();
    }

    @Override
    public int energyUpkeep() {
        return isCrafting() ? 2 : 1;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return isCrafting() ? new CraftingTerminalMenu(id, inventory, this, null) : new GridMenu(id, inventory, this, null);
    }

    @Override
    public @Nullable StorageNetwork getNetwork() {
        return level == null ? null : NetworkManager.get(level, worldPosition);
    }

    @Override
    public boolean isStillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }
}
