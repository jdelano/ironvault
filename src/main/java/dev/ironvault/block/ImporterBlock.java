package dev.ironvault.block;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.entity.ImporterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Pulls items out of the inventory it faces and into the network. */
public class ImporterBlock extends TransferBlock {
    public static final MapCodec<ImporterBlock> CODEC = simpleCodec(ImporterBlock::new);

    public ImporterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ImporterBlockEntity(pos, state);
    }
}
