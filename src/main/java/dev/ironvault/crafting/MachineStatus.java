package dev.ironvault.crafting;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * What a machine working on a crafting job is up to, for the Crafting Status Terminal, so nobody has to walk
 * over to it. Furnaces, smokers and blast furnaces say exactly how far along they are, how much fuel they
 * have and how long they'll take; other machines have no common way to tell, so for them it's what of the
 * job's inputs they still hold and how much of the result is ready to collect.
 *
 * @param icon      the machine's item, for its picture and name (empty if unknown)
 * @param progress  the item being worked on, in thousandths, or -1 if unknown
 * @param ticksLeft until the machine has worked through what it holds, or -1 if unknown
 * @param input     what it holds of the job's inputs (empty if none or unknown)
 * @param queued    how many of those items it holds, or -1 if unknown (e.g. only fluids)
 * @param ready     how much of the result is waiting in the machine to be collected
 * @param fuelCount fuel items in a furnace's fuel slot, or -1 for machines without one
 * @param fuelShort a furnace hasn't enough fuel to finish what it holds
 */
public record MachineStatus(GlobalPos pos, ItemResource icon, int state, int progress, int ticksLeft, ItemResource input,
                            long queued, Resource output, long ready, ItemResource fuel, int fuelCount, boolean fuelShort) {
    public static final int WORKING = 0;
    /** Holds none of the job's inputs: done, or waiting to be collected from. */
    public static final int IDLE = 1;
    public static final int NO_FUEL = 2;
    public static final int OUTPUT_FULL = 3;
    public static final int UNLOADED = 4;
    /** Nothing there any more (broken or replaced). */
    public static final int MISSING = 5;

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineStatus> STREAM_CODEC = StreamCodec.of((buf, m) -> {
        GlobalPos.STREAM_CODEC.encode(buf, m.pos);
        ItemResource.STREAM_CODEC.encode(buf, m.icon);
        buf.writeVarInt(m.state);
        buf.writeVarInt(m.progress);
        buf.writeVarInt(m.ticksLeft);
        ItemResource.STREAM_CODEC.encode(buf, m.input);
        buf.writeVarLong(m.queued);
        Resources.STREAM_CODEC.encode(buf, m.output);
        buf.writeVarLong(m.ready);
        ItemResource.STREAM_CODEC.encode(buf, m.fuel);
        buf.writeVarInt(m.fuelCount);
        buf.writeBoolean(m.fuelShort);
    }, buf -> new MachineStatus(GlobalPos.STREAM_CODEC.decode(buf), ItemResource.STREAM_CODEC.decode(buf), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), ItemResource.STREAM_CODEC.decode(buf), buf.readVarLong(),
            Resources.STREAM_CODEC.decode(buf), buf.readVarLong(), ItemResource.STREAM_CODEC.decode(buf), buf.readVarInt(),
            buf.readBoolean()));

    /** A machine that can't finish without the player's help. */
    public boolean problem() {
        return state == NO_FUEL || state == OUTPUT_FULL || state == UNLOADED || state == MISSING;
    }

    /** A furnace that is cooking but will run out of fuel before it's done. */
    public boolean lowOnFuel() {
        return state == WORKING && fuelShort;
    }

    /** Which machine a job's row should name: problems first, then one running low on fuel, then working ones. */
    public int severity() {
        return switch (state) {
            case NO_FUEL -> 6;
            case OUTPUT_FULL -> 5;
            case MISSING -> 4;
            case UNLOADED -> 3;
            case WORKING -> fuelShort ? 2 : 1;
            default -> 0;
        };
    }

    public boolean isFurnace() {
        return fuelCount >= 0;
    }

    /** What a look at a machine found, and how much of the step's main output it has under way. */
    public record Inspection(MachineStatus status, double underWay) {
    }

    /** Looks at the machine at {@code pos}, which is processing {@code pattern} for a job. Never loads a chunk. */
    public static Inspection inspect(MinecraftServer server, GlobalPos pos, PatternData pattern) {
        Resource output = pattern.mainOutput();
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null || !level.isLoaded(pos.pos())) return new Inspection(simple(pos, ItemResource.EMPTY, UNLOADED, output), 0);
        BlockState state = level.getBlockState(pos.pos());
        ItemResource icon = state.isAir() ? ItemResource.EMPTY : ItemResource.of(state.getBlock());
        BlockEntity be = level.getBlockEntity(pos.pos());
        if (be instanceof AbstractFurnaceBlockEntity furnace) return furnace(level, pos, icon, furnace, output);
        // A Level Emitter giving its signal for the job: whatever it runs isn't known, so it's just working
        if (be instanceof dev.ironvault.bus.CableBusBlockEntity bus) {
            for (dev.ironvault.bus.Part part : bus.parts().values()) {
                if (part instanceof dev.ironvault.bus.LevelEmitterPart emitter && pattern.equals(emitter.craftPattern())) {
                    return new Inspection(simple(pos, ItemResource.of(dev.ironvault.setup.ModItems.LEVEL_EMITTER.get()), WORKING, output), 0);
                }
            }
        }

        // Any other machine: what it holds of the job's inputs, and the result waiting in it
        Map<Resource, Long> items = contents(level, pos.pos(), Capabilities.Item.BLOCK);
        Map<Resource, Long> fluids = contents(level, pos.pos(), Capabilities.Fluid.BLOCK);
        if (be == null && items == null && fluids == null) return new Inspection(simple(pos, icon, MISSING, output), 0);
        Map<Resource, Long> held = new HashMap<>();
        if (items != null) held.putAll(items);
        if (fluids != null) held.putAll(fluids);
        ItemResource input = ItemResource.EMPTY;
        long queued = 0;
        boolean holdsInputs = false;
        for (Resource ingredient : pattern.ingredients().keySet()) {
            long amount = held.getOrDefault(ingredient, 0L);
            if (amount <= 0 || ingredient.equals(output)) continue;
            holdsInputs = true;
            if (ingredient instanceof ItemResource item) {
                if (input.isEmpty()) input = item;
                queued += amount;
            }
        }
        boolean unseen = items == null && fluids == null;
        if (holdsInputs && queued == 0 || unseen) queued = -1;
        long ready = held.getOrDefault(output, 0L);
        int machineState = holdsInputs || unseen ? WORKING : IDLE;
        MachineStatus status = new MachineStatus(pos, icon, machineState, -1, -1, input, queued, output, ready,
                ItemResource.EMPTY, -1, false);
        return new Inspection(status, ready);
    }

    private static MachineStatus simple(GlobalPos pos, ItemResource icon, int state, Resource output) {
        return new MachineStatus(pos, icon, state, -1, -1, ItemResource.EMPTY, 0, output, 0, ItemResource.EMPTY, -1, false);
    }

    private static Inspection furnace(ServerLevel level, GlobalPos pos, ItemResource icon, AbstractFurnaceBlockEntity furnace,
                                      Resource output) {
        ItemStack in = furnace.getItem(0);
        ItemStack fuel = furnace.getItem(1);
        ItemStack result = furnace.getItem(2);
        ContainerData data = furnace.dataAccess;
        int litLeft = data.get(0);
        int timer = data.get(2);
        int total = data.get(3);
        boolean lit = litLeft > 0;
        long ready = !result.isEmpty() && ItemResource.of(result).equals(output) ? result.getCount() : 0;
        int state;
        if (in.isEmpty()) state = IDLE;
        else if (!result.isEmpty() && result.getCount() >= result.getMaxStackSize()) state = OUTPUT_FULL;
        else if (!lit && fuel.isEmpty()) state = NO_FUEL;
        else state = WORKING;
        int progress = -1;
        int ticksLeft = -1;
        boolean fuelShort = false;
        if (!in.isEmpty() && total > 0) {
            progress = Math.min(1000, timer * 1000 / total);
            long left = Math.max(0, (long) in.getCount() * total - timer);
            int burn = fuel.isEmpty() ? 0 : fuel.getBurnTime(PatternProviderLogic.cookingType(furnace), level.fuelValues());
            fuelShort = (long) litLeft + (long) fuel.getCount() * burn < left;
            if (state == WORKING) ticksLeft = (int) Math.min(Integer.MAX_VALUE, left);
        }
        // One result per cook: the part-cooked item counts for as much as it has cooked
        double underWay = ready + (state == WORKING && progress > 0 ? progress / 1000.0 : 0);
        MachineStatus status = new MachineStatus(pos, icon, state, progress, ticksLeft, in.isEmpty() ? ItemResource.EMPTY : ItemResource.of(in),
                in.getCount(), output, ready, fuel.isEmpty() ? ItemResource.EMPTY : ItemResource.of(fuel), fuel.getCount(), fuelShort);
        return new Inspection(status, underWay);
    }

    /**
     * Everything a block's handlers show, by resource. Machines that show different slots on different faces
     * are looked at from each face, counting each resource at most once (its largest amount on any face).
     */
    private static <T extends Resource> @Nullable Map<Resource, Long> contents(ServerLevel level, BlockPos pos,
                                                                              BlockCapability<ResourceHandler<T>, @Nullable Direction> capability) {
        ResourceHandler<T> all = level.getCapability(capability, pos, null);
        if (all != null) return tally(all, new HashMap<>());
        Map<Resource, Long> found = null;
        for (Direction face : Direction.values()) {
            ResourceHandler<T> handler = level.getCapability(capability, pos, face);
            if (handler == null) continue;
            Map<Resource, Long> faceContents = tally(handler, new HashMap<>());
            if (found == null) found = new HashMap<>();
            for (Map.Entry<Resource, Long> e : faceContents.entrySet()) found.merge(e.getKey(), e.getValue(), Math::max);
        }
        return found;
    }

    private static <T extends Resource> Map<Resource, Long> tally(ResourceHandler<T> handler, Map<Resource, Long> into) {
        for (int slot = 0; slot < handler.size(); slot++) {
            T res = handler.getResource(slot);
            if (res.isEmpty()) continue;
            into.merge(res, handler.getAmountAsLong(slot), Long::sum);
        }
        return into;
    }
}
