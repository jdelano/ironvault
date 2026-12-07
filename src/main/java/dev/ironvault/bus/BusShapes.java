package dev.ironvault.bus;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shapes for the cable bus, defined for the north side (z = 0) and rotated to any side. */
public final class BusShapes {
    public static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape[] ARMS = new VoxelShape[6];
    private static final VoxelShape[] FACADES = new VoxelShape[6];

    static {
        for (Direction d : Direction.values()) {
            ARMS[d.ordinal()] = box(d, new double[]{5, 5, 0, 11, 11, 5});
            FACADES[d.ordinal()] = box(d, new double[]{0, 0, 0, 16, 16, 2});
        }
    }

    private BusShapes() {
    }

    public static VoxelShape arm(Direction d) {
        return ARMS[d.ordinal()];
    }

    public static VoxelShape facade(Direction d) {
        return FACADES[d.ordinal()];
    }

    /** Rotates a box given as {x1, y1, z1, x2, y2, z2} for the north side onto side {@code d}. */
    public static VoxelShape box(Direction d, double[] b) {
        double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        return switch (d) {
            case NORTH -> Block.box(x1, y1, z1, x2, y2, z2);
            case SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            case EAST -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
            case DOWN -> Block.box(x1, z1, y1, x2, z2, y2);
            case UP -> Block.box(x1, 16 - z2, 16 - y2, x2, 16 - z1, 16 - y1);
        };
    }
}
