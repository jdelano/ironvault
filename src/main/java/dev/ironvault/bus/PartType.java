package dev.ironvault.bus;

import dev.ironvault.menu.TerminalKind;
import java.util.function.BiFunction;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The kinds of part that can be mounted on a side of a cable bus. */
public enum PartType {
    CHEST_LINK("chest_link", ChestLinkPart::new, new double[][]{{3, 3, 0, 13, 13, 2}, {5, 5, 2, 11, 11, 5}}),
    STORAGE_BUS("storage_bus", StorageBusPart::new, new double[][]{{1, 1, 0, 15, 15, 2}, {4, 4, 2, 12, 12, 5}}),
    IMPORTER("importer", (host, side) -> new TransferPart(host, side, true), new double[][]{{3, 3, 0, 13, 13, 2}, {5, 5, 2, 11, 11, 4}, {6, 6, 4, 10, 10, 5}}),
    EXPORTER("exporter", (host, side) -> new TransferPart(host, side, false), new double[][]{{5, 5, 0, 11, 11, 2}, {4, 4, 2, 12, 12, 4}, {3, 3, 4, 13, 13, 5}}),
    /** A Terminal mounted on a cable: a screen panel facing out from the cable. */
    TERMINAL("terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.BASIC), TerminalPart.BOXES),
    CRAFTING_TERMINAL("crafting_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.CRAFTING), TerminalPart.BOXES),
    PATTERN_TERMINAL("pattern_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.PATTERN), TerminalPart.BOXES);

    private final String id;
    private final BiFunction<CableBusBlockEntity, Direction, Part> factory;
    private final VoxelShape[] shapes = new VoxelShape[6];

    PartType(String id, BiFunction<CableBusBlockEntity, Direction, Part> factory, double[][] northBoxes) {
        this.id = id;
        this.factory = factory;
        for (Direction dir : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : northBoxes) shape = Shapes.or(shape, BusShapes.box(dir, b));
            shapes[dir.ordinal()] = shape;
        }
    }

    public String id() {
        return id;
    }

    public Part create(CableBusBlockEntity host, Direction side) {
        return factory.apply(host, side);
    }

    public VoxelShape shape(Direction side) {
        return shapes[side.ordinal()];
    }

    public static PartType byId(String id) {
        for (PartType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
