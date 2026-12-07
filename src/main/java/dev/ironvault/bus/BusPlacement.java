package dev.ironvault.bus;

import dev.ironvault.setup.ModBlocks;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Finds (or creates) the cable bus and side a part or facade should go on. */
final class BusPlacement {
    record Target(CableBusBlockEntity bus, Direction side) {
    }

    private BusPlacement() {
    }

    /**
     * Clicking a bus puts the piece on the clicked side of that bus. Clicking any other block (sneak to
     * avoid opening chests) puts it on the side of the space in front of the clicked face, facing that
     * block, creating a core-less bus there if needed.
     */
    static @Nullable Target find(UseOnContext context, BiPredicate<CableBusBlockEntity, Direction> free) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (level.getBlockEntity(clicked) instanceof CableBusBlockEntity bus && free.test(bus, face)) {
            return new Target(bus, face);
        }
        BlockPos pos = clicked.relative(face);
        Direction side = face.getOpposite();
        if (level.getBlockEntity(pos) instanceof CableBusBlockEntity bus) {
            return free.test(bus, side) ? new Target(bus, side) : null;
        }
        if (!level.getBlockState(pos).canBeReplaced(new BlockPlaceContext(context))) return null;
        if (level.isClientSide()) return null; // the server creates the bus and syncs it
        BlockState state = ModBlocks.CABLE.get().withConnections(ModBlocks.CABLE.get().defaultBlockState(), level, pos);
        level.setBlock(pos, state, 3);
        if (level.getBlockEntity(pos) instanceof CableBusBlockEntity bus) {
            bus.setCore(false);
            return new Target(bus, side);
        }
        return null;
    }
}
