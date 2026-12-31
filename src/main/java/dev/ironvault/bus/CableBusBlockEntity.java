package dev.ironvault.bus;

import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageProvider;
import dev.ironvault.setup.ModBlockEntities;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/**
 * A cable bus: an optional cable core plus up to one part and one facade on each side.
 * Placing a part against a chest creates a bus with no core, so the part only takes up a thin plate.
 */
public class CableBusBlockEntity extends BlockEntity implements StorageProvider, PowerConsumer {
    /** What the client-side model needs to draw this bus. */
    public record RenderState(boolean core, Map<Direction, PartType> parts, Map<Direction, BlockState> facades, int lit) {
        /** Whether the part on {@code side} draws its "on" model. */
        public boolean isLit(Direction side) {
            return (lit & 1 << side.ordinal()) != 0;
        }
    }

    public static final ModelProperty<RenderState> RENDER_STATE = new ModelProperty<>();

    private boolean core = true;
    /** Neighbouring cables' arms toward this bus, and its own arms, were checked since it loaded. */
    private boolean neighboursChecked;
    /**
     * Loaded from a save made before parts without a cable joined only through the block they're mounted on. Back then
     * such a part joined through every side, so on its first tick it gets the cable it was relying on.
     */
    private boolean oldConnections;
    private final EnumMap<Direction, Part> parts = new EnumMap<>(Direction.class);
    private final EnumMap<Direction, BlockState> facades = new EnumMap<>(Direction.class);
    private @Nullable VoxelShape shapeCache;

