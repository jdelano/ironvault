package dev.ironvault.block;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.entity.ExporterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Pushes the items in its filter from the network into the inventory it faces. */
public class ExporterBlock extends TransferBlock {
    public static final MapCodec<ExporterBlock> CODEC = simpleCodec(ExporterBlock::new);

    public ExporterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ExporterBlockEntity(pos, state);
    }
}
