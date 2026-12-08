package dev.ironvault.security;

import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A Network Lock. Its owner is the player who placed it ({@link NetworkAccess#OWNER}); it needs no power. */
public class NetworkLockBlockEntity extends BlockEntity implements MenuProvider {
    public NetworkLockBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_LOCK.get(), pos, state);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (!(player instanceof ServerPlayer sp)) return null;
        return NetworkLockMenu.server(id, this, sp);
    }
}