    public CableBusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABLE_BUS.get(), pos, state);
    }
    /** Removed (broken, replaced, or its chunk unloaded): the network stops using what it offered at once. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        dev.ironvault.network.StorageNetwork.storagesChanged(level, worldPosition);
    }


    // ------------------------------------------------------------------ contents

    public boolean hasCore() {
        return core;
    }

    public @Nullable Part getPart(Direction side) {
        return parts.get(side);
    }

    public Map<Direction, Part> parts() {
        return Collections.unmodifiableMap(parts);
    }

    public @Nullable BlockState getFacade(Direction side) {
        return facades.get(side);
    }

    public boolean isEmpty() {
        return !core && parts.isEmpty() && facades.isEmpty();
    }

    /** Number of separately removable pieces: the core, each part, each facade. */
    public int componentCount() {
        return (core ? 1 : 0) + parts.size() + facades.size();
    }

    public void setCore(boolean core) {
        if (this.core == core) return;
        this.core = core;
        changed(true);
        if (level != null) CableBusBlock.refreshNeighbours(level, worldPosition);
    }

    public boolean canAddPart(Direction side) {
        return !parts.containsKey(side);
    }

    public Part addPart(Direction side, PartType type) {
        Part part = type.create(this, side);
        parts.put(side, part);
        changed(true);
        setTicking(true);
        return part;
    }

    /** Starts or stops the bus being ticked (see {@link CableBusBlock#TICKING}), without telling the blocks around. */
    private void setTicking(boolean on) {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(CableBusBlock.TICKING) || state.getValue(CableBusBlock.TICKING) == on) return;
        level.setBlock(worldPosition, state.setValue(CableBusBlock.TICKING, on),
                net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
    }

    public @Nullable Part removePart(Direction side) {
        Part part = parts.remove(side);
        if (part != null) {
            changed(true);
            if (part.signal() > 0) updateRedstone(side);
        }
        return part;
    }

    /** Redstone power given off toward {@code side} by the part there. */
    public int signal(Direction side) {
        Part part = parts.get(side);
        return part == null ? 0 : part.signal();
    }

    /** Strong redstone power given off toward {@code side} by the part there. */
    public int directSignal(Direction side) {
        Part part = parts.get(side);
        return part == null ? 0 : part.directSignal();
    }

    /**
     * What a part shows changed but not its shape (a monitor's item or amount): saved, and sent to players nearby. Their
     * copy redraws without rebuilding the block's model (see {@link #loadAdditional}).
     */
    public void partDisplayChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    /** Whether a Storage or Conversion Monitor is mounted here, for the renderer to skip plain cables quickly. */
    public boolean hasMonitor() {
        for (Part part : parts.values()) if (part instanceof StorageMonitorPart) return true;
        return false;
    }

    public java.util.Collection<Part> partList() {
        return parts.values();
    }

    /** A part's redstone output changed: redraw it and tell the blocks it powers. */
    public void signalChanged(Direction side) {
        setChanged();
        if (level == null) return;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        updateRedstone(side);
    }

    private void updateRedstone(Direction side) {
        if (level == null || level.isClientSide()) return;
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(worldPosition.relative(side), getBlockState().getBlock());
    }

    public boolean canAddFacade(Direction side) {
        return !facades.containsKey(side);
    }

    public void setFacade(Direction side, @Nullable BlockState state) {
        if (state == null) facades.remove(side);
        else facades.put(side, state);
        changed(false);
    }

    /**
     * Saves, re-syncs to clients, and (if the network shape changed) refreshes the network. The shape changed too, so
     * the blocks around are told: a ladder or torch held up by a facade that's gone drops.
     */
    private void changed(boolean networkChanged) {
        shapeCache = null;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            if (!level.isClientSide()) getBlockState().updateNeighbourShapes(level, worldPosition, net.minecraft.world.level.block.Block.UPDATE_ALL);
            if (networkChanged) NetworkManager.invalidate(level);
            if (level.isClientSide()) requestModelDataUpdate();
        }
    }

    // ------------------------------------------------------------------ behaviour

    /** Whether a network block touches this bus on a side with no part (where only a cable would join it). */
    private boolean joinedElsewhere() {
        if (level == null) return false;
        for (Direction dir : Direction.values()) {
            if (parts.containsKey(dir)) continue;
            BlockPos next = worldPosition.relative(dir);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof dev.ironvault.network.NetworkBlock) return true;
        }
        return false;
    }

    public void serverTick() {
        if (!neighboursChecked) {
            // Worlds from before 0.5.0-beta.8 may have cables reaching for a part that has no cable of its own
            neighboursChecked = true;
            if (!core && level != null) CableBusBlock.refreshNeighbours(level, worldPosition);
            if (level != null) CableBusBlock.refreshArms(level, worldPosition);
        }
        if (oldConnections) {
            oldConnections = false;
            if (!core && joinedElsewhere()) setCore(true);
            setChanged();
        }
        if (parts.isEmpty()) {
            // Nothing to tick: stop being ticked until a part is added
            setTicking(false);
            return;
        }
        for (Part part : List.copyOf(parts.values())) {
            long t = dev.ironvault.TickProfiler.begin();
            part.serverTick();
            dev.ironvault.TickProfiler.end(part.type(), t);
        }
    }

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        for (Part part : parts.values()) part.provideStorages(consumer);
    }

    @Override
    public void provideFluidStorages(Consumer<dev.ironvault.network.FluidStorage> consumer) {
        for (Part part : parts.values()) part.provideFluidStorages(consumer);
    }

    @Override
    public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
        for (Part part : parts.values()) part.provideChemicalStorages(consumer);
    }

    @Override
    public int energyUpkeep() {
        int total = 0;
        for (Part part : parts.values()) total += part.energyUpkeep();
        return total;
    }

    /** Everything this bus drops when broken: the cable, every part with its contents, every facade. */
    public List<ItemStack> allDrops() {
        List<ItemStack> drops = new ArrayList<>();
        if (core) drops.add(new ItemStack(dev.ironvault.setup.ModItems.CABLE.get()));
        for (Part part : parts.values()) drops.addAll(part.drops());
        for (BlockState facade : facades.values()) drops.add(FacadeItem.create(facade));
        return drops;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            for (ItemStack stack : allDrops()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        }
    }

    public VoxelShape getShape(BlockState state) {
        if (shapeCache != null) return shapeCache;
        VoxelShape shape = Shapes.empty();
        if (core) {
            shape = BusShapes.CORE;
            for (Direction d : Direction.values()) {
                if (CableBusBlock.isConnected(state, d) && !parts.containsKey(d)) shape = Shapes.or(shape, BusShapes.arm(d));
            }
        }
        for (Map.Entry<Direction, Part> e : parts.entrySet()) shape = Shapes.or(shape, e.getValue().type().shape(e.getKey()));
        for (Direction d : facades.keySet()) shape = Shapes.or(shape, BusShapes.facade(d));
        if (shape.isEmpty()) shape = BusShapes.CORE;
        shapeCache = shape;
        return shape;
    }

    // ------------------------------------------------------------------ save / sync

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("core", core);
        output.putInt("connections", 2);
        ValueOutput.ValueOutputList list = output.childrenList("parts");
        for (Map.Entry<Direction, Part> e : parts.entrySet()) {
            ValueOutput child = list.addChild();
            child.putString("side", e.getKey().getSerializedName());
            child.putString("type", e.getValue().type().id());
            e.getValue().save(child.child("data"));
        }
        ValueOutput.ValueOutputList facadeList = output.childrenList("facades");
        for (Map.Entry<Direction, BlockState> e : facades.entrySet()) {
            ValueOutput child = facadeList.addChild();
            child.putString("side", e.getKey().getSerializedName());
            child.store("state", BlockState.CODEC, e.getValue());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // On a client, what the model shows before: an update that leaves it alone (a monitor's amount) needs no rebuild
        RenderState shownBefore = level != null && level.isClientSide() ? renderState() : null;
        core = input.getBooleanOr("core", true);
        oldConnections = input.getIntOr("connections", 1) < 2;
        EnumMap<Direction, Part> loaded = new EnumMap<>(Direction.class);
        for (ValueInput child : input.childrenListOrEmpty("parts")) {
            Direction side = Direction.byName(child.getStringOr("side", ""));
            PartType type = PartType.byId(child.getStringOr("type", ""));
            if (side == null || type == null) continue;
            // Keep existing part objects when re-syncing on the client, so open screens stay valid.
            Part part = parts.get(side);
            if (part == null || part.type() != type) part = type.create(this, side);
            part.load(child.childOrEmpty("data"));
            loaded.put(side, part);
        }
        parts.clear();
        parts.putAll(loaded);
        facades.clear();
        for (ValueInput child : input.childrenListOrEmpty("facades")) {
            Direction side = Direction.byName(child.getStringOr("side", ""));
            child.read("state", BlockState.CODEC).ifPresent(s -> {
                if (side != null) facades.put(side, s);
            });
        }
        shapeCache = null;
        dev.ironvault.network.StorageNetwork.storagesChanged(level, worldPosition);
        if (!parts.isEmpty()) setTicking(true);
        if (level != null && level.isClientSide() && !renderState().equals(shownBefore)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(RENDER_STATE, renderState()).build();
    }

    private RenderState renderState() {
        Map<Direction, PartType> partTypes = new EnumMap<>(Direction.class);
        int lit = 0;
        for (Map.Entry<Direction, Part> e : parts.entrySet()) {
            partTypes.put(e.getKey(), e.getValue().type());
            if (e.getValue().lit()) lit |= 1 << e.getKey().ordinal();
        }
        return new RenderState(core, partTypes, new EnumMap<>(facades), lit);
    }
}
