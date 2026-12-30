package dev.ironvault.bus;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.JobRequesterBlockEntity;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.storage.Fluids;
import dev.ironvault.storage.TagFilter;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Importer (pulls from the faced inventory into the network) or Exporter (pushes filtered items
 * from the network into it). Has a 9-slot filter, a text filter of tags and mods, an allow or block
 * mode, and 4 upgrade slots. Both also move fluids when the faced block has a tank: a bucket (or other
 * filled container) in the filter lists its fluid.
 *
 * <p>With a Redstone Card it runs only with a signal, only without one, or once per pulse. The Exporter
 * can stop once the target holds a set amount of each item, and can ask the Autocrafters for an item
 * the network has run out of (one job at a time).
 */
public class TransferPart extends Part implements MenuProvider, QuickInsertTarget {
    public static final int FILTER_SLOTS = 9;
    private static final int[] INTERVALS = {10, 6, 4, 2, 1};
    public static final int BASE_ITEMS_PER_TRANSFER = 16;
    /** Millibuckets moved per item of transfer budget: 16 items a transfer is 2 buckets. */
    public static final int MB_PER_ITEM = 125;

    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_INVENTORY = 1;
    public static final int STATUS_NO_NETWORK = 2;
    public static final int STATUS_NO_POWER = 3;
    public static final int STATUS_REDSTONE = 4;
    public static final int STATUS_CRAFTING = 5;
    public static final int MAX_KEEP = 999_999;
    /** Job rows of exporter crafting jobs (one per side of the bus), apart from the Job Requester's. */
    private static final int JOB_ROW = 1000;
    private static final int CRAFT_CHECK = 20;

    /** What a Redstone Card makes the part do. */
    public enum Redstone {
        IGNORE, HIGH, LOW, PULSE;

