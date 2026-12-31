package dev.ironvault.network;

import dev.ironvault.Config;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.storage.InventoryStorage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * One connected group of network blocks. Items and fluids are stored side by side; fluid amounts are in millibuckets.
 * <p>
 * The lists of storages are kept between operations: a storage reads its disk or chest live, so only the set of storages
 * and their order need rebuilding, and that happens only when something changes them (see {@link #storagesChanged()}):
 * a disk going in or out, a priority, filter or Storage Bus target changing, power turning on or off, or a device
 * loading, unloading or being replaced. The block entities on the network, and its Autocrafters, are kept for one game
 * tick.
 */
public class StorageNetwork {
    /** Where the network was first found; it keeps the game clock for power. */
    private final ServerLevel level;
    /** Every block in the network, by level (wireless links can reach other dimensions). */
    private final Map<ServerLevel, Set<BlockPos>> members;
    private boolean valid = true;

    private static final int RESTART_BUFFER_TICKS = 20;

    private long lastPowerTick = Long.MIN_VALUE;
    private boolean powered;
    private int upkeep;
    private long storedEnergy;
    private long energyCapacity;
    private List<PowerCellBlockEntity> cells = List.of();
    /** Autocrafters working on their own: the FE they hold keeps the network up when nothing else can. */
    private List<dev.ironvault.crafting.AutocrafterBlockEntity> crafterSources = List.of();
    private boolean creativePower;
    /** The FE disks in the network's drives, as of this tick. */
    private dev.ironvault.storage.EnergyPool energyDisks = dev.ironvault.storage.EnergyPool.EMPTY;
    private long lastSupplyTick = Long.MIN_VALUE;

    /** A network block across a Ferrite Bead from this network. */
    public record Link(ServerLevel level, BlockPos pos) {
    }

    /** Network blocks across Ferrite Beads: their networks and this one share power. */
    private final List<Link> beadLinks;

    // Kept lists (see the class comment)
    private @Nullable List<BlockEntity> blockEntityList;
    private List<BlockEntity> deviceList = List.of();
    private long walkCheckedAt = Long.MIN_VALUE;
    private long walkedAt = Long.MIN_VALUE;
    /** Members that weren't loaded at the last walk. */
    private int unloadedMembers;
    /** The network's patterns, kept until one changes (see {@link #patternsChanged()}). */
    private @Nullable Map<Resource, List<dev.ironvault.crafting.PatternData>> patternCache;
    private boolean patternsPowered;
    private long keptCheckedAt = Long.MIN_VALUE;
    private List<dev.ironvault.crafting.AutocrafterBlockEntity> autocrafterList = List.of();
    /** Sums up which storage providers {@link #blockEntityList} holds. */
    private long providerPrint;
    private @Nullable List<ItemStorage> itemStorages;
    private @Nullable List<FluidStorage> fluidStorageList;
    private @Nullable List<ChemicalStorage> chemicalStorageList;
    /** What each kept list holds (see {@link ContentIndex}). */
    private @Nullable ContentIndex<ItemResource> itemIndex;
    private @Nullable ContentIndex<FluidResource> fluidIndex;
    private @Nullable ContentIndex<dev.ironvault.storage.ChemicalResource> chemicalIndex;
    /** The power state and providers the kept storage lists were gathered with. */
    private boolean storagesPowered;
    private long storagesPrint;
    /** The block entities that gave the kept storages, to drop them as soon as one is gone. */
    private final List<BlockEntity> storageSources = new ArrayList<>();
    private long queuedAt = Long.MIN_VALUE;
    private boolean queuedJobs;
    /** How many times this network gathered a storage list, for tests. */
    private long gathers;

    StorageNetwork(ServerLevel level, Map<ServerLevel, Set<BlockPos>> members, List<Link> beadLinks) {
        this.level = level;
        this.members = members;
        this.beadLinks = List.copyOf(beadLinks);
    }

    /** The one storage of a network with no blocks (a Portable Vault's disk); null for a network of blocks. */
    private @Nullable StorageProvider portable;

    /**
     * A network with no blocks whose only storage is {@code provider}: what a Portable Vault's terminal works on while
     * its window is open. It needs no power, has no Autocrafters, and is nobody's but its holder's. Call
     * {@link #release()} when done with it.
     */
    public static StorageNetwork portable(ServerLevel level, StorageProvider provider) {
        StorageNetwork network = new StorageNetwork(level, Map.of(), List.of());
        network.portable = provider;
        return network;
    }

    public boolean isPortable() {
        return portable != null;
    }

    /** Stops a portable network's indices following its disk. */
    public void release() {
        invalidate();
    }

    /**
     * The other networks this one shares power with: across its Ferrite Beads, and across theirs, and so on (the beads
     * a network has are found when it's built, from both sides).
     */
    public List<StorageNetwork> powerPartners() {
        if (beadLinks.isEmpty()) return List.of();
        List<StorageNetwork> found = new ArrayList<>();
        Set<StorageNetwork> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        seen.add(this);
        ArrayDeque<StorageNetwork> queue = new ArrayDeque<>();
        queue.add(this);
        while (!queue.isEmpty() && found.size() < 64) {
            for (Link link : queue.poll().beadLinks) {
                if (!link.level().isLoaded(link.pos())) continue;
                StorageNetwork other = NetworkManager.get(link.level(), link.pos());
                if (other == null || !seen.add(other)) continue;
                found.add(other);
                queue.add(other);
            }
        }
        return found;
    }

    /**
     * The block entities of every loaded block in the network, whichever level they are in (not to be changed). Kept
     * between ticks: looked through again only when one of them is removed (broken, replaced, its chunk unloaded), and
     * every second while some of the network's blocks aren't loaded (to pick them up when they load).
     */
    public List<BlockEntity> blockEntities() {
        if (!valid) return walkMembers();
        refreshWalk();
        return blockEntityList;
    }

    /** The block entities that do anything: all but plain cables (a cable with no parts). */
    private List<BlockEntity> devices() {
        if (!valid) {
            List<BlockEntity> list = new ArrayList<>();
            for (BlockEntity be : walkMembers()) if (!isPlainCable(be)) list.add(be);
            return list;
        }
        refreshWalk();
        return deviceList;
    }

    private static boolean isPlainCable(BlockEntity be) {
        return be instanceof dev.ironvault.bus.CableBusBlockEntity bus && bus.parts().isEmpty();
    }

    private void refreshWalk() {
        long now = level.getGameTime();
        if (blockEntityList != null && walkCheckedAt == now) return;
        walkCheckedAt = now;
        boolean walk = blockEntityList == null || unloadedMembers > 0 && now - walkedAt >= 20;
        if (!walk) {
            for (int i = 0, n = blockEntityList.size(); i < n; i++) {
                if (blockEntityList.get(i).isRemoved()) {
                    walk = true;
                    break;
                }
            }
        }
        if (!walk) return;
        long profile = dev.ironvault.TickProfiler.begin();
        int[] unloaded = {0};
        List<BlockEntity> list = new ArrayList<>();
        members.forEach((memberLevel, positions) -> {
            for (BlockPos pos : positions) {
                if (!memberLevel.isLoaded(pos)) {
                    unloaded[0]++;
                    continue;
                }
                BlockEntity be = memberLevel.getBlockEntity(pos);
                if (be != null && !be.isRemoved()) list.add(be);
            }
        });
        List<BlockEntity> devices = new ArrayList<>();
        List<dev.ironvault.crafting.AutocrafterBlockEntity> crafters = new ArrayList<>();
        // Which storage providers are here: one loading, unloading or being replaced changes the storages
        long print = list.size();
        for (BlockEntity be : list) {
            if (isPlainCable(be)) continue;
            devices.add(be);
            if (be instanceof StorageProvider) print += it.unimi.dsi.fastutil.HashCommon.mix((long) System.identityHashCode(be));
            if (be instanceof dev.ironvault.crafting.AutocrafterBlockEntity a && !a.isStandalone()) crafters.add(a);
        }
        blockEntityList = java.util.Collections.unmodifiableList(list);
        deviceList = devices;
        autocrafterList = java.util.Collections.unmodifiableList(crafters);
        providerPrint = print;
        unloadedMembers = unloaded[0];
        walkedAt = now;
        patternCache = null;
        dev.ironvault.TickProfiler.end("network: listing its blocks (when they change)", profile);
    }

    private List<BlockEntity> walkMembers() {
        List<BlockEntity> list = new ArrayList<>();
        members.forEach((memberLevel, positions) -> {
            for (BlockPos pos : positions) {
                if (!memberLevel.isLoaded(pos)) continue;
                BlockEntity be = memberLevel.getBlockEntity(pos);
                if (be != null && !be.isRemoved()) list.add(be);
            }
        });
        return java.util.Collections.unmodifiableList(list);
    }

    /** Every block in the network, loaded or not, with the level it is in. */
    public void forEachMember(java.util.function.BiConsumer<ServerLevel, BlockPos> out) {
        members.forEach((memberLevel, positions) -> positions.forEach(pos -> out.accept(memberLevel, pos)));
    }

    /** How many blocks the network spans. */
    public int size() {
        int n = 0;
        for (Set<BlockPos> positions : members.values()) n += positions.size();
        return n;
    }

    public boolean contains(Level at, BlockPos pos) {
        Set<BlockPos> positions = at instanceof ServerLevel s ? members.get(s) : null;
        return positions != null && positions.contains(pos);
    }

    // ------------------------------------------------------------------ power

    /**
     * Charges this tick's upkeep to the network's Power Cells (at most once per game tick, however
     * many times it is called), to its FE disks when the cells run short, and last to the FE of Autocrafters on it that
     * work on their own (a network behind an Autocrafter, powered through an Interface): the network stays up before any
     * machine gets power. With too little stored energy the network goes offline.
     */
    public void updatePower() {
        long now = level.getGameTime();
        if (now == lastPowerTick) return;
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            updatePowerNow(now);
        } finally {
            dev.ironvault.TickProfiler.end("network: power upkeep (in the block that asked first)", profile);
        }
    }

    private void updatePowerNow(long now) {
        boolean fresh = lastPowerTick == Long.MIN_VALUE;
        lastPowerTick = now;
        int cost = 0;
        long stored = 0;
        long capacity = 0;
        boolean creative = false;
        List<PowerCellBlockEntity> cells = new ArrayList<>();
        List<dev.ironvault.storage.DiskEnergy> disks = new ArrayList<>();
        List<dev.ironvault.crafting.AutocrafterBlockEntity> crafters = new ArrayList<>();
        long crafterEnergy = 0;
        for (BlockEntity be : devices()) {
            if (be instanceof PowerConsumer consumer) cost += consumer.energyUpkeep();
            if (be instanceof dev.ironvault.crafting.AutocrafterBlockEntity a && a.isStandalone()) {
                crafters.add(a);
                crafterEnergy += a.standaloneEnergy().getAmountAsLong();
            }
            if (be instanceof dev.ironvault.block.entity.DiskDriveBlockEntity drive) drive.provideEnergyDisks(disks::add);
            if (be instanceof PowerCellBlockEntity cell) {
                if (cell.isCreative()) {
                    // Unlimited, and kept out of the totals so they still describe the real cells.
                    creative = true;
                    continue;
                }
                cells.add(cell);
                stored += cell.getEnergy();
                capacity += PowerCellBlockEntity.CAPACITY;
            }
        }
        // Networks across Ferrite Beads lend what they hold: their cells, FE disks and standalone Autocrafters, after this
        // network's own (a Creative Power Cell there runs this one free too)
        List<PowerCellBlockEntity> sharedCells = new ArrayList<>();
        List<dev.ironvault.storage.DiskEnergy> sharedDiskList = new ArrayList<>();
        long sharedStored = 0;
        for (StorageNetwork partner : powerPartners()) {
            for (BlockEntity be : partner.devices()) {
                if (be instanceof dev.ironvault.crafting.AutocrafterBlockEntity a && a.isStandalone()) {
                    crafters.add(a);
                    crafterEnergy += a.standaloneEnergy().getAmountAsLong();
                }
                if (be instanceof dev.ironvault.block.entity.DiskDriveBlockEntity drive) drive.provideEnergyDisks(sharedDiskList::add);
                if (be instanceof PowerCellBlockEntity cell) {
                    if (cell.isCreative()) {
                        creative = true;
                    } else {
                        sharedCells.add(cell);
                        sharedStored += cell.getEnergy();
                    }
                }
            }
        }
        dev.ironvault.storage.EnergyPool sharedDisks = sharedDiskList.isEmpty() ? dev.ironvault.storage.EnergyPool.EMPTY
                : new dev.ironvault.storage.EnergyPool(sharedDiskList);
        upkeep = cost;
        energyCapacity = capacity;
        this.cells = cells;
        crafterSources = crafters;
        creativePower = creative;
        energyDisks = disks.isEmpty() ? dev.ironvault.storage.EnergyPool.EMPTY : new dev.ironvault.storage.EnergyPool(disks);
        long diskEnergy = energyDisks.getAmountAsLong();
        if (fresh) {
            // Networks are rebuilt whenever any network block in the level changes. The cells remember whether
            // their network was running, so a rebuild neither stops a running network nor skips the restart wait.
            for (PowerCellBlockEntity cell : cells) powered |= cell.networkRunning();
        }
        long available = stored + diskEnergy + crafterEnergy + sharedStored + sharedDisks.getAmountAsLong();
        if (!Config.requirePower() || cost == 0 || creative) {
            // Networks whose devices cost nothing (e.g. a lone Vault Chest) run without a Power Cell,
            // and a Creative Power Cell runs any network for free (and keeps its FE disks full).
            powered = true;
            if (creative) energyDisks.fill();
        } else if ((cells.isEmpty() && disks.isEmpty() && crafters.isEmpty() && sharedCells.isEmpty() && sharedDiskList.isEmpty())
                || available < cost || (!powered && available < (long) cost * RESTART_BUFFER_TICKS)) {
            // Once offline, wait for a second's worth of upkeep before restarting, so a network that
            // uses slightly more than it makes does not flicker on and off every tick.
            powered = false;
        } else {
            int remaining = cost;
            for (PowerCellBlockEntity cell : cells) {
                if (remaining <= 0) break;
                remaining -= cell.drain(remaining);
            }
            // What the cells couldn't cover comes off the FE disks, then the networks across Ferrite Beads, then the
            // Autocrafters
            if (remaining > 0) remaining -= (int) Math.min(remaining, energyDisks.drain(remaining));
            for (PowerCellBlockEntity cell : sharedCells) {
                if (remaining <= 0) break;
                remaining -= cell.drain(remaining);
            }
            if (remaining > 0) remaining -= (int) Math.min(remaining, sharedDisks.drain(remaining));
            for (dev.ironvault.crafting.AutocrafterBlockEntity a : crafters) {
                if (remaining <= 0) break;
                remaining -= a.drainStandaloneEnergy(remaining);
            }
            stored = 0;
            for (PowerCellBlockEntity cell : cells) stored += cell.getEnergy();
            powered = true;
        }
        storedEnergy = stored;
        for (PowerCellBlockEntity cell : cells) cell.setNetworkRunning(powered);
    }

    /** The network's FE disks as one store, as of this tick (empty when it has none). */
    public dev.ironvault.storage.EnergyPool energyDisks() {
        updatePower();
        return energyDisks;
    }

    /**
     * FE coming into the network (from a cable, or past a full Power Cell): the Power Cells take what they can, and
     * only what they can't take charges the FE disks, and only while the network is running.
     * @return the FE taken.
     */
    public int acceptEnergy(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
        if (amount <= 0) return 0;
        int inserted = 0;
        for (PowerCellBlockEntity cell : powerCells()) {
            if (cell.isRemoved()) continue;
            inserted += cell.ownHandler().insert(amount - inserted, transaction);
            if (inserted >= amount) return inserted;
        }
        if (isPowered() && !energyDisks.isEmpty()) inserted += energyDisks.insert(amount - inserted, transaction);
        return inserted;
    }

    /**
     * Powers the machines of every device with an FE Card from the FE disks, highest priority first, at most once a
     * game tick however many devices call it. Nothing while the network is offline.
     */
    public void supplyEnergy() {
        long now = level.getGameTime();
        if (now == lastSupplyTick) return;
        lastSupplyTick = now;
        if (!isPowered() || energyDisks.isEmpty() || energyDisks.getAmountAsLong() <= 0) return;
        List<dev.ironvault.power.EnergySupply> suppliers = energySuppliers();
        if (suppliers.isEmpty()) return;
        suppliers.sort(Comparator.comparingInt(dev.ironvault.power.EnergySupply::priority).reversed());
        for (dev.ironvault.power.EnergySupply supplier : suppliers) {
            if (energyDisks.getAmountAsLong() <= 0) break;
            supplier.supply(energyDisks);
        }
    }

    /** Every device on the network with an FE Card in, cable parts included. */
    public List<dev.ironvault.power.EnergySupply> energySuppliers() {
        List<dev.ironvault.power.EnergySupply> list = new ArrayList<>();
        for (BlockEntity be : devices()) {
            if (be instanceof dev.ironvault.power.EnergySupplier s && s.energySupply().active()) list.add(s.energySupply());
            if (be instanceof dev.ironvault.bus.CableBusBlockEntity bus) {
                for (var part : bus.parts().values()) {
                    if (part instanceof dev.ironvault.power.EnergySupplier s && s.energySupply().active()) list.add(s.energySupply());
                }
            }
        }
        return list;
    }

    /** Whether the network has the energy to run. Always true when power is disabled in the config. */
    public boolean isPowered() {
        updatePower();
        return powered;
    }

    /** Total FE per tick drawn by the devices on this network. */
    public int upkeep() {
        updatePower();
        return upkeep;
    }

    public long storedEnergy() {
        updatePower();
        return storedEnergy;
    }

    public long energyCapacity() {
        updatePower();
        return energyCapacity;
    }

    /** Whether a Creative Power Cell is on the network, so it runs for free. */
    public boolean hasCreativePower() {
        updatePower();
        return creativePower;
    }

    /** The network's Power Cells, as of this tick (Creative Power Cells left out). */
    public List<PowerCellBlockEntity> powerCells() {
        updatePower();
        return cells;
    }

    public boolean isValid() {
        return valid;
    }

    /**
     * Takes up to {@code max} FE for a machine on the network (an Autocrafter working on its own): from the FE disks
     * first, then from the Power Cells, leaving the cells enough to keep the network up (a Creative Power Cell gives
     * any amount). @return the FE taken.
     */
    public int drawEnergy(int max) {
        if (max <= 0) return 0;
        updatePower();
        if (creativePower) return max;
        int taken = (int) Math.min(max, energyDisks.drain(max));
        long spare = storedEnergy - (long) upkeep * RESTART_BUFFER_TICKS;
        for (PowerCellBlockEntity cell : cells) {
            if (taken >= max || spare <= 0) break;
            int got = cell.drain((int) Math.min(max - taken, spare));
            taken += got;
            spare -= got;
        }
        return taken;
    }

    /** The Autocrafters on the network that work on their own, as of this tick. */
    public List<dev.ironvault.crafting.AutocrafterBlockEntity> standaloneCrafters() {
        updatePower();
        return crafterSources;
    }

    /**
     * Takes up to {@code max} FE for an Autocrafter beyond one of the network's Interfaces (with an FE Card): like
     * {@link #drawEnergy}, then from the FE of Autocrafters on this network that work on their own, so power passes along
     * a chain of them. What's left keeps the network up. @return the FE taken.
     */
    public int drawEnergyAcross(int max) {
        int taken = drawEnergy(max);
        if (taken >= max || creativePower) return taken;
        long spare = 0;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : crafterSources) spare += a.standaloneEnergy().getAmountAsLong();
        // Cells left above their reserve were all taken; the reserve is kept in the Autocrafters too
        spare -= Math.max(0, (long) upkeep * RESTART_BUFFER_TICKS - storedEnergy);
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : crafterSources) {
            if (taken >= max || spare <= 0) break;
            if (a.isRemoved()) continue;
            int got = a.drainStandaloneEnergy((int) Math.min(max - taken, spare));
            taken += got;
            spare -= got;
        }
        return taken;
    }

    void invalidate() {
        valid = false;
        releaseIndices();
    }

    /** All item storages in the network, highest priority first (not to be changed). Empty while the network is unpowered. */
    public List<ItemStorage> storages() {
        if (!storagesKept()) return gather(StorageProvider::provideStorages);
        if (itemStorages == null) {
            itemStorages = gather(StorageProvider::provideStorages);
            itemIndex = new ContentIndex<>(itemStorages, ItemResource::getItem, level.getGameTime());
        }
        return itemStorages;
    }

    /** All fluid storages in the network, highest priority first (not to be changed). Empty while the network is unpowered. */
    public List<FluidStorage> fluidStorages() {
        if (!storagesKept()) return gather(StorageProvider::provideFluidStorages);
        if (fluidStorageList == null) {
            fluidStorageList = gather(StorageProvider::provideFluidStorages);
            fluidIndex = new ContentIndex<>(fluidStorageList, FluidResource::getFluid, level.getGameTime());
        }
        return fluidStorageList;
    }

    /** All chemical storages in the network, highest priority first (not to be changed). Empty while the network is unpowered. */
    public List<ChemicalStorage> chemicalStorages() {
        if (!storagesKept()) return gather(StorageProvider::provideChemicalStorages);
        if (chemicalStorageList == null) {
            chemicalStorageList = gather(StorageProvider::provideChemicalStorages);
            chemicalIndex = new ContentIndex<>(chemicalStorageList, c -> c, level.getGameTime());
        }
        return chemicalStorageList;
    }

    /**
     * Something that decides which storages the network has, or their order, changed: they're gathered again when next
     * needed. Disks and chests changing what they hold need nothing.
     */
    public void storagesChanged() {
        keptCheckedAt = Long.MIN_VALUE;
        itemStorages = null;
        fluidStorageList = null;
        chemicalStorageList = null;
        releaseIndices();
        storageSources.clear();
    }

    private void releaseIndices() {
        if (itemIndex != null) itemIndex.release();
        if (fluidIndex != null) fluidIndex.release();
        if (chemicalIndex != null) chemicalIndex.release();
        itemIndex = null;
        fluidIndex = null;
        chemicalIndex = null;
    }

    /** The index of a kept list, or null for a list gathered just for this call (a network rebuilt since). */
    @SuppressWarnings("unchecked")
    private <R extends Resource> @Nullable ContentIndex<R> indexOf(List<? extends ResourceStorage<R>> list) {
        Object l = list;
        if (l == itemStorages) return (ContentIndex<R>) itemIndex;
        if (l == fluidStorageList) return (ContentIndex<R>) fluidIndex;
        if (l == chemicalStorageList) return (ContentIndex<R>) chemicalIndex;
        return null;
    }

    /** Tells the network at {@code pos}, if one is in use, that its storages changed (see {@link #storagesChanged()}). */
    public static void storagesChanged(@Nullable Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return;
        StorageNetwork network = NetworkManager.cached(level, pos);
        if (network != null) network.storagesChanged();
    }

    /** How many times this network gathered a storage list, for tests. */
    public long gatherCount() {
        return gathers;
    }

    /**
     * Drops the kept storage lists if power turned on or off, or a storage provider loaded, unloaded or was replaced, since
     * they were gathered. @return whether lists may be kept: not on a network that has been rebuilt since (one still held
     * somewhere gathers every time, as it always did).
     */
    private boolean storagesKept() {
        if (!valid) return false;
        long tick = level.getGameTime();
        if (tick == keptCheckedAt) return true;
        keptCheckedAt = tick;
        boolean on = isPowered();
        refreshWalk();
        boolean gone = false;
        for (BlockEntity be : storageSources) {
            if (be.isRemoved()) {
                gone = true;
                break;
            }
        }
        if (gone || on != storagesPowered || providerPrint != storagesPrint) {
            storagesChanged();
            storagesPowered = on;
            storagesPrint = providerPrint;
        }
        long now = level.getGameTime();
        if (itemIndex != null) itemIndex.tick(now);
        if (fluidIndex != null) fluidIndex.tick(now);
        if (chemicalIndex != null) chemicalIndex.tick(now);
        return true;
    }

    private <S extends ResourceStorage<?>> List<S> gather(BiConsumer<StorageProvider, Consumer<S>> provide) {
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            return gatherNow(provide);
        } finally {
            dev.ironvault.TickProfiler.end("network: gathering storages", profile);
        }
    }

    private <S extends ResourceStorage<?>> List<S> gatherNow(BiConsumer<StorageProvider, Consumer<S>> provide) {
        gathers++;
        List<S> list = new ArrayList<>();
        if (portable != null) {
            provide.accept(portable, list::add);
            return java.util.Collections.unmodifiableList(list);
        }
        if (!isPowered()) return java.util.Collections.unmodifiableList(list);
        for (BlockEntity be : devices()) {
            if (!(be instanceof StorageProvider provider) || be.isRemoved()) continue;
            int before = list.size();
            provide.accept(provider, list::add);
            if (list.size() > before) storageSources.add(be);
        }
        // A disk copied in creative shares its id with the original; count each disk's contents once.
        Set<Object> seen = new HashSet<>();
        list.removeIf(s -> s instanceof InventoryStorage<?> disk && !seen.add(disk.inventory()));
        list.sort(Comparator.<S>comparingInt(ResourceStorage::priority).reversed());
        return java.util.Collections.unmodifiableList(list);
    }

    // ------------------------------------------------------------- autocrafting

    /**
     * The Autocrafters working for the network's jobs (not those switched to work on their own), as of this game tick (not
     * to be changed).
     */
    public List<dev.ironvault.crafting.AutocrafterBlockEntity> autocrafters() {
        if (!valid) {
            List<dev.ironvault.crafting.AutocrafterBlockEntity> list = new ArrayList<>();
            for (BlockEntity be : blockEntities()) {
                if (be instanceof dev.ironvault.crafting.AutocrafterBlockEntity a && !a.isStandalone()) list.add(a);
            }
            return list;
        }
        refreshWalk();
        return autocrafterList;
    }

    private long helpAt = Long.MIN_VALUE;
    private final List<dev.ironvault.crafting.AutocrafterBlockEntity> wantingHelp = new ArrayList<>();

    /**
     * The Autocrafters on the network whose running job still has steps to work, as of the first time this is asked in a
     * game tick: spare Autocrafters pick one of their jobs to help with.
     */
    public List<dev.ironvault.crafting.AutocrafterBlockEntity> jobsWantingHelp() {
        long now = level.getGameTime();
        if (helpAt != now || !valid) {
            helpAt = now;
            wantingHelp.clear();
            for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
                var it = a.jobs().iterator();
                if (it.hasNext() && !it.next().stepsDone()) wantingHelp.add(a);
            }
        }
        return wantingHelp;
    }

    /**
     * Whether any Autocrafter on the network has a job waiting behind its running one, as of the first time this is asked
     * in a game tick: idle Autocrafters look for one to take over only then.
     */
    public boolean hasQueuedJobs() {
        long now = level.getGameTime();
        if (queuedAt != now || !valid) {
            queuedAt = now;
            queuedJobs = false;
            for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
                if (a.queuedJobs() > 0) {
                    queuedJobs = true;
                    break;
                }
            }
        }
        return queuedJobs;
    }

    private long craftingAt = Long.MIN_VALUE;
    private long askedAt = Long.MIN_VALUE;
    private final Map<net.neoforged.neoforge.transfer.resource.Resource, Boolean> craftingNow = new HashMap<>();
    private final Map<net.minecraft.core.GlobalPos, List<dev.ironvault.crafting.PatternData>> machinesAsked = new HashMap<>();

    /**
     * Whether a running job on the network still has some of {@code resource} to make, or waits for it to come back;
     * the answer for each resource is kept for the rest of the game tick (Level Emitters set to "while crafting").
     */
    public boolean isCrafting(net.neoforged.neoforge.transfer.resource.Resource resource) {
        long now = level.getGameTime();
        if (craftingAt != now || !valid) {
            craftingAt = now;
            craftingNow.clear();
        }
        Boolean known = craftingNow.get(resource);
        if (known != null) return known;
        boolean crafting = false;
        search:
        for (dev.ironvault.crafting.AutocrafterBlockEntity crafter : autocrafters()) {
            // Only an Autocrafter's running job is crafting: the ones queued behind it haven't started
            var it = crafter.jobs().iterator();
            if (!it.hasNext()) continue;
            dev.ironvault.crafting.CraftingJob job = it.next();
            if (job.isFinished()) continue;
            if (job.awaited(resource) > 0) {
                crafting = true;
                break;
            }
            for (int i = job.stepIndex(); i < job.stepCount(); i++) {
                dev.ironvault.crafting.CraftingJob.StepState step = job.step(i);
                if (step.done() < step.crafts() && step.pattern().mainOutput().equals(resource)) {
                    crafting = true;
                    break search;
                }
            }
        }
        craftingNow.put(resource, crafting);
        return crafting;
    }

    /**
     * Whether a job waits on the machine at {@code pos} for a step made by {@code pattern}, as of the first time this is
     * asked in a game tick (Level Emitters set to "to craft").
     */
    public boolean machineAsked(net.minecraft.core.GlobalPos pos, dev.ironvault.crafting.PatternData pattern) {
        long now = level.getGameTime();
        if (askedAt != now || !valid) {
            askedAt = now;
            machinesAsked.clear();
            for (dev.ironvault.crafting.AutocrafterBlockEntity crafter : autocrafters()) {
                for (dev.ironvault.crafting.CraftingJob job : crafter.jobs()) {
                    for (dev.ironvault.crafting.CraftingJob.Machine m : job.machines()) {
                        if (m.step() < job.stepCount()) machinesAsked.computeIfAbsent(m.pos(), k -> new ArrayList<>()).add(job.step(m.step()).pattern());
                    }
                }
            }
        }
        List<dev.ironvault.crafting.PatternData> asked = machinesAsked.get(pos);
        return asked != null && asked.contains(pattern);
    }

    private long providersAt = Long.MIN_VALUE;
    private List<dev.ironvault.crafting.PatternProviderLogic> providerList = List.of();
    private final Map<dev.ironvault.crafting.PatternData, List<dev.ironvault.crafting.PatternProviderLogic>> providersByPattern = new HashMap<>();
    private final Map<dev.ironvault.crafting.PatternData, Set<dev.ironvault.crafting.PatternProviderLogic>> noRoom = new HashMap<>();

    private void refreshProviders() {
        long now = level.getGameTime();
        if (providersAt == now && valid) return;
        providersAt = now;
        providerList = patternProviders();
        providersByPattern.clear();
        noRoom.clear();
    }

    /**
     * The Pattern Providers on the network that hold {@code pattern}, as of the first time it is asked in a game tick:
     * a job sending batches to machines looks here rather than through every provider for each batch.
     */
    public List<dev.ironvault.crafting.PatternProviderLogic> providersWith(dev.ironvault.crafting.PatternData pattern) {
        refreshProviders();
        return providersByPattern.computeIfAbsent(pattern, key -> {
            List<dev.ironvault.crafting.PatternProviderLogic> list = new ArrayList<>();
            for (dev.ironvault.crafting.PatternProviderLogic p : providerList) if (p.hasPattern(key)) list.add(p);
            return list;
        });
    }

    /** Whether {@code provider} had no machine with room for a batch of {@code pattern} earlier this game tick. */
    public boolean hadNoRoom(dev.ironvault.crafting.PatternProviderLogic provider, dev.ironvault.crafting.PatternData pattern) {
        refreshProviders();
        Set<dev.ironvault.crafting.PatternProviderLogic> full = noRoom.get(pattern);
        return full != null && full.contains(provider);
    }

    /** Notes that {@code provider} had no machine with room for a batch of {@code pattern}: it isn't asked again this tick. */
    public void noteNoRoom(dev.ironvault.crafting.PatternProviderLogic provider, dev.ironvault.crafting.PatternData pattern) {
        refreshProviders();
        noRoom.computeIfAbsent(pattern, key -> java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(provider);
    }

    /** Every Pattern Provider on the network: blocks and cable parts. */
    public List<dev.ironvault.crafting.PatternProviderLogic> patternProviders() {
        List<dev.ironvault.crafting.PatternProviderLogic> list = new ArrayList<>();
        for (BlockEntity be : devices()) {
            if (be instanceof dev.ironvault.crafting.PatternProviderBlockEntity p) list.add(p.logic());
            else if (be instanceof dev.ironvault.bus.CableBusBlockEntity bus) {
                for (dev.ironvault.bus.Part part : bus.parts().values()) {
                    if (part instanceof dev.ironvault.bus.PatternProviderPart p) list.add(p.logic());
                }
            }
        }
        return list;
    }

    /** Level Emitters set to craft what they watch (see {@link dev.ironvault.bus.LevelEmitterPart#craftPattern}). */
    public List<dev.ironvault.bus.LevelEmitterPart> craftingEmitters() {
        List<dev.ironvault.bus.LevelEmitterPart> list = new ArrayList<>();
        for (BlockEntity be : devices()) {
            if (!(be instanceof dev.ironvault.bus.CableBusBlockEntity bus)) continue;
            for (dev.ironvault.bus.Part part : bus.parts().values()) {
                if (part instanceof dev.ironvault.bus.LevelEmitterPart e && e.craftPattern() != null) list.add(e);
            }
        }
        return list;
    }

    /**
     * Hands a step of {@code pattern} to a Level Emitter that offers it, which then gives its signal until what the job
     * waits for comes in. Returns where the emitter is, or null when none offers it.
     */
    public net.minecraft.core.@Nullable GlobalPos emitToCraft(dev.ironvault.crafting.PatternData pattern) {
        for (dev.ironvault.bus.LevelEmitterPart e : craftingEmitters()) {
            if (pattern.equals(e.craftPattern())) return e.requested();
        }
        return null;
    }

    /**
     * Every pattern on the network, by the item it makes: crafting patterns in Autocrafters, then processing
     * patterns in Pattern Providers. Empty while unpowered.
     */
    /**
     * Plans crafting on this network: what {@link #resourceSnapshot()} holds, with its patterns, their substitutes and
     * the ingredients their recipes give back (needed once, not per craft).
     */
    public dev.ironvault.crafting.CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock,
                                                    Map<Resource, List<dev.ironvault.crafting.PatternData>> patterns) {
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            return planNow(target, amount, stock, patterns);
        } finally {
            dev.ironvault.TickProfiler.end("network: planning a crafting job", profile);
        }
    }

    private dev.ironvault.crafting.CraftingPlan planNow(Resource target, int amount, Map<Resource, Long> stock,
                                                        Map<Resource, List<dev.ironvault.crafting.PatternData>> patterns) {
        return dev.ironvault.crafting.CraftingPlan.plan(target, amount, stock, patterns, dev.ironvault.crafting.Substitutes.planner(level),
                dev.ironvault.crafting.Reusables.planner(level), dev.ironvault.crafting.RecipeFamily.planner(level),
                dev.ironvault.crafting.Substitutes.variants(level));
    }

    /**
     * Every pattern on the network, by what it makes (not to be changed). Kept until a pattern goes in or out of an
     * Autocrafter or Pattern Provider (or a row of them opens or closes), the network's devices change, or power turns on
     * or off.
     */
    public Map<Resource, List<dev.ironvault.crafting.PatternData>> patterns() {
        if (!valid) return patternsNow();
        boolean on = isPowered();
        refreshWalk();
        if (patternCache == null || on != patternsPowered) {
            long profile = dev.ironvault.TickProfiler.begin();
            Map<Resource, List<dev.ironvault.crafting.PatternData>> map = new HashMap<>();
            patternsNow().forEach((k, v) -> map.put(k, List.copyOf(v)));
            patternCache = java.util.Collections.unmodifiableMap(map);
            patternsPowered = on;
            dev.ironvault.TickProfiler.end("network: listing patterns (when they change)", profile);
        }
        return patternCache;
    }

    /** A pattern went in or out of a device on this network: the patterns are listed again when next needed. */
    public void patternsChanged() {
        patternCache = null;
    }

    /** Tells the network at {@code pos}, if one is in use, that its patterns changed. */
    public static void patternsChanged(@Nullable Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return;
        StorageNetwork network = NetworkManager.cached(level, pos);
        if (network != null) network.patternsChanged();
    }

    private Map<Resource, List<dev.ironvault.crafting.PatternData>> patternsNow() {
        Map<Resource, List<dev.ironvault.crafting.PatternData>> map = new HashMap<>();
        if (!isPowered()) return map;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
            for (dev.ironvault.crafting.PatternData p : a.patternList()) {
                map.computeIfAbsent(p.mainOutput(), k -> new ArrayList<>()).add(p);
            }
        }
        for (dev.ironvault.crafting.PatternProviderLogic provider : patternProviders()) {
            for (dev.ironvault.crafting.PatternData p : provider.patternList()) {
                List<dev.ironvault.crafting.PatternData> list = map.computeIfAbsent(p.mainOutput(), k -> new ArrayList<>());
                if (!list.contains(p)) list.add(p);
            }
        }
        // Last, so a real pattern for the same thing is used first: Level Emitters that craft by redstone
        for (dev.ironvault.bus.LevelEmitterPart emitter : craftingEmitters()) {
            dev.ironvault.crafting.PatternData p = emitter.craftPattern();
            if (p == null) continue;
            List<dev.ironvault.crafting.PatternData> list = map.computeIfAbsent(p.mainOutput(), k -> new ArrayList<>());
            if (!list.contains(p)) list.add(p);
        }
        return map;
    }

    /** Totals of what running jobs are waiting for machines to return. */
    public Map<Resource, Long> awaitedOutputs() {
        Map<Resource, Long> map = new HashMap<>();
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
            for (dev.ironvault.crafting.CraftingJob job : a.jobs()) job.awaitingView().forEach((r, n) -> map.merge(r, n, Long::sum));
        }
        return map;
    }

    /** Gives items or fluid entering the network to jobs waiting for them first; returns how much they took. */
    private long creditJobs(Resource resource, long amount, boolean simulate) {
        long taken = 0;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
            if (taken >= amount) break;
            taken += a.credit(this, resource, amount - taken, simulate);
        }
        return taken;
    }

    /** Totals of every item in the network. */
    public Map<ItemResource, Long> snapshot() {
        return snapshotOf(storages());
    }

    /** Totals of every fluid in the network, in millibuckets. */
    public Map<FluidResource, Long> fluidSnapshot() {
        return snapshotOf(fluidStorages());
    }

    public long count(ItemResource resource) {
        return countIn(storages(), resource);
    }

    public long countFluid(FluidResource resource) {
        return countIn(fluidStorages(), resource);
    }

    /** Totals of every chemical in the network, in millibuckets. */
    public Map<dev.ironvault.storage.ChemicalResource, Long> chemicalSnapshot() {
        return snapshotOf(chemicalStorages());
    }

    public long countChemical(dev.ironvault.storage.ChemicalResource resource) {
        return countIn(chemicalStorages(), resource);
    }

    /** Inserts chemicals (millibuckets), like {@link #insert}: jobs waiting for them take them first. */
    public long insertChemical(dev.ironvault.storage.ChemicalResource resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long credited = creditJobs(resource, amount, simulate);
        return credited + insertIn(chemicalStorages(), resource, amount - credited, simulate, null);
    }

    public long extractChemical(dev.ironvault.storage.ChemicalResource resource, long amount, boolean simulate) {
        return extractIn(chemicalStorages(), resource, amount, simulate);
    }

    /** How much of an item, fluid or chemical the network holds. */
    public long countAny(Resource resource) {
        if (resource instanceof FluidResource fluid) return countFluid(fluid);
        if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) return countChemical(chemical);
        return resource instanceof ItemResource item ? count(item) : 0;
    }

    /**
     * Inserts items, preferring storages that already hold the same item so like items stay together.
     * Crafting jobs waiting for a processing output take it before storage does.
     * @return how many were accepted.
     */
    public long insert(ItemResource resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long credited = creditJobs(resource, amount, simulate);
        return credited + insertIn(storages(), resource, amount - credited, simulate, null);
    }

    /**
     * Inserts what an Autocrafter working on its own made: jobs waiting for it first, then any storage but the
     * Autocrafter's own input ({@code except}). @return how many went in.
     */
    public long insertExcept(ItemResource resource, long amount, Set<ItemStorage> except) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long credited = creditJobs(resource, amount, false);
        return credited + insertIn(storages(), resource, amount - credited, false, except);
    }

    /** @return how many were removed. Lowest-priority storages are drained first. */
    public long extract(ItemResource resource, long amount, boolean simulate) {
        return extractIn(storages(), resource, amount, simulate);
    }

    /** Inserts fluid (millibuckets), like {@link #insert}: jobs waiting for it take it first. */
    public long insertFluid(FluidResource resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long credited = creditJobs(resource, amount, simulate);
        return credited + insertIn(fluidStorages(), resource, amount - credited, simulate, null);
    }

    // ------------------------------------------------------------- items or fluids (for crafting)

    /** Inserts an item or a fluid; jobs waiting for it take it first. */
    public long insertAny(Resource resource, long amount, boolean simulate) {
        if (resource instanceof FluidResource fluid) return insertFluid(fluid, amount, simulate);
        if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) return insertChemical(chemical, amount, simulate);
        return insert((ItemResource) resource, amount, simulate);
    }

    /** Puts an item or a fluid straight into storage, past any job waiting for it (a job's own results). */
    public long store(Resource resource, long amount, boolean simulate) {
        if (resource instanceof FluidResource fluid) return insertIn(fluidStorages(), fluid, amount, simulate, null);
        if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) return insertIn(chemicalStorages(), chemical, amount, simulate, null);
        return insertIn(storages(), (ItemResource) resource, amount, simulate, null);
    }

    public long extractAny(Resource resource, long amount, boolean simulate) {
        if (resource instanceof FluidResource fluid) return extractFluid(fluid, amount, simulate);
        if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) return extractChemical(chemical, amount, simulate);
        return extract((ItemResource) resource, amount, simulate);
    }

    /** Every item and fluid stored, for planning. */
    public Map<Resource, Long> resourceSnapshot() {
        Map<Resource, Long> map = new HashMap<>(snapshot());
        map.putAll(fluidSnapshot());
        map.putAll(chemicalSnapshot());
        return map;
    }

    /** Extracts fluid (millibuckets), like {@link #extract}. */
    public long extractFluid(FluidResource resource, long amount, boolean simulate) {
        return extractIn(fluidStorages(), resource, amount, simulate);
    }

    // ------------------------------------------------------------- through the index where there is one

    private <R extends Resource> Map<R, Long> snapshotOf(List<? extends ResourceStorage<R>> list) {
        ContentIndex<R> index = indexOf(list);
        if (index == null) return snapshot(list);
        long profile = dev.ironvault.TickProfiler.begin();
        Map<R, Long> out = new HashMap<>(index.totals());
        dev.ironvault.TickProfiler.end("network: totals of everything stored", profile);
        return out;
    }

    private <R extends Resource> long countIn(List<? extends ResourceStorage<R>> list, R resource) {
        ContentIndex<R> index = indexOf(list);
        return index == null ? count(list, resource) : index.amount(resource);
    }

    /**
     * Inserts like {@link #insert(List, Resource, long, boolean)}, skipping {@code except}: with an index, the first pass
     * (storages that prefer the resource) visits only those holding it and disks with a filter of their own, and the
     * second skips, without a lookup, disks with no room for a kind they don't hold.
     */
    private <R extends Resource> long insertIn(List<? extends ResourceStorage<R>> list, R resource, long amount, boolean simulate,
                                               @Nullable Set<? extends ResourceStorage<?>> except) {
        if (resource.isEmpty() || amount <= 0) return 0;
        ContentIndex<R> index = indexOf(list);
        if (index == null) {
            if (except == null) return insert(list, resource, amount, simulate);
            List<ResourceStorage<R>> rest = new ArrayList<>(list);
            rest.removeAll(except);
            return insert(rest, resource, amount, simulate);
        }
        long remaining = amount;
        it.unimi.dsi.fastutil.ints.IntSet holders = index.holders(resource);
        it.unimi.dsi.fastutil.ints.IntArrayList first = new it.unimi.dsi.fastutil.ints.IntArrayList(holders);
        for (int pos : index.preferring()) if (!holders.contains(pos)) first.add(pos);
        int[] order = first.toIntArray();
        java.util.Arrays.sort(order);
        for (int pos : order) {
            if (remaining <= 0) break;
            ResourceStorage<R> s = list.get(pos);
            if (except != null && except.contains(s) || !s.prefers(resource)) continue;
            remaining -= insertAt(index, pos, s, resource, remaining, simulate);
        }
        for (int pos = 0, n = list.size(); pos < n && remaining > 0; pos++) {
            ResourceStorage<R> s = list.get(pos);
            if (except != null && except.contains(s)) continue;
            if (s instanceof InventoryStorage<?> disk && !holders.contains(pos) && !disk.roomForNewKind()) continue;
            remaining -= insertAt(index, pos, s, resource, remaining, simulate);
        }
        return amount - remaining;
    }

    private static <R extends Resource> long insertAt(ContentIndex<R> index, int pos, ResourceStorage<R> s, R resource, long amount, boolean simulate) {
        long got = s.insert(resource, amount, simulate);
        if (!simulate && got > 0 && index.isPolled(pos) && s.holdsWhatItTakes()) index.movedThrough(pos, resource, got);
        return got;
    }

    /** Extracts like {@link #extract(List, Resource, long, boolean)}: with an index, only from the storages holding it. */
    private <R extends Resource> long extractIn(List<? extends ResourceStorage<R>> list, R resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        ContentIndex<R> index = indexOf(list);
        if (index == null) return extract(list, resource, amount, simulate);
        it.unimi.dsi.fastutil.ints.IntSet holders = index.holders(resource);
        if (holders.isEmpty()) return 0;
        int[] order = holders.toIntArray();
        java.util.Arrays.sort(order);
        long remaining = amount;
        for (int i = order.length - 1; i >= 0 && remaining > 0; i--) {
            int pos = order[i];
            long got = list.get(pos).extract(resource, remaining, simulate);
            if (!simulate && got > 0 && index.isPolled(pos)) index.movedThrough(pos, resource, -got);
            remaining -= got;
        }
        return amount - remaining;
    }

    /** What the network holds of each item, read-only and live: no copy (a copy without an index). */
    public Map<ItemResource, Long> itemTotals() {
        storages();
        return itemIndex == null ? snapshot() : itemIndex.totals();
    }

    public Map<FluidResource, Long> fluidTotals() {
        fluidStorages();
        return fluidIndex == null ? fluidSnapshot() : fluidIndex.totals();
    }

    public Map<dev.ironvault.storage.ChemicalResource, Long> chemicalTotals() {
        chemicalStorages();
        return chemicalIndex == null ? chemicalSnapshot() : chemicalIndex.totals();
    }

    /**
     * Everything stored, items, fluids and chemicals, for planning: read-only and live, without copying (see
     * {@link NetworkStock}). {@link #resourceSnapshot()} is a copy that stays as it was.
     */
    public Map<Resource, Long> resourceStock() {
        return new NetworkStock(this);
    }

    /**
     * Where a terminal's view of the network's items stands: which index and how many changes it had seen. With
     * {@link #itemChangesSince} it learns only what changed since, not by comparing every kind.
     */
    public record ItemSync(@Nullable Object index, long changes) {
        public static final ItemSync NONE = new ItemSync(null, -1);
    }

    /** Where the network's items stand now, for {@link #itemChangesSince}. */
    public ItemSync itemSyncPoint() {
        storages();
        return itemIndex == null ? ItemSync.NONE : new ItemSync(itemIndex, itemIndex.changeCount());
    }

    /** The kinds of item whose amounts changed since {@code since}, or null if they can't be told (compare everything). */
    public @Nullable Set<ItemResource> itemChangesSince(ItemSync since) {
        storages();
        if (itemIndex == null || since.index() != itemIndex) return null;
        return itemIndex.changedSince(since.changes());
    }

    /** The kinds of item stored with this item as their base (its variants), from the index: no scan of every kind. */
    public Set<ItemResource> itemVariants(net.minecraft.world.item.Item item) {
        storages();
        return itemIndex == null ? Set.of() : Set.copyOf(itemIndex.variants(item));
    }

    /** Changes whenever a kind of item appears in or leaves the network's storage (-1 without an index). */
    public long itemKindsVersion() {
        storages();
        return itemIndex == null ? -1 : itemIndex.kindsVersion();
    }

    private static <R extends Resource> Map<R, Long> snapshot(List<? extends ResourceStorage<R>> storages) {
        long profile = dev.ironvault.TickProfiler.begin();
        Map<R, Long> out = new HashMap<>();
        for (ResourceStorage<R> s : storages) s.collect(out);
        dev.ironvault.TickProfiler.end("network: totals of everything stored", profile);
        return out;
    }

    private static <R extends Resource> long count(List<? extends ResourceStorage<R>> storages, R resource) {
        long total = 0;
        for (ResourceStorage<R> s : storages) total += s.amount(resource);
        return total;
    }

    private static <R extends Resource> long insert(List<? extends ResourceStorage<R>> storages, R resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long remaining = amount;
        for (ResourceStorage<R> s : storages) {
            if (remaining <= 0) break;
            if (s.prefers(resource)) remaining -= s.insert(resource, remaining, simulate);
        }
        for (ResourceStorage<R> s : storages) {
            if (remaining <= 0) break;
            remaining -= s.insert(resource, remaining, simulate);
        }
        return amount - remaining;
    }

    private static <R extends Resource> long extract(List<? extends ResourceStorage<R>> storages, R resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        long remaining = amount;
        for (int i = storages.size() - 1; i >= 0 && remaining > 0; i--) {
            remaining -= storages.get(i).extract(resource, remaining, simulate);
        }
        return amount - remaining;
    }

    /** Inserts a stack and returns what did not fit. */
    public ItemStack insertStack(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        long inserted = insert(ItemResource.of(stack), stack.getCount(), false);
        return stack.copyWithCount(stack.getCount() - (int) inserted);
    }

    /** Extracts up to {@code max} items as a stack (capped at the item's max stack size). */
    public ItemStack extractStack(ItemResource resource, int max) {
        int want = Math.min(max, resource.getMaxStackSize());
        long got = extract(resource, want, false);
        return got <= 0 ? ItemStack.EMPTY : resource.toStack((int) got);
    }
}
