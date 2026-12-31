package dev.ironvault.iface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.crafting.CardCrafting;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.storage.TagFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * An Interface: the network as other mods' pipes see it. Anything a pipe puts in goes into the network (by way of a
 * small input buffer, emptied every tick), and each entry keeps an item or fluid ready for pipes to take out,
 * topped up from the network.
 *
 * <p>The basic Interface has one row of entries, each keeping a stack (or 16 buckets) ready, and accepts anything.
 * The Advanced Interface adds a row per Stack Upgrade, per-entry amounts (how much to keep ready, how much to leave
 * in the network, and a cap on what pipes may add), and a filter on what pipes may put in: anything, only listed
 * items, all but listed items, or only what the network already holds.
 */
public class InterfaceLogic {
    public static final int COLUMNS = 9;
    public static final int MAX_UPGRADES = 4;
    public static final int MAX_ROWS = 1 + MAX_UPGRADES;
    public static final int MAX_ENTRIES = COLUMNS * MAX_ROWS;
    /** Most items one entry keeps ready. */
    public static final int MAX_KEEP = 4096;
    /** Most fluid one entry keeps ready, in mB. */
    public static final int MAX_KEEP_FLUID = 256_000;
    public static final int MAX_AMOUNT = 999_999_999;
    /** What a basic Interface keeps ready of a fluid. */
    public static final int BASIC_FLUID_KEEP = 16_000;
    static final int INPUT_SLOTS = 9;
    static final int FLUID_INPUTS = 3;
    static final int FLUID_INPUT_CAPACITY = 16_000;
    private static final int REFILL_INTERVAL = 5;

    /** What an Advanced Interface lets pipes put in. */
    public enum Accept {
        ANYTHING, LISTED, NOT_LISTED, STORED;

        public Accept next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /**
     * What an Advanced Interface entry does with its item or fluid: keeps some ready for the blocks next to it to take
     * out, pushes it into the blocks it's attached to, or pulls it out of them into the network.
     */
    public enum Mode {
        KEEP, PUSH, PULL;

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        static Mode parse(String name) {
            try {
                return valueOf(name);
            } catch (IllegalArgumentException e) {
                return KEEP;
            }
        }
    }

    /**
     * An Advanced Interface entry's mode and amounts (fluid amounts in mB). {@code keep}: in Keep ready, the most it
     * holds for pipes; in Push, how much the machine should hold (0: as much as fits); in Pull, how much to leave in the
     * machine. {@code min}: never take the network below this (Keep ready, Push). {@code limit}: in Keep ready, pipes
     * may put this in only while the network holds fewer; in Pull, stop once the network holds this many (0: no limit).
     */
    public record Settings(int keep, int min, int limit, Mode mode) {
        public static final Settings DEFAULT = new Settings(0, 0, 0, Mode.KEEP);
        static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("keep", 0).forGetter(Settings::keep),
                Codec.INT.optionalFieldOf("min", 0).forGetter(Settings::min),
                Codec.INT.optionalFieldOf("limit", 0).forGetter(Settings::limit),
                Codec.STRING.xmap(Mode::parse, Mode::name).optionalFieldOf("mode", Mode.KEEP).forGetter(Settings::mode)).apply(i, Settings::new));

        public Settings(int keep, int min, int limit) {
            this(keep, min, limit, Mode.KEEP);
        }

        /** A newly picked entry keeps a stack ready, or 16 buckets of a fluid. */
        public static Settings forTarget(ItemStack target) {
            if (target.isEmpty()) return DEFAULT;
            if (GhostFluid.isFluid(target) || dev.ironvault.crafting.GhostChemical.isChemical(target)) return new Settings(BASIC_FLUID_KEEP, 0, 0);
            return new Settings(Math.max(1, target.getMaxStackSize()), 0, 0);
        }

