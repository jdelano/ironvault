package dev.ironvault.security;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.NetworkEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The Network Lock: locks the network it is part of to its owner and the players they trust. See {@link NetworkAccess}. */
public class NetworkLockBlock extends NetworkEntityBlock {
    public static final MapCodec<NetworkLockBlock> CODEC = simpleCodec(NetworkLockBlock::new);

    public NetworkLockBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NetworkLockBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof NetworkLockBlockEntity be) {
            NetworkLockMenu.View view = NetworkLockMenu.View.of(be, sp);
            sp.openMenu(be, view::write);
        }
        return InteractionResult.SUCCESS;
    }
}
