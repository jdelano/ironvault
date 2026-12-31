package dev.ironvault.bus;

import com.mojang.serialization.MapCodec;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The cable block. It is really a "cable bus": an optional cable core plus parts and facades on
 * any side. Cables carry everything; there are no channels.
 */
public class CableBusBlock extends BaseEntityBlock implements NetworkBlock {
    public static final MapCodec<CableBusBlock> CODEC = simpleCodec(CableBusBlock::new);
    private static final Map<Direction, BooleanProperty> PROPS = PipeBlock.PROPERTY_BY_DIRECTION;
    /**
     * Whether the bus is ticked: only while it has parts (or work left from an old world). A big base has thousands of
     * plain cables, and ticking each one, even to do nothing, adds up.
     */
    public static final BooleanProperty TICKING = BooleanProperty.create("ticking");

    /** Which piece of the bus a point belongs to. */
    public record Component(Kind kind, @Nullable Direction side) {
        public enum Kind { CORE, PART, FACADE }
    }

    public CableBusBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty p : PROPS.values()) state = state.setValue(p, false);
        // Ticking until its first tick finds it has no parts (cables from older worlds load this way too)
        registerDefaultState(state.setValue(TICKING, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    // ------------------------------------------------------------------ redstone (Level Emitters)

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** {@code direction} points from the block asking toward this one, so the part facing it is on the opposite side. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CableBusBlockEntity bus ? bus.signal(direction.getOpposite()) : 0;
    }

    /** A Level Emitter powers the block it faces strongly, like a lever its block. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CableBusBlockEntity bus ? bus.directSignal(direction.getOpposite()) : 0;
    }

    /** Redstone dust connects only to a Level Emitter's side. */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return direction != null && level.getBlockEntity(pos) instanceof CableBusBlockEntity bus
                && bus.getPart(direction.getOpposite()) instanceof LevelEmitterPart;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PROPS.values().toArray(new BooleanProperty[0]));
        builder.add(TICKING);
    }

    /**
     * A bus with a cable joins through every side but one with a Ferrite Bead. Without one, its parts only join the network
     * through the blocks they are mounted on, as in AE2: a part on the side of an empty space isn't connected to whatever
     * else is next to it.
     */
    @Override
    public boolean joinsOn(BlockGetter level, BlockPos pos, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof CableBusBlockEntity bus)) return true;
        Part part = bus.getPart(side);
        if (part instanceof FerriteBeadPart) return false;
        return bus.hasCore() || part != null;
    }

    /** Whether a Ferrite Bead sits between the block at {@code pos} and its neighbour in direction {@code dir}. */
    public static boolean beadBetween(BlockGetter level, BlockPos pos, Direction dir) {
        return level.getBlockEntity(pos) instanceof CableBusBlockEntity a && a.getPart(dir) instanceof FerriteBeadPart
                || level.getBlockEntity(pos.relative(dir)) instanceof CableBusBlockEntity b && b.getPart(dir.getOpposite()) instanceof FerriteBeadPart;
    }

    public static boolean isConnected(BlockState state, Direction dir) {
        return state.hasProperty(PROPS.get(dir)) && state.getValue(PROPS.get(dir));
    }

    /**
     * Whether the cable draws an arm toward a neighbour in direction {@code dir}: network devices, generators it can
     * reach, and other mods' blocks that offer FE on that side (their cables, batteries and generators, which connect
     * to the cable and power it). Not toward a part mounted without a cable: the part still joins the network, but an
     * arm would end in mid-air (the part sits against the far face), and a cable drawn in its space would be one that
     * isn't there.
     */
    private static boolean connectsTo(BlockGetter level, BlockPos neighbourPos, BlockState neighbour, Direction dir) {
        if (neighbour.getBlock() instanceof CableBusBlock) {
            return !(level.getBlockEntity(neighbourPos) instanceof CableBusBlockEntity bus) || bus.hasCore()
                    || bus.getPart(dir.getOpposite()) != null;
        }
        if (neighbour.getBlock() instanceof NetworkBlock) return true;
        if (neighbour.getBlock() instanceof dev.ironvault.power.Generator generator) return generator.cableReaches(dir.getOpposite());
        return offersPower(level, neighbourPos, neighbour, dir.getOpposite());
    }

    /**
     * Whether another mod's block offers FE on the side facing the cable. Such a block (a Mekanism cable, say) runs its
     * own arm to the edge of its space, so without an arm from this side the two wouldn't meet.
     */
    private static boolean offersPower(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        return !state.isAir() && level instanceof Level l
                && l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, pos, side) != null;
    }

    /**
     * Works out again which neighbours a cable draws arms toward, once after it loads: what other blocks offer can
     * change without a block update reaching the cable (and cables saved before 0.6.3 drew no arms toward other mods'
     * power blocks). Neighbours in unloaded chunks keep their arm as it was.
     */
    public static void refreshArms(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CableBusBlock)) return;
        BlockState updated = state;
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (level.isLoaded(next)) updated = updated.setValue(PROPS.get(dir), connectsTo(level, next, level.getBlockState(next), dir));
        }
        if (updated != state) level.setBlock(pos, updated, Block.UPDATE_ALL);
    }

    public BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            state = state.setValue(PROPS.get(dir), connectsTo(level, next, level.getBlockState(next), dir));
        }
        return state;
    }

    /** A bus gained or lost its cable: neighbouring cables draw or drop their arms toward it. */
    public static void refreshNeighbours(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockState self = level.getBlockState(pos);
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (!level.isLoaded(next)) continue;
            BlockState state = level.getBlockState(next);
            if (!(state.getBlock() instanceof CableBusBlock)) continue;
            Direction back = dir.getOpposite();
            BlockState updated = state.setValue(PROPS.get(back), connectsTo(level, pos, self, back));
            if (updated != state) level.setBlock(next, updated, Block.UPDATE_ALL);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.setValue(PROPS.get(direction), connectsTo(level, neighbourPos, neighbourState, direction));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof CableBusBlockEntity bus ? bus.getShape(state) : BusShapes.CORE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CableBusBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || !state.getValue(TICKING)) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof CableBusBlockEntity bus) bus.serverTick();
        });
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) NetworkManager.invalidate(level);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        NetworkManager.invalidate(level);
    }

    // ------------------------------------------------------------------ interaction

    /**
     * Finds the piece of the bus at a point (in world coordinates). Facades win over parts, parts over the core; but a
     * part on the same side as a facade shows through it (the facade is a frame around the part's plate), so a point
     * in that hole is the part's: a terminal behind a facade still opens.
     */
    public static @Nullable Component pick(CableBusBlockEntity bus, BlockState state, Vec3 hit) {
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(bus.getBlockPos()));
        for (Direction d : Direction.values()) {
            if (bus.getFacade(d) == null || !contains(BusShapes.facade(d), local)) continue;
            Part covered = bus.getPart(d);
            if (covered != null && inHole(covered.type().plate(d), d, local)) return new Component(Component.Kind.PART, d);
            return new Component(Component.Kind.FACADE, d);
        }
        for (Map.Entry<Direction, Part> e : bus.parts().entrySet()) {
            if (contains(e.getValue().type().shape(e.getKey()), local)) return new Component(Component.Kind.PART, e.getKey());
        }
        if (bus.hasCore()) return new Component(Component.Kind.CORE, null);
        return null;
    }

    /** Whether a point on a facade on side {@code d} lies over a part's plate: within it across the face, at any depth. */
    private static boolean inHole(AABB plate, Direction d, Vec3 point) {
        AABB hole = plate.inflate(0.005);
        return switch (d.getAxis()) {
            case X -> point.y >= hole.minY && point.y <= hole.maxY && point.z >= hole.minZ && point.z <= hole.maxZ;
            case Y -> point.x >= hole.minX && point.x <= hole.maxX && point.z >= hole.minZ && point.z <= hole.maxZ;
            case Z -> point.x >= hole.minX && point.x <= hole.maxX && point.y >= hole.minY && point.y <= hole.maxY;
        };
    }

    private static boolean contains(VoxelShape shape, Vec3 point) {
        for (AABB box : shape.toAabbs()) {
            if (box.inflate(0.005).contains(point)) return true;
        }
        return false;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        // Let part, facade and cable items place themselves instead of opening a part's screen.
        if (stack.getItem() instanceof PartItem || stack.getItem() instanceof FacadeItem || stack.getItem() instanceof CableItem
                || stack.getItem() instanceof TerminalItem) {
            return InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CableBusBlockEntity bus)) return InteractionResult.PASS;
        Component c = pick(bus, state, hit.getLocation());
        if (c != null && c.kind() == Component.Kind.PART && c.side() != null) {
            Part part = bus.getPart(c.side());
            if (part != null && part.onUse(player)) return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * The item for the piece of the bus you are looking at (pick block). Other mods ask the same question to name
     * a neighbouring block (Mekanism's side configuration, for one): then nobody is aiming at the bus, so answer
     * with the part that faces a machine, rather than calling every part "Cable".
     */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        if (!(level.getBlockEntity(pos) instanceof CableBusBlockEntity bus)) return super.getCloneItemStack(level, pos, state, includeData, player);
        if (player != null) {
            HitResult ray = player.pick(player.blockInteractionRange(), 1.0f, false);
            if (ray instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK && bhr.getBlockPos().equals(pos)) {
                Component c = pick(bus, state, bhr.getLocation());
                if (c != null) {
                    ItemStack stack = switch (c.kind()) {
                        case CORE -> new ItemStack(dev.ironvault.setup.ModItems.CABLE.get());
                        case PART -> partItem(bus.getPart(c.side()));
                        case FACADE -> {
                            BlockState facade = bus.getFacade(c.side());
                            yield facade == null ? ItemStack.EMPTY : FacadeItem.create(facade);
                        }
                    };
                    if (!stack.isEmpty()) return stack;
                }
            }
        }
        Part fallback = null;
        for (Direction side : Direction.values()) {
            Part part = bus.getPart(side);
            if (part == null) continue;
            BlockPos neighbour = pos.relative(side);
            if (level.getBlockEntity(neighbour) != null && !(level.getBlockState(neighbour).getBlock() instanceof NetworkBlock)) {
                return partItem(part);
            }
            if (fallback == null) fallback = part;
        }
        if (fallback != null) return partItem(fallback);
        return new ItemStack(dev.ironvault.setup.ModItems.CABLE.get());
    }

    private static ItemStack partItem(@Nullable Part part) {
        return part == null ? ItemStack.EMPTY : new ItemStack(PartItem.itemFor(part.type()));
    }

    /** Breaking a bus with several pieces removes only the piece you are looking at. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack toolStack,
                                       boolean willHarvest, FluidState fluid) {
        if (level.getBlockEntity(pos) instanceof CableBusBlockEntity bus && bus.componentCount() > 1) {
            HitResult ray = player.pick(player.blockInteractionRange(), 1.0f, false);
            Component c = ray instanceof BlockHitResult bhr && bhr.getBlockPos().equals(pos) ? pick(bus, state, bhr.getLocation()) : null;
            if (c != null) {
                if (!level.isClientSide()) removeComponent(bus, c, level, pos, player);
                return false;
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, toolStack, willHarvest, fluid);
    }

    private static void removeComponent(CableBusBlockEntity bus, Component c, Level level, BlockPos pos, Player player) {
        boolean drop = !player.isCreative();
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        switch (c.kind()) {
            case CORE -> {
                bus.setCore(false);
                if (drop) Containers.dropItemStack(level, x, y, z, new ItemStack(dev.ironvault.setup.ModItems.CABLE.get()));
            }
            case PART -> {
                Part part = bus.removePart(c.side());
                if (part != null && (drop || part.hasContents())) part.drops().forEach(s -> Containers.dropItemStack(level, x, y, z, s));
            }
            case FACADE -> {
                BlockState facade = bus.getFacade(c.side());
                bus.setFacade(c.side(), null);
                if (facade != null && drop) Containers.dropItemStack(level, x, y, z, FacadeItem.create(facade));
            }
        }
    }
}