        public Settings clamped(boolean fluid) {
            return new Settings(Math.clamp(keep, 0, fluid ? MAX_KEEP_FLUID : MAX_KEEP), Math.clamp(min, 0, MAX_AMOUNT),
                    Math.clamp(limit, 0, MAX_AMOUNT), mode);
        }
    }

    /** Most an entry pushes or pulls per operation (every {@code REFILL_INTERVAL} ticks): a stack, or 4 buckets. */
    public static final int MOVE_FLUID = 4_000;

    /** Where the Interface is and which kind it is. */
    public interface Host {
        @Nullable Level level();

        BlockPos pos();

        boolean advanced();

        void markChanged();

        /** Sides with machines its FE Card powers: all six for the block, its own side for the slim part. */
        default net.minecraft.core.Direction[] machineSides() {
            return net.minecraft.core.Direction.values();
        }

        /** The first {@link dev.ironvault.crafting.CraftingJob.Source} row for this Interface's crafting jobs, one per entry after it. */
        default int jobRow() {
            return dev.ironvault.crafting.CardCrafting.INTERFACE_ROW;
        }
    }

    /** The Advanced Interface's card slots, one card each: up to four Stack Upgrades and an Autocrafting Card. */
    public static final int UPGRADE_SLOTS = MAX_UPGRADES + 1;
    /** Ticks between looks for entries to craft. */
    private static final int CRAFT_CHECK = 40;
    /** Crafting plans worked out per look, at most. */
    private static final int PLANS_PER_CHECK = 2;

    private final Host host;
    private final dev.ironvault.power.EnergySupply energy;
    private final SimpleContainer config = new SimpleContainer(MAX_ENTRIES) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            java.util.Arrays.fill(targets, null);
            host.markChanged();
        }
    };
    /** Each entry's target, worked out from its ghost item when first needed (null: not yet). */
    private final Resource[] targets = new Resource[MAX_ENTRIES];
    private final SimpleContainer upgrades = new SimpleContainer(UPGRADE_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (!(stack.getItem() instanceof UpgradeItem card)) return false;
            // A regular Interface has one card slot, for the Autocrafting Card
            if (!host.advanced()) return slot == 0 && card.type() == UpgradeItem.Type.AUTOCRAFTING;
            int max = cardLimit(card.type());
            return max > 0 && UpgradeItem.roomFor(this, slot, card.type(), max);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            host.markChanged();
        }
    };
    private final Settings[] settings = new Settings[MAX_ENTRIES];
    private Accept accept = Accept.ANYTHING;
    /** Whether listed items must match exactly (damage, enchantments, other components); otherwise the item will do. */
    private boolean exact;
    private TagFilter tags = TagFilter.EMPTY;

    private final Slots<ItemResource> stock;
    private final Slots<FluidResource> fluidStock;
    /** Mekanism chemicals each entry keeps ready (what pipes put in goes straight to the network: no buffer). */
    private final Slots<dev.ironvault.storage.ChemicalResource> chemicalStock;
    private final dev.ironvault.storage.ChemicalHandler chemicalFace = new ChemicalFace();
    private final Slots<ItemResource> input;
    private final Slots<FluidResource> fluidInput;
    private final ResourceHandler<ItemResource> itemFace = new ItemFace();
    private final ResourceHandler<FluidResource> fluidFace = new FluidFace();
    private int refillIn;
    private boolean started;
    private long craftCheckAt;

    public InterfaceLogic(Host host) {
        this.host = host;
        this.energy = new dev.ironvault.power.EnergySupply(host::level, host::pos, host::machineSides, host::markChanged);
        this.accelerator = new dev.ironvault.power.Accelerator(host::level, host::pos, host::machineSides, host::markChanged);
        Arrays.fill(settings, Settings.DEFAULT);
        stock = new Slots<>(MAX_ENTRIES, ItemResource.EMPTY, host::markChanged);
        fluidStock = new Slots<>(MAX_ENTRIES, FluidResource.EMPTY, host::markChanged);
        chemicalStock = new Slots<>(MAX_ENTRIES, dev.ironvault.storage.ChemicalResource.EMPTY, host::markChanged);
        input = new Slots<>(INPUT_SLOTS, ItemResource.EMPTY, host::markChanged);
        fluidInput = new Slots<>(FLUID_INPUTS, FluidResource.EMPTY, host::markChanged);
    }

    // ------------------------------------------------------------------ settings

    public boolean advanced() {
        return host.advanced();
    }

    public SimpleContainer config() {
        return config;
    }

    public SimpleContainer upgrades() {
        return upgrades;
    }

    /** The FE Card slot and power priority (see {@link dev.ironvault.power.EnergySupply}). */
    /** The Accelerator Cards (see {@link dev.ironvault.power.Accelerator}). */
    private final dev.ironvault.power.Accelerator accelerator;

    public dev.ironvault.power.Accelerator accelerator() {
        return accelerator;
    }

    public dev.ironvault.power.EnergySupply energy() {
        return energy;
    }

    /** How many cards of a type an Advanced Interface uses: four Stack Upgrades, one Autocrafting Card. */
    public static int cardLimit(UpgradeItem.Type type) {
        return switch (type) {
            case STACK -> MAX_UPGRADES;
            case AUTOCRAFTING -> 1;
            default -> 0;
        };
    }

    /** Entry rows in use: one, plus one per Stack Upgrade in an Advanced Interface. */
    public static int unlockedRows(boolean advanced, net.minecraft.world.Container upgrades) {
        if (!advanced) return 1;
        return 1 + Math.min(MAX_UPGRADES, UpgradeItem.count(upgrades, UpgradeItem.Type.STACK));
    }


    public int entries() {
        return COLUMNS * unlockedRows(host.advanced(), upgrades);
    }

    /** An Interface (regular or Advanced) with an Autocrafting Card has what it keeps crafted when the network runs out. */
    public boolean crafts() {
        return UpgradeItem.count(upgrades, UpgradeItem.Type.AUTOCRAFTING) > 0;
    }

    public Settings settings(int entry) {
        return settings[entry];
    }

    public Accept accept() {
        return accept;
    }

    public boolean exact() {
        return exact;
    }

    public TagFilter tags() {
        return tags;
    }

    public void cycleAccept() {
        accept = accept.next();
        host.markChanged();
    }

    public void setAccept(Accept accept) {
        this.accept = accept;
        host.markChanged();
    }

    public void toggleExact() {
        exact = !exact;
        host.markChanged();
    }

    public void setTags(String text) {
        tags = TagFilter.parse(text);
        host.markChanged();
    }

    /** What an entry stands for: its item, the fluid of a fluid marker, or an empty item. */
    public Resource target(int entry) {
        Resource cached = targets[entry];
        if (cached != null) return cached;
        Resource resource = targetOf(config.getItem(entry));
        targets[entry] = resource;
        return resource;
    }

    private static Resource targetOf(ItemStack stack) {
        dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(stack);
        if (!chemical.isEmpty()) return chemical;
        FluidResource fluid = GhostFluid.resource(stack);
        return fluid.isEmpty() ? ItemResource.of(stack) : fluid;
    }

    /** Whether an entry's target is counted in millibuckets (a fluid or a chemical marker). */
    private static boolean bucketed(ItemStack target) {
        return GhostFluid.isFluid(target) || dev.ironvault.crafting.GhostChemical.isChemical(target);
    }

    /** Picks an entry's item (or fluid); a new one starts by keeping a stack (or 16 buckets) ready. */
    public void setTarget(int entry, ItemStack stack) {
        if (entry < 0 || entry >= MAX_ENTRIES) return;
        ItemStack target = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(config.getItem(entry), target)) return;
        config.setItem(entry, target);
        targets[entry] = null;
        settings[entry] = Settings.forTarget(target);
        host.markChanged();
    }

    public void edit(int entry, int keep, int min, int limit) {
        if (!host.advanced() || entry < 0 || entry >= MAX_ENTRIES || config.getItem(entry).isEmpty()) return;
        settings[entry] = new Settings(keep, min, limit, settings[entry].mode()).clamped(bucketed(config.getItem(entry)));
        host.markChanged();
    }

    /** An entry's mode (always Keep ready in a basic Interface). */
    public Mode mode(int entry) {
        return host.advanced() ? settings[entry].mode() : Mode.KEEP;
    }

    /**
     * Moves an entry on to its next mode. Its first amount means something else in each mode, so it starts again from
     * that mode's default: a stack (16 buckets) kept ready or kept in the machine, or everything pulled.
     */
    public void cycleMode(int entry) {
        if (!host.advanced() || entry < 0 || entry >= MAX_ENTRIES || config.getItem(entry).isEmpty()) return;
        Settings s = settings[entry];
        Mode next = s.mode().next();
        int keep = next == Mode.PULL ? 0 : Settings.forTarget(config.getItem(entry)).keep();
        settings[entry] = new Settings(keep, s.min(), s.limit(), next);
        host.markChanged();
    }

    /** How much an entry keeps ready: its setting, or a stack (16 buckets) in a basic Interface. */
    public int keep(int entry) {
        if (host.advanced()) return settings[entry].keep();
        ItemStack target = config.getItem(entry);
        if (target.isEmpty()) return 0;
        return bucketed(target) ? BASIC_FLUID_KEEP : Math.max(1, target.getMaxStackSize());
    }

    private int min(int entry) {
        return host.advanced() ? settings[entry].min() : 0;
    }

    private int limit(int entry) {
        return host.advanced() ? settings[entry].limit() : 0;
    }

    /** How much of an entry's item or fluid it holds ready right now. */
    public int held(int entry) {
        Resource target = target(entry);
        if (target instanceof dev.ironvault.storage.ChemicalResource) return chemicalStock.amount(entry);
        return target instanceof FluidResource ? fluidStock.amount(entry) : stock.amount(entry);
    }

    // ------------------------------------------------------------------ what pipes may put in

    private boolean sameKind(Resource a, Resource b) {
        if (exact) return a.equals(b);
        if (a instanceof ItemResource ia && b instanceof ItemResource ib) return ia.getItem() == ib.getItem();
        if (a instanceof FluidResource fa && b instanceof FluidResource fb) return fa.getFluid() == fb.getFluid();
        return a instanceof dev.ironvault.storage.ChemicalResource && a.equals(b);
    }

    private boolean listed(Resource resource) {
        for (int i = 0; i < entries(); i++) {
            Resource t = target(i);
            if (!t.isEmpty() && sameKind(t, resource)) return true;
        }
        if (resource instanceof ItemResource item) return tags.matches(item);
        if (resource instanceof dev.ironvault.storage.ChemicalResource chemical) return tags.matches(chemical);
        return resource instanceof FluidResource fluid && tags.matches(fluid);
    }

    private static long stored(StorageNetwork network, Resource resource) {
        return network.countAny(resource);
    }

    private long staged(Resource resource) {
        if (resource instanceof FluidResource fluid) return fluidInput.total(fluid);
        if (resource instanceof ItemResource item) return input.total(item);
        return 0;
    }

    /** How much of a resource pipes may put in right now (0 if the filter refuses it). */
    private long allowance(StorageNetwork network, Resource resource) {
        if (!host.advanced()) return Long.MAX_VALUE;
        switch (accept) {
            case LISTED -> {
                if (!listed(resource)) return 0;
            }
            case NOT_LISTED -> {
                if (listed(resource)) return 0;
            }
            case STORED -> {
                if (stored(network, resource) <= 0) return 0;
            }
            default -> {
            }
        }
        long allowance = Long.MAX_VALUE;
        long have = -1;
        for (int i = 0; i < entries(); i++) {
            int limit = limit(i);
            Resource t = target(i);
            if (limit <= 0 || t.isEmpty() || !sameKind(t, resource)) continue;
            if (have < 0) have = stored(network, resource) + staged(resource);
            allowance = Math.min(allowance, limit - have);
        }
        return Math.max(0, allowance);
    }

    /** The network, if it is running (server side only). */
    @Nullable StorageNetwork network() {
        Level level = host.level();
        if (level == null || level.isClientSide()) return null;
        StorageNetwork network = NetworkManager.get(level, host.pos());
        return network != null && network.isPowered() ? network : null;
    }

    private int insertItem(ItemResource resource, int amount, TransactionContext transaction) {
        StorageNetwork network = network();
        if (network == null) return 0;
        amount = (int) Math.min(amount, allowance(network, resource));
        int done = 0;
        int capacity = resource.getMaxStackSize();
        for (int i = 0; i < INPUT_SLOTS && done < amount; i++) {
            if (!input.isEmpty(i)) done += input.insert(i, resource, amount - done, capacity, transaction);
        }
        for (int i = 0; i < INPUT_SLOTS && done < amount; i++) {
            if (input.isEmpty(i)) done += input.insert(i, resource, amount - done, capacity, transaction);
        }
        return done;
    }

    private int insertFluid(FluidResource resource, int amount, TransactionContext transaction) {
        StorageNetwork network = network();
        if (network == null) return 0;
        amount = (int) Math.min(amount, allowance(network, resource));
        int done = 0;
        for (int i = 0; i < FLUID_INPUTS && done < amount; i++) {
            if (!fluidInput.isEmpty(i)) done += fluidInput.insert(i, resource, amount - done, FLUID_INPUT_CAPACITY, transaction);
        }
        for (int i = 0; i < FLUID_INPUTS && done < amount; i++) {
            if (fluidInput.isEmpty(i)) done += fluidInput.insert(i, resource, amount - done, FLUID_INPUT_CAPACITY, transaction);
        }
        return done;
    }

    /** What pipes see for items: one slot per entry to take from, then the input slots to put into. */
    public ResourceHandler<ItemResource> itemHandler() {
        return itemFace;
    }

    /**
     * What Mekanism's pipes see for chemicals: one tank per entry to drain, then one more to fill, which hands what goes in
     * straight to the network (Mekanism simulates, so no buffer is needed).
     */
    public dev.ironvault.storage.ChemicalHandler chemicalHandler() {
        return chemicalFace;
    }

    private final class ChemicalFace implements dev.ironvault.storage.ChemicalHandler {
        @Override
        public int tanks() {
            return entries() + 1;
        }

        @Override
        public dev.ironvault.storage.ChemicalResource resource(int tank) {
            return tank < entries() ? chemicalStock.resource(tank) : dev.ironvault.storage.ChemicalResource.EMPTY;
        }

        @Override
        public long amount(int tank) {
            return tank < entries() ? chemicalStock.amount(tank) : 0;
        }

        @Override
        public long insert(dev.ironvault.storage.ChemicalResource chemical, long amount, boolean simulate) {
            StorageNetwork network = network();
            if (network == null || chemical.isEmpty() || amount <= 0) return 0;
            long allowed = Math.min(amount, allowance(network, chemical));
            return allowed <= 0 ? 0 : network.insertChemical(chemical, allowed, simulate);
        }

        @Override
        public long extract(dev.ironvault.storage.ChemicalResource chemical, long amount, boolean simulate) {
            long done = 0;
            for (int i = 0; i < entries() && done < amount; i++) {
                if (!chemical.equals(chemicalStock.resource(i))) continue;
                int have = chemicalStock.amount(i);
                int take = (int) Math.min(have, amount - done);
                if (take <= 0) continue;
                if (!simulate) chemicalStock.set(i, chemical, have - take);
                done += take;
            }
            return done;
        }
    }

    /** What pipes see for fluids: one tank per entry to drain, then the input tanks to fill. */
    public ResourceHandler<FluidResource> fluidHandler() {
        return fluidFace;
    }

    private final class ItemFace implements ResourceHandler<ItemResource> {
        @Override
        public int size() {
            return entries() + INPUT_SLOTS;
        }

        @Override
        public ItemResource getResource(int index) {
            int n = entries();
            return index < n ? stock.resource(index) : input.resource(index - n);
        }

        @Override
        public long getAmountAsLong(int index) {
            int n = entries();
            return index < n ? stock.amount(index) : input.amount(index - n);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            if (index < entries()) return 0;
            return resource.isEmpty() ? 64 : resource.getMaxStackSize();
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index >= entries();
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return index < entries() ? 0 : insertItem(resource, amount, transaction);
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return insertItem(resource, amount, transaction);
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return index < entries() ? stock.extract(index, resource, amount, transaction) : 0;
        }
    }

    private final class FluidFace implements ResourceHandler<FluidResource> {
        @Override
        public int size() {
            return entries() + FLUID_INPUTS;
        }

        @Override
        public FluidResource getResource(int index) {
            int n = entries();
            return index < n ? fluidStock.resource(index) : fluidInput.resource(index - n);
        }

        @Override
        public long getAmountAsLong(int index) {
            int n = entries();
            return index < n ? fluidStock.amount(index) : fluidInput.amount(index - n);
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return index < entries() ? keep(index) : FLUID_INPUT_CAPACITY;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return index >= entries();
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return index < entries() ? 0 : insertFluid(resource, amount, transaction);
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return insertFluid(resource, amount, transaction);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return index < entries() ? fluidStock.extract(index, resource, amount, transaction) : 0;
        }
    }

    // ------------------------------------------------------------------ ticking

    public void serverTick(StorageNetwork network) {
        flush(network);
        // The first refill comes 1 to 5 ticks in, by position: a base's Interfaces don't all work on the same tick
        if (!started) {
            started = true;
            refillIn = 1 + Math.floorMod(Long.hashCode(host.pos().asLong()), REFILL_INTERVAL);
        }
        if (--refillIn > 0) return;
        refillIn = REFILL_INTERVAL;
        int n = entries();
        for (int i = 0; i < MAX_ENTRIES; i++) {
            Resource target = i < n ? target(i) : ItemResource.EMPTY;
            // Only an entry that keeps its item ready holds any: one that pushes or pulls hands its stock back
            Resource held = mode(i) == Mode.KEEP ? target : ItemResource.EMPTY;
            refill(network, i, stock, held instanceof ItemResource item ? item : ItemResource.EMPTY);
            refill(network, i, fluidStock, held instanceof FluidResource fluid ? fluid : FluidResource.EMPTY);
            refill(network, i, chemicalStock, held instanceof dev.ironvault.storage.ChemicalResource chemical ? chemical
                    : dev.ironvault.storage.ChemicalResource.EMPTY);
            if (i < n && mode(i) != Mode.KEEP && !target.isEmpty()) {
                long profile = dev.ironvault.TickProfiler.begin();
                move(network, i, target);
                dev.ironvault.TickProfiler.end("interface: pushing and pulling", profile);
            }
        }
        if (crafts()) {
            long profile = dev.ironvault.TickProfiler.begin();
            craftShortages(network);
            dev.ironvault.TickProfiler.end("interface: crafting what it's short of", profile);
        }
    }

    /**
     * With an Autocrafting Card: for entries the network can't fill up to their keep amount (keeping its minimum),
     * asks the Autocrafters for the difference, one job per entry at a time.
     */
    private void craftShortages(StorageNetwork network) {
        Level level = host.level();
        if (level == null) return;
        long now = level.getGameTime();
        if (now < craftCheckAt) return;
        craftCheckAt = now + CRAFT_CHECK;
        GlobalPos here = GlobalPos.of(level.dimension(), host.pos());
        int plans = 0;
        java.util.Map<Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns = null;
        for (int i = 0; i < entries() && plans < PLANS_PER_CHECK; i++) {
            Resource target = target(i);
            if (target.isEmpty() || mode(i) == Mode.PULL) continue;
            long spare = Math.max(0, stored(network, target) - min(i));
            // Push: what the machine is short of its amount (with no amount set, there's no telling how much it takes)
            if (mode(i) == Mode.PUSH && keep(i) <= 0) continue;
            long have = mode(i) == Mode.PUSH ? inMachines(i) : held(i);
            long missing = keep(i) - have - spare;
            if (missing <= 0) continue;
            CraftingJob.Source source = new CraftingJob.Source(here, host.jobRow() + i);
            if (CardCrafting.running(network, source)) continue;
            if (patterns == null) patterns = network.patterns();
            if (!patterns.containsKey(target)) continue;
            plans++;
            CardCrafting.request(network, source, target, (int) Math.min(Integer.MAX_VALUE, missing), null);
        }
    }

    /** Moves what pipes have put in into the network. */
    private void flush(StorageNetwork network) {
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (input.isEmpty(i)) continue;
            ItemResource res = input.resource(i);
            int amount = input.amount(i);
            int stored = (int) network.insert(res, amount, false);
            if (stored > 0) input.set(i, res, amount - stored);
        }
        for (int i = 0; i < FLUID_INPUTS; i++) {
            if (fluidInput.isEmpty(i)) continue;
            FluidResource res = fluidInput.resource(i);
            int amount = fluidInput.amount(i);
            int stored = (int) network.insertFluid(res, amount, false);
            if (stored > 0) fluidInput.set(i, res, amount - stored);
        }
    }

    /**
     * Tops one entry's slot up to its keep amount from the network (never taking the network below the entry's
     * minimum), or hands back what it no longer should hold: something else, or more than the keep amount.
     */
    private <R extends Resource> void refill(StorageNetwork network, int entry, Slots<R> slots, R wanted) {
        R held = slots.resource(entry);
        int amount = slots.amount(entry);
        if (amount > 0 && !held.equals(wanted)) {
            int back = (int) network.store(held, amount, false);
            if (back > 0) slots.set(entry, held, amount - back);
            return;
        }
        if (wanted.isEmpty()) return;
        int keep = keep(entry);
        if (amount > keep) {
            int back = (int) network.store(held, amount - keep, false);
            if (back > 0) slots.set(entry, held, amount - back);
            return;
        }
        if (amount == keep) return;
        long spare = stored(network, wanted) - min(entry);
        int take = (int) Math.min(keep - amount, spare);
        if (take <= 0) return;
        int got = (int) network.extractAny(wanted, take, false);
        if (got > 0) slots.set(entry, wanted, amount + got);
    }

    // ------------------------------------------------------------------ pushing and pulling

    /** The item or fluid handlers of the blocks it's attached to (other mods' machines; never the network's own blocks). */
    private <R extends Resource> List<ResourceHandler<R>> machines(net.neoforged.neoforge.capabilities.BlockCapability<ResourceHandler<R>,
            net.minecraft.core.@Nullable Direction> capability) {
        Level level = host.level();
        if (level == null) return List.of();
        List<ResourceHandler<R>> list = new ArrayList<>();
        for (net.minecraft.core.Direction dir : host.machineSides()) {
            BlockPos at = host.pos().relative(dir);
            if (!level.isLoaded(at) || level.getBlockState(at).getBlock() instanceof dev.ironvault.network.NetworkBlock) continue;
            ResourceHandler<R> handler = level.getCapability(capability, at, dir.getOpposite());
            if (handler != null) list.add(handler);
        }
        return list;
    }

    private static <R extends Resource> long amountIn(ResourceHandler<R> handler, R resource) {
        long n = 0;
        for (int i = 0; i < handler.size(); i++) if (resource.equals(handler.getResource(i))) n += handler.getAmountAsLong(i);
        return n;
    }

    /** How much of an entry's item or fluid the blocks it's attached to hold. */
    public long inMachines(int entry) {
        Resource target = target(entry);
        long n = 0;
        if (target instanceof ItemResource item) {
            for (ResourceHandler<ItemResource> h : machines(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK)) n += amountIn(h, item);
        } else if (target instanceof FluidResource fluid) {
            for (ResourceHandler<FluidResource> h : machines(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK)) n += amountIn(h, fluid);
        } else if (target instanceof dev.ironvault.storage.ChemicalResource chemical) {
            for (dev.ironvault.storage.ChemicalHandler h : chemicalMachines()) n += amountIn(h, chemical);
        }
        return n;
    }

    /** One operation of a pushing or pulling entry: up to a stack (4 buckets), shared between the blocks it's attached to. */
    private void move(StorageNetwork network, int entry, Resource target) {
        if (target instanceof ItemResource item) {
            int budget = item.getMaxStackSize();
            for (ResourceHandler<ItemResource> h : machines(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK)) {
                if (budget <= 0) break;
                budget -= moveWith(network, entry, h, item, budget);
            }
        } else if (target instanceof FluidResource fluid) {
            int budget = MOVE_FLUID;
            for (ResourceHandler<FluidResource> h : machines(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK)) {
                if (budget <= 0) break;
                budget -= moveWith(network, entry, h, fluid, budget);
            }
        } else if (target instanceof dev.ironvault.storage.ChemicalResource chemical) {
            long budget = MOVE_FLUID;
            for (dev.ironvault.storage.ChemicalHandler h : chemicalMachines()) {
                if (budget <= 0) break;
                budget -= moveChemical(network, entry, h, chemical, budget);
            }
        }
    }

    /** The Mekanism chemical tanks of the blocks it's attached to (never the network's own blocks). */
    private List<dev.ironvault.storage.ChemicalHandler> chemicalMachines() {
        Level level = host.level();
        if (level == null || !dev.ironvault.storage.Chemicals.available()) return List.of();
        List<dev.ironvault.storage.ChemicalHandler> list = new ArrayList<>();
        for (net.minecraft.core.Direction side : host.machineSides()) {
            net.minecraft.core.BlockPos pos = host.pos().relative(side);
            if (level.getBlockState(pos).getBlock() instanceof dev.ironvault.network.NetworkBlock) continue;
            dev.ironvault.storage.ChemicalHandler h = dev.ironvault.storage.Chemicals.block(level, pos, side.getOpposite());
            if (h != null) list.add(h);
        }
        return list;
    }

    private static long amountIn(dev.ironvault.storage.ChemicalHandler handler, dev.ironvault.storage.ChemicalResource chemical) {
        long n = 0;
        for (int i = 0; i < handler.tanks(); i++) if (chemical.equals(handler.resource(i))) n += handler.amount(i);
        return n;
    }

    /** Pushes chemicals into or pulls them out of one block, like {@link #moveWith}. @return how much moved. */
    private long moveChemical(StorageNetwork network, int entry, dev.ironvault.storage.ChemicalHandler machine,
                              dev.ironvault.storage.ChemicalResource chemical, long budget) {
        Settings s = settings[entry];
        long there = amountIn(machine, chemical);
        if (s.mode() == Mode.PUSH) {
            long room = s.keep() <= 0 ? budget : Math.min(budget, s.keep() - there);
            room = Math.min(room, stored(network, chemical) - s.min());
            if (room <= 0) return 0;
            long accepted = machine.insert(chemical, room, true);
            if (accepted <= 0) return 0;
            long taken = network.extractChemical(chemical, accepted, false);
            if (taken <= 0) return 0;
            long inserted = machine.insert(chemical, taken, false);
            if (inserted < taken) network.store(chemical, taken - inserted, false);
            return inserted;
        }
        long want = Math.min(budget, there - s.keep());
        if (s.limit() > 0) want = Math.min(want, s.limit() - stored(network, chemical));
        if (want <= 0) return 0;
        want = Math.min(want, network.store(chemical, want, true));
        if (want <= 0) return 0;
        long got = machine.extract(chemical, want, false);
        if (got <= 0) return 0;
        long stored = network.store(chemical, got, false);
        if (stored < got) machine.insert(chemical, got - stored, false);
        return stored;
    }

    /** Pushes into or pulls out of one block. @return how much moved. */
    private <R extends Resource> int moveWith(StorageNetwork network, int entry, ResourceHandler<R> machine, R resource, int budget) {
        Settings s = settings[entry];
        long there = amountIn(machine, resource);
        if (s.mode() == Mode.PUSH) {
            long room = s.keep() <= 0 ? budget : Math.min(budget, s.keep() - there);
            room = Math.min(room, stored(network, resource) - s.min());
            if (room <= 0) return 0;
            int accepted;
            try (net.neoforged.neoforge.transfer.transaction.Transaction sim = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                accepted = machine.insert(resource, (int) room, sim);
            }
            if (accepted <= 0) return 0;
            int taken = (int) network.extractAny(resource, accepted, false);
            if (taken <= 0) return 0;
            int inserted;
            try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                inserted = machine.insert(resource, taken, tx);
                tx.commit();
            }
            if (inserted < taken) network.store(resource, taken - inserted, false);
            return inserted;
        }
        long want = Math.min(budget, there - s.keep());
        if (s.limit() > 0) want = Math.min(want, s.limit() - stored(network, resource));
        if (want <= 0) return 0;
        want = Math.min(want, network.store(resource, want, true));
        if (want <= 0) return 0;
        int got;
        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            got = machine.extract(resource, (int) want, tx);
            tx.commit();
        }
        if (got <= 0) return 0;
        int stored = (int) network.store(resource, got, false);
        if (stored < got) {
            try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                machine.insert(resource, got - stored, tx);
                tx.commit();
            }
        }
        return stored;
    }

    // ------------------------------------------------------------------ saving, removal

    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("config"), config.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        energy.save(output);
        accelerator.save(output);
        output.store("settings", Settings.CODEC.listOf(), List.of(settings));
        output.putString("accept", accept.name());
        output.putBoolean("exact", exact);
        output.putString("tags", tags.text());
        stock.save(output, "stock", ItemResource.CODEC);
        fluidStock.save(output, "fluid_stock", FluidResource.CODEC);
        chemicalStock.save(output, "chemical_stock", dev.ironvault.storage.ChemicalResource.CODEC);
        input.save(output, "input", ItemResource.CODEC);
        fluidInput.save(output, "fluid_input", FluidResource.CODEC);
    }

    public void load(ValueInput input) {
        config.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("config"), config.getItems());
        java.util.Arrays.fill(targets, null);
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        UpgradeItem.spread(upgrades);
        energy.load(input);
        accelerator.load(input);
        Arrays.fill(settings, Settings.DEFAULT);
        List<Settings> saved = input.read("settings", Settings.CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < Math.min(MAX_ENTRIES, saved.size()); i++) {
            settings[i] = saved.get(i).clamped(bucketed(config.getItem(i)));
        }
        try {
            accept = Accept.valueOf(input.getStringOr("accept", Accept.ANYTHING.name()));
        } catch (IllegalArgumentException e) {
            accept = Accept.ANYTHING;
        }
        exact = input.getBooleanOr("exact", false);
        tags = TagFilter.parse(input.getStringOr("tags", ""));
        stock.load(input, "stock", ItemResource.CODEC);
        fluidStock.load(input, "fluid_stock", FluidResource.CODEC);
        chemicalStock.load(input, "chemical_stock", dev.ironvault.storage.ChemicalResource.CODEC);
        this.input.load(input, "input", ItemResource.CODEC);
        fluidInput.load(input, "fluid_input", FluidResource.CODEC);
    }

    /**
     * Broken: what it holds goes back into the network if it can, and the rest drops (fluid that doesn't fit is
     * lost, as from a broken tank), with any Stack Upgrades.
     */
    public List<ItemStack> takeDrops() {
        StorageNetwork network = network();
        List<ItemStack> drops = new ArrayList<>();
        for (Slots<ItemResource> slots : List.of(stock, input)) {
            for (int i = 0; i < slots.size(); i++) {
                ItemResource res = slots.resource(i);
                int amount = slots.amount(i);
                if (amount <= 0) continue;
                if (network != null) amount -= (int) network.store(res, amount, false);
                while (amount > 0) {
                    int n = Math.min(amount, res.getMaxStackSize());
                    drops.add(res.toStack(n));
                    amount -= n;
                }
                slots.set(i, ItemResource.EMPTY, 0);
            }
        }
        for (Slots<FluidResource> slots : List.of(fluidStock, fluidInput)) {
            for (int i = 0; i < slots.size(); i++) {
                if (network != null && !slots.isEmpty(i)) network.store(slots.resource(i), slots.amount(i), false);
                slots.set(i, FluidResource.EMPTY, 0);
            }
        }
        for (int i = 0; i < chemicalStock.size(); i++) {
            if (network != null && !chemicalStock.isEmpty(i)) network.store(chemicalStock.resource(i), chemicalStock.amount(i), false);
            chemicalStock.set(i, dev.ironvault.storage.ChemicalResource.EMPTY, 0);
        }
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            ItemStack s = upgrades.removeItemNoUpdate(i);
            if (!s.isEmpty()) drops.add(s);
        }
        energy.takeDrops(drops);
        accelerator.takeDrops(drops);
        return drops;
    }

    /** Every entry's amounts and state, for the screen. */
    public List<InterfaceMenu.EntryView> views(@Nullable StorageNetwork network) {
        List<InterfaceMenu.EntryView> views = new ArrayList<>(MAX_ENTRIES);
        for (int i = 0; i < MAX_ENTRIES; i++) {
            Resource t = target(i);
            if (t.isEmpty()) {
                views.add(InterfaceMenu.EntryView.EMPTY);
                continue;
            }
            Settings s = settings[i];
            long inNetwork = network != null && network.isPowered() ? stored(network, t) : 0;
            Mode mode = mode(i);
            long held = mode == Mode.KEEP ? held(i) : inMachines(i);
            views.add(new InterfaceMenu.EntryView(keep(i), s.min(), s.limit(), (int) Math.min(Integer.MAX_VALUE, held), inNetwork, mode.ordinal()));
        }
        return views;
    }
}
