package dev.ironvault.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;

/**
 * A Power Cell that never runs out: any network it touches is powered, whatever its upkeep, and nothing is
 * drawn from it. It has no recipe; it is for creative mode and testing.
 */
public class CreativePowerCellBlock extends PowerCellBlock {
    public static final MapCodec<CreativePowerCellBlock> CODEC = simpleCodec(CreativePowerCellBlock::new);

    public CreativePowerCellBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CHARGE, 4));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
}
