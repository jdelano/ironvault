package dev.ironvault.block;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.entity.ChestLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Adds the inventory it faces (chest, barrel, any modded storage) to the network. */
public class ChestLinkBlock extends FacingNetworkBlock {
    public static final MapCodec<ChestLinkBlock> CODEC = simpleCodec(ChestLinkBlock::new);

    public ChestLinkBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChestLinkBlockEntity(pos, state);
    }
}
