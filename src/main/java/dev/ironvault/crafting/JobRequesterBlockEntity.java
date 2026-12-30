package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Keeps items in stock by asking the network's Autocrafters for crafting jobs; it crafts nothing itself. Each
 * job (a row of eight, plus a row per Stack Upgrade) names an item, a batch size, a level to stop at and how
 * many of each ingredient to leave in storage. While a ticked job's item is below its stop level and none of its
 * jobs is running, it asks for one batch (or less, to land on the stop level), but only if the batch can be made
 * without taking any ingredient below the amount to keep.
 */
public class JobRequesterBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer, QuickInsertTarget {
    public static final int COLUMNS = 8;
    public static final int MAX_UPGRADES = 4;
    public static final int MAX_ROWS = 1 + MAX_UPGRADES;
    public static final int MAX_JOBS = COLUMNS * MAX_ROWS;
    public static final int MAX_BATCH = 100_000;
    public static final int MAX_AMOUNT = 999_999_999;
    public static final int UPKEEP = 2;
    /** Ticks between looks at stock levels. */
    static final int CHECK_INTERVAL = 10;
    /** After a job can't be started, wait this long before trying again, doubling each time up to the maximum. */
    static final int MIN_BACKOFF = 20;
    static final int MAX_BACKOFF = 200;
    /** Plans worked out per look at most, so a requester full of jobs that can't run can't stall the server. */
    private static final int PLANS_PER_CHECK = 8;

    public static final int STATUS_WAITING = 0;
    public static final int STATUS_OFF = 1;
    public static final int STATUS_STOCKED = 2;
    public static final int STATUS_CRAFTING = 3;
    public static final int STATUS_NO_PATTERN = 4;
    /** It could be made, but only by taking an ingredient below the amount to keep. */
    public static final int STATUS_KEEPING = 5;
    public static final int STATUS_MISSING = 6;
    /** Every Autocrafter that could take the job has a full queue. */
    public static final int STATUS_BUSY = 7;
    public static final int STATUS_NO_MEMORY = 8;
    public static final int STATUS_NO_AUTOCRAFTER = 9;
    public static final int STATUS_OFFLINE = 10;

