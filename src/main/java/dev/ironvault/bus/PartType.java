package dev.ironvault.bus;

import dev.ironvault.menu.TerminalKind;
import java.util.function.BiFunction;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The kinds of part that can be mounted on a side of a cable bus. */
public enum PartType {
    CHEST_LINK("chest_link", ChestLinkPart::new, new double[][]{{3, 3, 0, 13, 13, 2}, {5, 5, 2, 11, 11, 5}}),
    STORAGE_BUS("storage_bus", StorageBusPart::new, new double[][]{{1, 1, 0, 15, 15, 2}, {5, 5, 2, 11, 11, 5}}),
    IMPORTER("importer", (host, side) -> new TransferPart(host, side, true), new double[][]{{3, 3, 0, 13, 13, 2}, {5, 5, 2, 11, 11, 4}, {6, 6, 4, 10, 10, 5}}),
    EXPORTER("exporter", (host, side) -> new TransferPart(host, side, false), new double[][]{{5, 5, 0, 11, 11, 2}, {4, 4, 2, 12, 12, 4}, {3, 3, 4, 13, 13, 5}}),
    /** A Terminal mounted on a cable: a screen panel facing out from the cable. */
    TERMINAL("terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.BASIC), TerminalPart.BOXES),
    CRAFTING_TERMINAL("crafting_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.CRAFTING), TerminalPart.BOXES),
    PATTERN_TERMINAL("pattern_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.PATTERN), TerminalPart.BOXES),
    CRAFTING_STATUS_TERMINAL("crafting_status_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.STATUS), TerminalPart.BOXES),
    PATTERN_ACCESS_TERMINAL("pattern_access_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.ACCESS), TerminalPart.BOXES),
    UNIVERSAL_TERMINAL("universal_terminal", (host, side) -> new TerminalPart(host, side, TerminalKind.UNIVERSAL), TerminalPart.BOXES),
    PATTERN_PROVIDER("slim_pattern_provider", PatternProviderPart::new, new double[][]{{2, 2, 0, 14, 14, 3}, {5, 5, 3, 11, 11, 5}}),
    ADVANCED_PATTERN_PROVIDER("slim_advanced_pattern_provider", (host, side) -> new PatternProviderPart(host, side, true),
            new double[][]{{2, 2, 0, 14, 14, 3}, {5, 5, 3, 11, 11, 5}}),
    /** Slim Interfaces: pipes reach the network through the part's face. */
    INTERFACE("slim_interface", (host, side) -> new InterfacePart(host, side, false), new double[][]{{2, 2, 0, 14, 14, 3}, {5, 5, 3, 11, 11, 5}}),
    ADVANCED_INTERFACE("slim_advanced_interface", (host, side) -> new InterfacePart(host, side, true), new double[][]{{2, 2, 0, 14, 14, 3}, {5, 5, 3, 11, 11, 5}}),
    /** A small redstone torch on a cable: the first box (the torch) is a little wider than the model, to be easy to hit. */
    LEVEL_EMITTER("level_emitter", LevelEmitterPart::new, new double[][]{{6, 6, 0, 10, 10, 4}, {5.5, 5.5, 4, 10.5, 10.5, 5}}),
    BLOCK_BREAKER("block_breaker", BlockBreakerPart::new, new double[][]{{2, 2, 0, 14, 14, 2}, {4, 4, 2, 12, 12, 3}, {5, 5, 3, 11, 11, 5}}),
    BLOCK_PLACER("block_placer", BlockPlacerPart::new, new double[][]{{2, 2, 0, 14, 14, 2}, {4, 4, 2, 12, 12, 3}, {5, 5, 3, 11, 11, 5}}),
    /** Pulls dropped items near the block in front of it into the network. */
    VACUUM("vacuum", VacuumPart::new, new double[][]{{2, 2, 0, 14, 14, 2}, {4, 4, 2, 12, 12, 3}, {5, 5, 3, 11, 11, 5}}),
    /** Screens showing how much of one item or fluid the network holds; the Conversion Monitor also puts in and takes out. */
    STORAGE_MONITOR("storage_monitor", (host, side) -> new StorageMonitorPart(host, side, false), TerminalPart.BOXES),
    CONVERSION_MONITOR("conversion_monitor", (host, side) -> new StorageMonitorPart(host, side, true), TerminalPart.BOXES),
    /** A collar round the cable's end: the cable doesn't join what's on that side, but power still crosses. */
    FERRITE_BEAD("ferrite_bead", FerriteBeadPart::new, new double[][]{{3.5, 3.5, 0.5, 12.5, 12.5, 4}, {5, 5, 0, 11, 11, 5}});

    private final String id;
    private final BiFunction<CableBusBlockEntity, Direction, Part> factory;
    private final VoxelShape[] shapes = new VoxelShape[6];
    private final AABB[] plates = new AABB[6];

    PartType(String id, BiFunction<CableBusBlockEntity, Direction, Part> factory, double[][] northBoxes) {
        this.id = id;
        this.factory = factory;
        for (Direction dir : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : northBoxes) shape = Shapes.or(shape, BusShapes.box(dir, b));
            shapes[dir.ordinal()] = shape;
            plates[dir.ordinal()] = BusShapes.box(dir, northBoxes[0]).bounds();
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

    /** The outer plate (the first box), which sits in the same layer as a facade on that side. */
    public AABB plate(Direction side) {
        return plates[side.ordinal()];
    }

    public static PartType byId(String id) {
        for (PartType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
