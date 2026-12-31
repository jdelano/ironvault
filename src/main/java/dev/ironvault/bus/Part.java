package dev.ironvault.bus;

import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Something mounted on one side of a cable bus: a Chest Link, Storage Bus, Importer or Exporter.
 * A part works with the inventory (and, where it makes sense, the fluid tank) on the side it is mounted on.
 */
public abstract class Part {
    protected final CableBusBlockEntity host;
    protected final Direction side;
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache;
    private @Nullable BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> fluidCache;

    protected Part(CableBusBlockEntity host, Direction side) {
        this.host = host;
        this.side = side;
    }

    public abstract PartType type();

    public Direction side() {
        return side;
    }

    public @Nullable Level level() {
        return host.getLevel();
    }

    public BlockPos targetPos() {
        return host.getBlockPos().relative(side);
    }

    /** The item handler of the block this part faces, or null if there is none. */
    public @Nullable ResourceHandler<ItemResource> target() {
        if (!(host.getLevel() instanceof ServerLevel level) || host.isRemoved()) return null;
        if (level.getBlockState(targetPos()).getBlock() instanceof NetworkBlock) return null;
        if (cache == null) cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, targetPos(), side.getOpposite(),
                () -> !host.isRemoved(), this::targetChanged);
        return cache.getCapability();
    }

    /** The fluid handler of the block this part faces (a tank, a cauldron), or null if there is none. */
    public @Nullable ResourceHandler<FluidResource> fluidTarget() {
        if (!(host.getLevel() instanceof ServerLevel level) || host.isRemoved()) return null;
        if (level.getBlockState(targetPos()).getBlock() instanceof NetworkBlock) return null;
        if (fluidCache == null) fluidCache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, targetPos(), side.getOpposite(),
                () -> !host.isRemoved(), this::targetChanged);
        return fluidCache.getCapability();
    }

    /** The Mekanism chemical tanks of the block this part faces, or null (always null without Mekanism). */
    public dev.ironvault.storage.@Nullable ChemicalHandler chemicalTarget() {
        if (!(host.getLevel() instanceof ServerLevel level) || host.isRemoved() || !dev.ironvault.storage.Chemicals.available()) return null;
        if (level.getBlockState(targetPos()).getBlock() instanceof NetworkBlock) return null;
        return dev.ironvault.storage.Chemicals.block(level, targetPos(), side.getOpposite());
    }

    public @Nullable StorageNetwork network() {
        Level level = host.getLevel();
        return level == null ? null : NetworkManager.get(level, host.getBlockPos());
    }

    public void serverTick() {
    }

    public int energyUpkeep() {
        return 1;
    }

    /** Redstone power the part gives off on its side (0 to 15). */
    public int signal() {
        return 0;
    }

    /** Power that also reaches through the block it faces, as a lever's does (strong power). */
    public int directSignal() {
        return signal();
    }

    /** Whether the part draws its "on" model (such as a lit Level Emitter). */
    public boolean lit() {
        return false;
    }

    public void provideStorages(Consumer<ItemStorage> consumer) {
    }

    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
    }

    public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
    }

    /** Right-click with an empty hand. Return true if handled. */
    public boolean onUse(Player player) {
        return false;
    }

    /** Takes in what the item it was placed from carries (a Pattern Provider's patterns). */
    public void applyItem(ItemStack stack) {
    }

    /** Whether removing it in creative should still drop it, for what it holds. */
    public boolean hasContents() {
        return false;
    }

    /** Items dropped when the part is removed: the part itself plus anything stored in it. */
    public List<ItemStack> drops() {
        List<ItemStack> list = new ArrayList<>();
        list.add(new ItemStack(PartItem.itemFor(type())));
        return list;
    }

    public void save(ValueOutput output) {
    }

    public void load(ValueInput input) {
    }

    protected void setChanged() {
        host.setChanged();
    }

    /**
     * The block this part faces may have changed (placed, broken, or its handlers swapped), as its capability caches
     * report. Parts that offer that block as storage tell the network.
     */
    protected void targetChanged() {
    }

    /**
     * When a part on a countdown should first act, from 1 to {@code interval} ticks: spread by where it is, so a base's
     * parts (all starting their countdowns together when the world loads) don't all act on the same tick.
     */
    protected int firstCountdown(int interval) {
        int spread = Long.hashCode(host.getBlockPos().asLong()) * 31 + side.ordinal();
        return 1 + Math.floorMod(spread, Math.max(1, interval));
    }

    /** Tells the network this part is on that the storages it offers changed. */
    protected void storagesChanged() {
        StorageNetwork.storagesChanged(host.getLevel(), host.getBlockPos());
    }

    public boolean stillValid(Player player) {
        return !host.isRemoved() && host.getPart(side) == this
                && player.distanceToSqr(host.getBlockPos().getCenter()) <= 64.0;
    }
}