    /** One job's settings. {@code keep} is per ingredient (in buckets for fluids). */
    public record Settings(boolean enabled, int batch, int max, int keep) {
        public static final Settings DEFAULT = new Settings(false, 64, 256, 0);
        static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("enabled", false).forGetter(Settings::enabled),
                Codec.INT.optionalFieldOf("batch", 64).forGetter(Settings::batch),
                Codec.INT.optionalFieldOf("max", 256).forGetter(Settings::max),
                Codec.INT.optionalFieldOf("keep", 0).forGetter(Settings::keep)).apply(i, Settings::new));

        /**
         * The settings a newly picked item starts with: off, a stack per batch, stopping at four stacks. A fluid
         * (amounts in mB) starts with a bucket per batch, stopping at sixteen.
         */
        public static Settings forItem(ItemStack stack) {
            if (GhostFluid.isFluid(stack) || GhostChemical.isChemical(stack)) return new Settings(false, 1000, 16_000, 0);
            int stackSize = Math.max(1, stack.getMaxStackSize());
            return new Settings(false, stackSize, stackSize * 4, 0);
        }

        public Settings clamped() {
            int b = Math.clamp(batch, 1, MAX_BATCH);
            return new Settings(enabled, b, Math.clamp(max, 1, MAX_AMOUNT), Math.clamp(keep, 0, MAX_AMOUNT));
        }
    }

    private final SimpleContainer targets = new SimpleContainer(MAX_JOBS) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            JobRequesterBlockEntity.this.setChanged();
        }
    };
    /** Card slots, one card each: up to four Stack Upgrades. */
    private final SimpleContainer upgrades = new SimpleContainer(MAX_UPGRADES) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return UpgradeItem.is(stack, UpgradeItem.Type.STACK) && UpgradeItem.roomFor(this, slot, UpgradeItem.Type.STACK, MAX_UPGRADES);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            JobRequesterBlockEntity.this.setChanged();
        }
    };
    private final Settings[] settings = new Settings[MAX_JOBS];
    // What each job is doing (not saved: worked out again within half a second)
    private final int[] status = new int[MAX_JOBS];
    /** Most ingredients listed as short for one job. */
    public static final int MAX_SHORT = 8;
    /** What each job waiting for ingredients is short of (empty for every other status). Not saved. */
    private final List<List<dev.ironvault.packet.ResourceEntry>> shortOf = new ArrayList<>(java.util.Collections.nCopies(MAX_JOBS, List.of()));
    private final long[] crafting = new long[MAX_JOBS];
    private final long[] retryAt = new long[MAX_JOBS];
    private final int[] backoff = new int[MAX_JOBS];

    public JobRequesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JOB_REQUESTER.get(), pos, state);
        Arrays.fill(settings, Settings.DEFAULT);
    }

    public SimpleContainer targets() {
        return targets;
    }

    public SimpleContainer upgrades() {
        return upgrades;
    }

    /** Job rows in use: one, plus one per Stack Upgrade. */
    public static int unlockedRows(net.minecraft.world.Container upgrades) {
        return 1 + Math.min(MAX_UPGRADES, UpgradeItem.count(upgrades, UpgradeItem.Type.STACK));
    }

    public int unlockedJobs() {
        return COLUMNS * unlockedRows(upgrades);
    }

    public Settings settings(int job) {
        return settings[job];
    }

    public int status(int job) {
        return status[job];
    }

    /** How many items this job's running crafting job makes (0 when none is running). */
    public long crafting(int job) {
        return crafting[job];
    }

    /** What a job slot stands for: the item, the fluid of a fluid marker, or the chemical of a chemical marker. */
    public static Resource resource(ItemStack target) {
        var chemical = GhostChemical.resource(target);
        if (!chemical.isEmpty()) return chemical;
        FluidResource fluid = GhostFluid.resource(target);
        return fluid.isEmpty() ? ItemResource.of(target) : fluid;
    }

    /** How much of an item, or how many mB of a fluid, the network holds. */
    static long stock(StorageNetwork network, Resource resource) {
        return network.countAny(resource);
    }

    /** Picks the item (or fluid) a job keeps in stock; a new one starts with fresh settings (switched off). */
    public void setTarget(int job, ItemStack stack) {
        if (job < 0 || job >= MAX_JOBS) return;
        ItemStack old = targets.getItem(job);
        ItemStack target = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(old, target)) return;
        targets.setItem(job, target);
        settings[job] = target.isEmpty() ? Settings.DEFAULT : Settings.forItem(target);
        reset(job);
    }

    /** Ticks or unticks a job. */
    public void toggle(int job) {
        if (job < 0 || job >= MAX_JOBS || targets.getItem(job).isEmpty()) return;
        Settings s = settings[job];
        settings[job] = new Settings(!s.enabled(), s.batch(), s.max(), s.keep());
        reset(job);
    }

    public void edit(int job, int batch, int max, int keep) {
        if (job < 0 || job >= MAX_JOBS || targets.getItem(job).isEmpty()) return;
        settings[job] = new Settings(settings[job].enabled(), batch, max, keep).clamped();
        reset(job);
    }

    /** Settings changed: look again at the next check. */
    private void reset(int job) {
        retryAt[job] = 0;
        backoff[job] = 0;
        if (status[job] != STATUS_CRAFTING) status[job] = settings[job].enabled() ? STATUS_WAITING : STATUS_OFF;
        setChanged();
    }

    @Override
    public int energyUpkeep() {
        return UPKEEP;
    }

    // ------------------------------------------------------------------ requesting

    public void serverTick() {
        if (!(level instanceof ServerLevel)) return;
        long now = level.getGameTime();
        if (Math.floorMod(now + worldPosition.asLong(), CHECK_INTERVAL) != 0) return;
        check(now);
    }

    /** Looks at every job once: what it's doing, and whether to ask for a batch. */
    void check(long now) {
        if (level == null) return;
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        boolean online = network != null && network.isPowered();
        GlobalPos here = GlobalPos.of(level.dimension(), worldPosition);
        Map<Integer, Long> running = new HashMap<>();
        if (online) {
            for (AutocrafterBlockEntity crafter : network.autocrafters()) {
                for (CraftingJob job : crafter.jobs()) {
                    CraftingJob.Source source = job.source();
                    if (source != null && source.pos().equals(here)) running.merge(source.row(), (long) job.amount, Long::sum);
                }
            }
        }
        int unlocked = unlockedJobs();
        Map<Resource, Long> snapshot = null;
        Map<Resource, List<PatternData>> patterns = null;
        int plans = 0;
        for (int i = 0; i < MAX_JOBS; i++) {
            ItemStack target = targets.getItem(i);
            Long run = running.get(i);
            crafting[i] = run == null ? 0 : run;
            if (target.isEmpty() || i >= unlocked) {
                status[i] = STATUS_OFF;
                continue;
            }
            Settings s = settings[i];
            if (run != null) {
                // An unticked job's last batch still finishes
                status[i] = STATUS_CRAFTING;
                continue;
            }
            if (!s.enabled()) {
                status[i] = STATUS_OFF;
                continue;
            }
            if (!online) {
                status[i] = STATUS_OFFLINE;
                continue;
            }
            Resource item = resource(target);
            long stock = stock(network, item);
            if (stock >= s.max()) {
                status[i] = STATUS_STOCKED;
                backoff[i] = 0;
                retryAt[i] = 0;
                continue;
            }
            if (status[i] == STATUS_CRAFTING || status[i] == STATUS_STOCKED) status[i] = STATUS_WAITING;
            if (now < retryAt[i] || plans >= PLANS_PER_CHECK) continue;
            if (patterns == null) patterns = network.patterns();
            if (!patterns.containsKey(item)) {
                failed(i, STATUS_NO_PATTERN, now);
                continue;
            }
            if (snapshot == null) snapshot = network.resourceStock();
            plans++;
            int amount = (int) Math.min(s.batch(), s.max() - stock);
            Map<Resource, Long> shortage = new java.util.LinkedHashMap<>();
            int result = request(network, new CraftingJob.Source(here, i), item, amount, s.keep(), snapshot, patterns, shortage);
            shortOf.set(i, shortList(shortage));
            if (result == STATUS_CRAFTING) {
                status[i] = STATUS_CRAFTING;
                crafting[i] = amount;
                backoff[i] = 0;
                retryAt[i] = 0;
                snapshot = null; // the job took its ingredients
            } else {
                failed(i, result, now);
            }
        }
        for (int i = 0; i < MAX_JOBS; i++) {
            if (status[i] != STATUS_MISSING && status[i] != STATUS_KEEPING) shortOf.set(i, List.of());
        }
    }

    /** The biggest shortfalls first, at most {@link #MAX_SHORT}. */
    private static List<dev.ironvault.packet.ResourceEntry> shortList(Map<Resource, Long> shortage) {
        if (shortage.isEmpty()) return List.of();
        return shortage.entrySet().stream()
                .sorted(Map.Entry.<Resource, Long>comparingByValue().reversed())
                .limit(MAX_SHORT)
                .map(e -> new dev.ironvault.packet.ResourceEntry(e.getKey(), e.getValue()))
                .toList();
    }

    private void failed(int job, int why, long now) {
        status[job] = why;
        backoff[job] = backoff[job] == 0 ? MIN_BACKOFF : Math.min(MAX_BACKOFF, backoff[job] * 2);
        retryAt[job] = now + backoff[job];
    }

    /** Asks for {@code amount} of {@code item}; returns {@link #STATUS_CRAFTING} if a job started, or why not. */
    public static int request(StorageNetwork network, CraftingJob.Source source, Resource item, int amount, int keep,
                       Map<Resource, Long> snapshot, Map<Resource, List<PatternData>> patterns) {
        return request(network, source, item, amount, keep, snapshot, patterns, null);
    }

    /**
     * As above; when ingredients are short, also fills {@code shortOut} with how much of each is missing (for
     * {@link #STATUS_KEEPING}, how far each would drop below the amount to keep).
     */
    public static int request(StorageNetwork network, CraftingJob.Source source, Resource item, int amount, int keep,
                       Map<Resource, Long> snapshot, Map<Resource, List<PatternData>> patterns, @Nullable Map<Resource, Long> shortOut) {
        CraftingPlan plan = network.plan(item, amount, keep > 0 ? spare(snapshot, keep) : snapshot, patterns);
        if (!plan.isPossible()) {
            int why = STATUS_MISSING;
            CraftingPlan fullPlan = plan;
            if (keep > 0) {
                fullPlan = network.plan(item, amount, snapshot, patterns);
                if (fullPlan.isPossible()) why = STATUS_KEEPING;
            }
            if (shortOut != null) shortOut.putAll(why == STATUS_KEEPING ? plan.missing : fullPlan.missing);
            return why;
        }
        List<AutocrafterBlockEntity> crafters = network.autocrafters();
        if (crafters.isEmpty()) return STATUS_NO_AUTOCRAFTER;
        AutocrafterBlockEntity crafter = JobPlacement.pick(crafters, plan);
        if (crafter == null) return JobPlacement.anyFits(crafters, plan) ? STATUS_BUSY : STATUS_NO_MEMORY;
        CraftingJob job = CraftingJob.start(plan, network, null, source);
        if (job == null) return STATUS_WAITING; // storage changed under the plan: look again shortly
        crafter.addJob(job);
        return STATUS_CRAFTING;
    }

    /** What storage holds above the amount to keep of everything ({@code keep} buckets of fluids). */
    /** What's left of each resource above {@code keep}: a live read-only view, nothing copied. */
    static Map<Resource, Long> spare(Map<Resource, Long> snapshot, int keep) {
        return new SpareStock(snapshot, keep);
    }

    private static final class SpareStock extends java.util.AbstractMap<Resource, Long> implements StockView {
        private final Map<Resource, Long> stock;
        private final int keep;
        private java.util.@Nullable Set<Map.Entry<Resource, Long>> entries;

        SpareStock(Map<Resource, Long> stock, int keep) {
            this.stock = stock;
            this.keep = keep;
        }

        /** Fluids and chemicals keep that many buckets. */
        private long keepOf(Object r) {
            return r instanceof Resource res && Resources.bucketed(res) ? keep * 1000L : keep;
        }

        @Override
        public @Nullable Long get(Object key) {
            Long n = stock.get(key);
            if (n == null) return null;
            long k = keepOf(key);
            return n > k ? n - k : null;
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }

        @Override
        public Long getOrDefault(Object key, Long fallback) {
            Long n = get(key);
            return n != null ? n : fallback;
        }

        @Override
        public java.util.Set<Map.Entry<Resource, Long>> entrySet() {
            if (entries == null) {
                Map<Resource, Long> spare = new HashMap<>();
                stock.forEach((r, n) -> {
                    long k = keepOf(r);
                    if (n > k) spare.put(r, n - k);
                });
                entries = java.util.Collections.unmodifiableMap(spare).entrySet();
            }
            return entries;
        }

        @Override
        public java.util.Collection<net.neoforged.neoforge.transfer.item.ItemResource> itemVariants(net.minecraft.world.item.Item item) {
            if (stock instanceof StockView view) return view.itemVariants(item);
            List<net.neoforged.neoforge.transfer.item.ItemResource> list = new ArrayList<>();
            for (Resource r : stock.keySet()) if (r instanceof net.neoforged.neoforge.transfer.item.ItemResource i && i.is(item)) list.add(i);
            return list;
        }
    }


    // ------------------------------------------------------------------ saving, menu

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("targets"), targets.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        output.store("settings", Settings.CODEC.listOf(), List.of(settings));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        targets.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("targets"), targets.getItems());
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        UpgradeItem.spread(upgrades);
        Arrays.fill(settings, Settings.DEFAULT);
        List<Settings> saved = input.read("settings", Settings.CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < Math.min(MAX_JOBS, saved.size()); i++) settings[i] = saved.get(i).clamped();
    }

    /** Broken: the Stack Upgrades drop. Running jobs carry on. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, upgrades);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new JobRequesterMenu(id, inventory, targets, upgrades, this);
    }

    @Override
    public Result quickInsert(ItemStack stack, Player player) {
        return UpgradeItem.is(stack, UpgradeItem.Type.STACK) ? QuickInsertTarget.insertOne(upgrades, stack) : Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }

    /** Every job's settings and state, for the screen. */
    public List<JobRequesterMenu.JobView> views(@Nullable StorageNetwork network) {
        List<JobRequesterMenu.JobView> views = new ArrayList<>(MAX_JOBS);
        for (int i = 0; i < MAX_JOBS; i++) {
            ItemStack target = targets.getItem(i);
            long stock = !target.isEmpty() && network != null ? stock(network, resource(target)) : 0;
            Settings s = settings[i];
            views.add(new JobRequesterMenu.JobView(s.enabled(), s.batch(), s.max(), s.keep(), status[i], stock, crafting[i], shortOf.get(i)));
        }
        return views;
    }
}