        public Redstone next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final boolean importer;
    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            TransferPart.this.setChanged();
        }
    };
    private final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && u.type().forTransfer();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TransferPart.this.setChanged();
        }
    };
    /** True: only listed items. False: everything except listed items. */
    private boolean whitelist;
    private TagFilter tags = TagFilter.EMPTY;
    private Redstone redstone = Redstone.IGNORE;
    private boolean wasPowered;
    /** Exporter: stop once the target holds this many of each item (buckets of each fluid); 0 for no limit. */
    private int keep;
    /** Exporter: ask for a crafting job when a listed item runs out. */
    private boolean craft;
    private boolean crafting;
    private long craftCheckAt;
    private int cooldown;
    private boolean started;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> whitelist ? 1 : 0;
                case 1 -> status();
                case 2 -> redstone.ordinal();
                default -> craft ? 1 : 0;
            };
        }

        @Override
        public void set(int id, int value) {
            switch (id) {
                case 0 -> whitelist = value != 0;
                case 2 -> redstone = Redstone.values()[Math.floorMod(value, Redstone.values().length)];
                case 3 -> craft = !importer && value != 0;
                default -> {
                    return;
                }
            }
            setChanged();
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    public TransferPart(CableBusBlockEntity host, Direction side, boolean importer) {
        super(host, side);
        this.importer = importer;
        this.whitelist = !importer;
    }

    @Override
    public PartType type() {
        return importer ? PartType.IMPORTER : PartType.EXPORTER;
    }

    public boolean isImporter() {
        return importer;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public SimpleContainer getUpgrades() {
        return upgrades;
    }

    public void setFilter(int slot, ItemStack stack) {
        filter.setItem(slot, stack.copyWithCount(1));
    }

    public TagFilter tags() {
        return tags;
    }

    public void setTags(String text) {
        tags = TagFilter.parse(text);
        setChanged();
    }

    public void setWhitelist(boolean whitelist) {
        this.whitelist = whitelist;
        setChanged();
    }

    public int keep() {
        return keep;
    }

    public void setKeep(int keep) {
        this.keep = importer ? 0 : Math.clamp(keep, 0, MAX_KEEP);
        setChanged();
    }

    public void setCraft(boolean craft) {
        this.craft = !importer && craft;
        setChanged();
    }

    public void setRedstone(Redstone redstone) {
        this.redstone = redstone;
        setChanged();
    }

    public Redstone redstone() {
        return redstone;
    }

    public boolean hasRedstoneCard() {
        return UpgradeItem.count(upgrades, UpgradeItem.Type.REDSTONE) > 0;
    }

    private boolean powered() {
        return level() != null && level().hasNeighborSignal(host.getBlockPos());
    }

    /** Whether redstone lets it work now (pulse mode works only on a pulse, in {@link #serverTick}). */
    private boolean redstoneAllows() {
        if (!hasRedstoneCard()) return true;
        return switch (redstone) {
            case IGNORE -> true;
            case HIGH -> powered();
            case LOW -> !powered();
            case PULSE -> false;
        };
    }

    /** 2 FE/t, plus 1 FE/t per installed upgrade. */
    @Override
    public int energyUpkeep() {
        return 2 + UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED) + UpgradeItem.count(upgrades, UpgradeItem.Type.STACK);
    }

    public int interval() {
        return INTERVALS[Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED))];
    }

    public int itemsPerTransfer() {
        return BASE_ITEMS_PER_TRANSFER << Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.STACK));
    }

    public int status() {
        if (level() == null || level().isClientSide()) return STATUS_OK;
        if (target() == null && fluidTarget() == null && chemicalTarget() == null) return STATUS_NO_INVENTORY;
        StorageNetwork network = network();
        if (network == null) return STATUS_NO_NETWORK;
        if (!network.isPowered()) return STATUS_NO_POWER;
        if (hasRedstoneCard() && redstone != Redstone.PULSE && !redstoneAllows()) return STATUS_REDSTONE;
        return crafting ? STATUS_CRAFTING : STATUS_OK;
    }

    private boolean listed(ItemResource resource) {
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && resource.is(f.getItem())) return true;
        }
        return tags.matches(resource);
    }

    private boolean listed(FluidResource fluid) {
        for (int i = 0; i < FILTER_SLOTS; i++) {
            if (Fluids.filterMatches(filter.getItem(i), fluid)) return true;
        }
        return tags.matches(fluid);
    }

    /** Allow mode moves only what is listed; block mode moves everything else. */
    private boolean matchesFilter(ItemResource resource) {
        return whitelist == listed(resource);
    }

    private boolean matchesFluidFilter(FluidResource fluid) {
        return whitelist == listed(fluid);
    }

    /** A chemical marker, a Mekanism tank holding the chemical, or a tag or mod lists a chemical. */
    private boolean matchesChemicalFilter(dev.ironvault.storage.ChemicalResource chemical) {
        return whitelist == dev.ironvault.storage.StorageFilter.listed(filter.getItems(), false, tags, chemical);
    }

    @Override
    public void serverTick() {
        boolean pulse = false;
        if (hasRedstoneCard() && redstone == Redstone.PULSE) {
            boolean powered = powered();
            pulse = powered && !wasPowered;
            wasPowered = powered;
        }
        if (!started) {
            started = true;
            cooldown = firstCountdown(interval());
        }
        if (--cooldown > 0 && !pulse) return;
        cooldown = interval();
        StorageNetwork network = network();
        if (network == null || !network.isPowered()) return;
        if (!pulse && !redstoneAllows()) return;
        transfer(network);
    }

    /** One round of moving items and fluids. */
    public void transfer(StorageNetwork network) {
        ResourceHandler<ItemResource> target = target();
        if (target != null) {
            if (importer) importFrom(network, target);
            else exportTo(network, target);
        }
        ResourceHandler<FluidResource> tank = fluidTarget();
        if (tank != null) {
            if (importer) importFluids(network, tank);
            else exportFluids(network, tank);
        }
        dev.ironvault.storage.ChemicalHandler chemicals = chemicalTarget();
        if (chemicals != null) {
            if (importer) importChemicals(network, chemicals);
            else exportChemicals(network, chemicals);
        }
        if (!importer && target != null) craftMissing(network, target);
    }

    /** How many of an item the target holds. */
    private static long held(ResourceHandler<ItemResource> target, ItemResource res) {
        long n = 0;
        for (int i = 0; i < target.size(); i++) if (res.equals(target.getResource(i))) n += target.getAmountAsLong(i);
        return n;
    }

    private static long held(ResourceHandler<FluidResource> tank, FluidResource res) {
        long n = 0;
        for (int i = 0; i < tank.size(); i++) if (res.equals(tank.getResource(i))) n += tank.getAmountAsLong(i);
        return n;
    }

    /** How much more of an item the target may get before it holds {@link #keep}; the whole budget without a limit. */
    private int room(ResourceHandler<ItemResource> target, ItemResource res, int budget) {
        return keep <= 0 ? budget : (int) Math.max(0, Math.min(budget, keep - held(target, res)));
    }

    /**
     * Craft if missing: when a listed item has run out and the target would take some, asks the Autocrafters for
     * it, one job at a time; with a keep amount set it asks for what the target is short of, otherwise for one
     * transfer's worth.
     */
    private void craftMissing(StorageNetwork network, ResourceHandler<ItemResource> target) {
        if (level() == null) return;
        GlobalPos here = GlobalPos.of(level().dimension(), host.getBlockPos());
        CraftingJob.Source source = new CraftingJob.Source(here, JOB_ROW + side.ordinal());
        boolean running = false;
        for (AutocrafterBlockEntity crafter : network.autocrafters()) {
            for (CraftingJob job : crafter.jobs()) {
                if (source.equals(job.source())) running = true;
            }
        }
        crafting = running;
        if (!craft || running || !whitelist) return;
        long now = level().getGameTime();
        if (now < craftCheckAt) return;
        craftCheckAt = now + CRAFT_CHECK;
        var patterns = network.patterns();
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (f.isEmpty()) continue;
            ItemResource res = ItemResource.of(f);
            if (!patterns.containsKey(res) || network.count(res) > 0) continue;
            int amount = room(target, res, itemsPerTransfer());
            if (amount <= 0) continue;
            int fits;
            try (Transaction sim = Transaction.openRoot()) {
                fits = target.insert(res, amount, sim);
            }
            if (fits <= 0) continue;
            int result = JobRequesterBlockEntity.request(network, source, res, fits, 0, network.resourceStock(), patterns);
            if (result == JobRequesterBlockEntity.STATUS_CRAFTING) {
                crafting = true;
                return;
            }
        }
    }

    private void importFluids(StorageNetwork network, ResourceHandler<FluidResource> tank) {
        int budget = itemsPerTransfer() * MB_PER_ITEM;
        for (int slot = 0; slot < tank.size() && budget > 0; slot++) {
            FluidResource res = tank.getResource(slot);
            if (res.isEmpty() || tank.getAmountAsLong(slot) <= 0 || !matchesFluidFilter(res)) continue;
            int want = (int) Math.min(budget, network.insertFluid(res, budget, true));
            if (want <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = tank.extract(slot, res, want, tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insertFluid(res, got, false);
            if (stored < got) {
                try (Transaction tx = Transaction.openRoot()) {
                    tank.insert(res, (int) (got - stored), tx);
                    tx.commit();
                }
            }
            budget -= (int) stored;
        }
    }

    private void exportFluids(StorageNetwork network, ResourceHandler<FluidResource> tank) {
        int budget = itemsPerTransfer() * MB_PER_ITEM;
        for (FluidResource res : network.fluidSnapshot().keySet()) {
            if (budget <= 0) break;
            if (!matchesFluidFilter(res)) continue;
            int room = keep <= 0 ? budget : (int) Math.max(0, Math.min(budget, keep * 1000L - held(tank, res)));
            if (room <= 0) continue;
            int accepted;
            try (Transaction sim = Transaction.openRoot()) {
                accepted = tank.insert(res, room, sim);
            }
            if (accepted <= 0) continue;
            int taken = (int) network.extractFluid(res, accepted, false);
            if (taken <= 0) continue;
            int inserted;
            try (Transaction tx = Transaction.openRoot()) {
                inserted = tank.insert(res, taken, tx);
                tx.commit();
            }
            if (inserted < taken) network.insertFluid(res, taken - inserted, false);
            budget -= inserted;
        }
    }

    /** Pulls chemicals out of the Mekanism tanks it faces: as much per transfer as fluids. */
    private void importChemicals(StorageNetwork network, dev.ironvault.storage.ChemicalHandler tanks) {
        long budget = (long) itemsPerTransfer() * MB_PER_ITEM;
        for (int slot = 0; slot < tanks.tanks() && budget > 0; slot++) {
            dev.ironvault.storage.ChemicalResource res = tanks.resource(slot);
            if (res.isEmpty() || tanks.amount(slot) <= 0 || !matchesChemicalFilter(res)) continue;
            long want = Math.min(budget, network.insertChemical(res, Math.min(budget, tanks.amount(slot)), true));
            if (want <= 0) continue;
            long got = tanks.extract(res, want, false);
            if (got <= 0) continue;
            long stored = network.insertChemical(res, got, false);
            if (stored < got) tanks.insert(res, got - stored, false);
            budget -= stored;
        }
    }

    /** Pushes listed chemicals into the Mekanism tanks it faces (keeping only a set amount there, if Keep is on). */
    private void exportChemicals(StorageNetwork network, dev.ironvault.storage.ChemicalHandler tanks) {
        long budget = (long) itemsPerTransfer() * MB_PER_ITEM;
        for (dev.ironvault.storage.ChemicalResource res : network.chemicalSnapshot().keySet()) {
            if (budget <= 0) break;
            if (!matchesChemicalFilter(res)) continue;
            long held = 0;
            for (int i = 0; i < tanks.tanks(); i++) if (res.equals(tanks.resource(i))) held += tanks.amount(i);
            long room = keep <= 0 ? budget : Math.max(0, Math.min(budget, keep * 1000L - held));
            if (room <= 0) continue;
            long accepted = tanks.insert(res, room, true);
            if (accepted <= 0) continue;
            long taken = network.extractChemical(res, accepted, false);
            if (taken <= 0) continue;
            long inserted = tanks.insert(res, taken, false);
            if (inserted < taken) network.insertChemical(res, taken - inserted, false);
            budget -= inserted;
        }
    }

    private void importFrom(StorageNetwork network, ResourceHandler<ItemResource> target) {
        int budget = itemsPerTransfer();
        for (int slot = 0; slot < target.size() && budget > 0; slot++) {
            ItemResource res = target.getResource(slot);
            if (res.isEmpty() || target.getAmountAsLong(slot) <= 0 || !matchesFilter(res)) continue;
            int want = (int) Math.min(budget, network.insert(res, budget, true));
            if (want <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = target.extract(slot, res, want, tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insert(res, got, false);
            if (stored < got) {
                try (Transaction tx = Transaction.openRoot()) {
                    target.insert(res, (int) (got - stored), tx);
                    tx.commit();
                }
            }
            budget -= (int) stored;
        }
    }

    /** Bumped whenever the filter or its settings change: the export order is worked out again. */
    private int filterStamp;
    private java.util.@org.jspecify.annotations.Nullable List<ItemResource> cachedOrder;
    private @org.jspecify.annotations.Nullable StorageNetwork orderNetwork;
    private long orderKinds;
    private int orderStamp;

    @Override
    protected void setChanged() {
        filterStamp++;
        super.setChanged();
    }

    /**
     * What an Exporter sends, in order: listed items in filter order first (with all their variants), so the first slots
     * get served first, then anything else the filter lets through. With only listed items, they're looked up in the
     * network's index; with tags, mods or a block list every kind has to be checked, so that's kept until a kind appears
     * in or leaves the network, or the filter changes.
     */
    private java.util.List<ItemResource> exportOrder(StorageNetwork network) {
        if (whitelist && tags.isEmpty()) {
            java.util.Set<ItemResource> order = new java.util.LinkedHashSet<>();
            for (int i = 0; i < FILTER_SLOTS; i++) {
                ItemStack f = filter.getItem(i);
                if (!f.isEmpty()) order.addAll(network.itemVariants(f.getItem()));
            }
            return new java.util.ArrayList<>(order);
        }
        long kinds = network.itemKindsVersion();
        if (cachedOrder != null && orderNetwork == network && orderKinds == kinds && orderStamp == filterStamp && kinds >= 0) return cachedOrder;
        java.util.Set<ItemResource> stock = network.snapshot().keySet();
        // A set, so a network with thousands of kinds (each perhaps carrying a lot of data) isn't compared kind against kind
        java.util.Set<ItemResource> order = new java.util.LinkedHashSet<>();
        if (whitelist) {
            for (int i = 0; i < FILTER_SLOTS; i++) {
                ItemStack f = filter.getItem(i);
                if (f.isEmpty()) continue;
                for (ItemResource res : stock) if (res.is(f.getItem())) order.add(res);
            }
        }
        for (ItemResource res : stock) if (!order.contains(res) && matchesFilter(res)) order.add(res);
        cachedOrder = new java.util.ArrayList<>(order);
        orderNetwork = network;
        orderKinds = kinds;
        orderStamp = filterStamp;
        return cachedOrder;
    }

    private void exportTo(StorageNetwork network, ResourceHandler<ItemResource> target) {
        if (whitelist && filter.isEmpty() && tags.isEmpty()) return;
        int budget = itemsPerTransfer();
        java.util.List<ItemResource> order = exportOrder(network);
        // A target with no empty slot can only take more of what it already holds, so only those are worth trying (with
        // thousands of kinds in the network, trying each against a full chest would take most of a tick)
        java.util.Set<ItemResource> present = new java.util.HashSet<>();
        boolean open = hasEmptySlot(target, present);
        for (ItemResource res : order) {
            if (budget <= 0) break;
            if (!open && !present.contains(res)) continue;
            int room = room(target, res, budget);
            if (room <= 0) continue;
            int accepted;
            try (Transaction sim = Transaction.openRoot()) {
                accepted = target.insert(res, room, sim);
            }
            if (accepted <= 0) continue;
            int taken = (int) network.extract(res, accepted, false);
            if (taken <= 0) continue;
            int inserted;
            try (Transaction tx = Transaction.openRoot()) {
                inserted = target.insert(res, taken, tx);
                tx.commit();
            }
            if (inserted < taken) network.insert(res, taken - inserted, false);
            budget -= inserted;
            if (open && budget > 0) open = hasEmptySlot(target, present);
        }
    }

    /** Whether the target has an empty slot; if not, {@code present} is left holding what its slots hold. */
    private static boolean hasEmptySlot(ResourceHandler<ItemResource> target, java.util.Set<ItemResource> present) {
        present.clear();
        for (int i = 0; i < target.size(); i++) {
            ItemResource there = target.getResource(i);
            if (there.isEmpty() || target.getAmountAsLong(i) <= 0) return true;
            present.add(there);
        }
        return false;
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> {
            buf.writeBoolean(importer);
            buf.writeUtf(tags.text(), TagFilter.MAX_LENGTH);
            buf.writeVarInt(keep);
        });
        return true;
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            if (!upgrades.getItem(i).isEmpty()) list.add(upgrades.getItem(i).copy());
        }
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        output.putBoolean("whitelist", whitelist);
        if (!tags.text().isEmpty()) output.putString("tags", tags.text());
        output.putString("redstone", redstone.name());
        output.putBoolean("powered", wasPowered);
        if (!importer) {
            output.putInt("keep", keep);
            output.putBoolean("craft", craft);
        }
    }

    @Override
    public void load(ValueInput input) {
        filterStamp++;
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        whitelist = input.getBooleanOr("whitelist", whitelist);
        tags = TagFilter.parse(input.getStringOr("tags", ""));
        try {
            redstone = Redstone.valueOf(input.getStringOr("redstone", "IGNORE"));
        } catch (IllegalArgumentException e) {
            redstone = Redstone.IGNORE;
        }
        wasPowered = input.getBooleanOr("powered", false);
        keep = importer ? 0 : Math.clamp(input.getIntOr("keep", 0), 0, MAX_KEEP);
        craft = !importer && input.getBooleanOr("craft", false);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(importer ? "item.ironvault.importer" : "item.ironvault.exporter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TransferMenu(id, inventory, filter, upgrades, data, importer, this, tags.text(), keep);
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return QuickInsertTarget.insertOne(upgrades, stack);
    }

    @Override
    public Component quickInsertName() {
        return new ItemStack(PartItem.itemFor(type())).getHoverName();
    }

}
