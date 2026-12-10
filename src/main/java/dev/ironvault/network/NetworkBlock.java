package dev.ironvault.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

/**
 * Blocks that are part of an Ironvault network. Touching network blocks form one network: there are no channels and
 * no device limits. A block can join through only some of its sides (see {@link #joinsOn}).
 */
public interface NetworkBlock {
    /**
     * Whether the block at {@code pos} joins the network through its side facing {@code side}. Devices and cables join
     * through every side; a part mounted without a cable only through the block it is mounted on.
     */
    default boolean joinsOn(BlockGetter level, BlockPos pos, Direction side) {
        return true;
    }

    /** Whether the network block at {@code pos} and the one next to it in direction {@code dir} are joined. */
    static boolean joined(BlockGetter level, BlockPos pos, Direction dir) {
        BlockPos next = pos.relative(dir);
        return level.getBlockState(pos).getBlock() instanceof NetworkBlock here && here.joinsOn(level, pos, dir)
                && level.getBlockState(next).getBlock() instanceof NetworkBlock there && there.joinsOn(level, next, dir.getOpposite());
    }
}
