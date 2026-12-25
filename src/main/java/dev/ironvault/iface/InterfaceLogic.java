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
     * An Advanced Interface entry's amounts: {@code keep} ready for pipes (the most it holds), {@code min} left in the
     * network (it never takes the network below this), and {@code limit}: pipes may put this in only while the network
     * holds fewer (0 for no limit). Fluid amounts are in mB.
     */
    public record Settings(int keep, int min, int limit) {
        public static final Settings DEFAULT = new Settings(0, 0, 0);
        static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("keep", 0).forGetter(Settings::keep),
                Codec.INT.optionalFieldOf("min", 0).forGetter(Settings::min),
                Codec.INT.optionalFieldOf("limit", 0).forGetter(Settings::limit)).apply(i, Settings::new));

        /** A newly picked entry keeps a stack ready, or 16 buckets of a fluid. */
        public static Settings forTarget(ItemStack target) {
            if (target.isEmpty()) return DEFAULT;
            if (GhostFluid.isFluid(target)) return new Settings(BASIC_FLUID_KEEP, 0, 0);
            return new Settings(Math.max(1, target.getMaxStackSize()), 0, 0);
        }

        public Settings clamped(boolean fluid) {
            return new Settings(Math.clamp(keep, 0, fluid ? MAX_KEEP_FLUID : MAX_KEEP), Math.clamp(min, 0, MAX_AMOUNT),
                    Math.clamp(limit, 0, MAX_AMOUNT));
        }
    }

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
            host.markChanged();
        }
    };
    private final SimpleContainer upgrades = new SimpleContainer(UPGRADE_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (!host.advanced() || !(stack.getItem() instanceof UpgradeItem card)) return false;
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
    private final Slots<ItemResource> input;
    private final Slots<FluidResource> fluidInput;
    private final ResourceHandler<ItemResource> itemFace = new ItemFace();
    private final ResourceHandler<FluidResource> fluidFace = new FluidFace();
    private int refillIn;
    private long craftCheckAt;

    public InterfaceLogic(Host host) {
        this.host = host;
        this.energy = new dev.ironvault.power.EnergySupply(host::level, host::pos, host::machineSides, host::markChanged);
        Arrays.fill(settings, Settings.DEFAULT);
        stock = new Slots<>(MAX_ENTRIES, ItemResource.EMPTY, host::markChanged);
        fluidStock = new Slots<>(MAX_ENTRIES, FluidResource.EMPTY, host::markChanged);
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

    /** An Advanced Interface with an Autocrafting Card has what it keeps crafted when the network runs out. */
    public boolean crafts() {
        return host.advanced() && UpgradeItem.count(upgrades, UpgradeItem.Type.AUTOCRAFTING) > 0;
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
        ItemStack stack = config.getItem(entry);
        FluidResource fluid = GhostFluid.resource(stack);
        return fluid.isEmpty() ? ItemResource.of(stack) : fluid;
    }

    /** Picks an entry's item (or fluid); a new one starts by keeping a stack (or 16 buckets) ready. */
    public void setTarget(int entry, ItemStack stack) {
        if (entry < 0 || entry >= MAX_ENTRIES) return;
        ItemStack target = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(config.getItem(entry), target)) return;
        config.setItem(entry, target);
        settings[entry] = Settings.forTarget(target);
        host.markChanged();
    }

    public void edit(int entry, int keep, int min, int limit) {
        if (!host.advanced() || entry < 0 || entry >= MAX_ENTRIES || config.getItem(entry).isEmpty()) return;
        settings[entry] = new Settings(keep, min, limit).clamped(GhostFluid.isFluid(config.getItem(entry)));
        host.markChanged();
    }

    /** How much an entry keeps ready: its setting, or a stack (16 buckets) in a basic Interface. */
    public int keep(int entry) {
        if (host.advanced()) return settings[entry].keep();
        ItemStack target = config.getItem(entry);
        if (target.isEmpty()) return 0;
        return GhostFluid.isFluid(target) ? BASIC_FLUID_KEEP : Math.max(1, target.getMaxStackSize());
    }

    private int min(int entry) {
        return host.advanced() ? settings[entry].min() : 0;
    }

    private int limit(int entry) {
        return host.advanced() ? settings[entry].limit() : 0;
    }

    /** How much of an entry's item or fluid it holds ready right now. */
    public int held(int entry) {
        return target(entry) instanceof FluidResource ? fluidStock.amount(entry) : stock.amount(entry);
    }

    // ------------------------------------------------------------------ what pipes may put in

    private boolean sameKind(Resource a, Resource b) {
        if (exact) return a.equals(b);
        if (a instanceof ItemResource ia && b instanceof ItemResource ib) return ia.getItem() == ib.getItem();
        if (a instanceof FluidResource fa && b instanceof FluidResource fb) return fa.getFluid() == fb.getFluid();
        return false;
    }

    private boolean listed(Resource resource) {
        for (int i = 0; i < entries(); i++) {
            Resource t = target(i);
            if (!t.isEmpty() && sameKind(t, resource)) return true;
        }
        if (resource instanceof ItemResource item) return tags.matches(item);
        return resource instanceof FluidResource fluid && tags.matches(fluid);
    }

    private static long stored(StorageNetwork network, Resource resource) {
        return resource instanceof FluidResource fluid ? network.countFluid(fluid) : network.count((ItemResource) resource);
    }

    private long staged(Resource resource) {
        if (resource instanceof FluidResource fluid) return fluidInput.total(fluid);
        return input.total((ItemResource) resource);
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
        if (--refillIn > 0) return;
        refillIn = REFILL_INTERVAL;
        int n = entries();
        for (int i = 0; i < MAX_ENTRIES; i++) {
            Resource target = i < n ? target(i) : ItemResource.EMPTY;
            refill(network, i, stock, target instanceof ItemResource item ? item : ItemResource.EMPTY);
            refill(network, i, fluidStock, target instanceof FluidResource fluid ? fluid : FluidResource.EMPTY);
        }
        if (crafts()) craftShortages(network);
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
            if (target.isEmpty()) continue;
            long spare = Math.max(0, stored(network, target) - min(i));
            long missing = keep(i) - held(i) - spare;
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

    // ------------------------------------------------------------------ saving, removal

    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("config"), config.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        energy.save(output);
        output.store("settings", Settings.CODEC.listOf(), List.of(settings));
        output.putString("accept", accept.name());
        output.putBoolean("exact", exact);
        output.putString("tags", tags.text());
        stock.save(output, "stock", ItemResource.CODEC);
        fluidStock.save(output, "fluid_stock", FluidResource.CODEC);
        input.save(output, "input", ItemResource.CODEC);
        fluidInput.save(output, "fluid_input", FluidResource.CODEC);
    }

    public void load(ValueInput input) {
        config.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("config"), config.getItems());
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        UpgradeItem.spread(upgrades);
        energy.load(input);
        Arrays.fill(settings, Settings.DEFAULT);
        List<Settings> saved = input.read("settings", Settings.CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < Math.min(MAX_ENTRIES, saved.size()); i++) {
            settings[i] = saved.get(i).clamped(GhostFluid.isFluid(config.getItem(i)));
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
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            ItemStack s = upgrades.removeItemNoUpdate(i);
            if (!s.isEmpty()) drops.add(s);
        }
        energy.takeDrops(drops);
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
            views.add(new InterfaceMenu.EntryView(keep(i), s.min(), s.limit(), held(i), inNetwork));
        }
        return views;
    }
}
