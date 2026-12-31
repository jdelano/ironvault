package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * A running crafting job. Its ingredients (items and fluids) were taken from storage when it started and
 * are held in the job's buffer, so other players can't use them up. Intermediates it crafts (everything
 * but the target) go into the Autocrafter's {@link CraftingMemory} until a later step uses them; steps use
 * what is in memory before the buffer. If memory is full, or there is none, they stay in the buffer.
 * The target goes into storage as soon as each one is made (into the buffer only while storage is full).
 * A processing step hands its inputs to a Pattern Provider and then waits for the main output: items and
 * fluid entering the network are credited to the job until it has what it is waiting for.
 */
public class CraftingJob {
    public static final int STATUS_RUNNING = 0;
    public static final int STATUS_WAITING_INPUT = 1;
    public static final int STATUS_OUTPUT_BLOCKED = 2;
    /** A processing step found no Pattern Provider with a machine that has room. */
    public static final int STATUS_NO_MACHINE = 3;
    /** Every step has run; waiting for machines to return their outputs. */
    public static final int STATUS_WAITING_RESULTS = 4;

    private record Entry(Resource resource, long amount) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Resources.CODEC.fieldOf("resource").forGetter(Entry::resource),
                Codec.LONG.fieldOf("amount").forGetter(Entry::amount)).apply(i, Entry::new));
    }

    /** A machine a processing step (by index) handed a batch to, whose results haven't all come back yet. */
    public record Machine(GlobalPos pos, int step) {
        static final Codec<Machine> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Machine::pos),
                Codec.INT.fieldOf("step").forGetter(Machine::step)).apply(i, Machine::new));
    }

    /** The Job Requester (and which of its rows) that started a job, so it asks for one job per row at a time. */
    public record Source(GlobalPos pos, int row) {
        static final Codec<Source> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Source::pos),
                Codec.INT.fieldOf("row").forGetter(Source::row)).apply(i, Source::new));
    }

    /** At most this many machines are remembered per job. */
    private static final int MAX_MACHINES = 16;

    public record StepState(PatternData pattern, int crafts, int done) {
        static final Codec<StepState> CODEC = RecordCodecBuilder.create(i -> i.group(
                PatternData.CODEC.fieldOf("pattern").forGetter(StepState::pattern),
                Codec.INT.fieldOf("crafts").forGetter(StepState::crafts),
                Codec.INT.fieldOf("done").forGetter(StepState::done)).apply(i, StepState::new));
    }

    public static final Codec<CraftingJob> CODEC = RecordCodecBuilder.create(i -> i.group(
            Resources.CODEC.fieldOf("target").forGetter(j -> j.target),
            Codec.INT.fieldOf("amount").forGetter(j -> j.amount),
            StepState.CODEC.listOf().fieldOf("steps").forGetter(j -> j.steps),
            Codec.INT.fieldOf("step").forGetter(j -> j.stepIndex),
            Entry.CODEC.listOf().fieldOf("buffer").forGetter(CraftingJob::bufferEntries),
            UUIDUtil.CODEC.optionalFieldOf("requester").forGetter(j -> Optional.ofNullable(j.requester)),
            Entry.CODEC.listOf().optionalFieldOf("awaiting", List.of()).forGetter(CraftingJob::awaitingEntries),
            Codec.LONG.optionalFieldOf("memory_items", 0L).forGetter(j -> j.memoryItems),
            Codec.INT.optionalFieldOf("memory_types", 0).forGetter(j -> j.memoryTypes),
            Codec.LONG.optionalFieldOf("memory_fluid", 0L).forGetter(j -> j.memoryFluid),
            Codec.INT.optionalFieldOf("memory_fluid_types", 0).forGetter(j -> j.memoryFluidTypes),
            Machine.CODEC.listOf().optionalFieldOf("machines", List.of()).forGetter(j -> j.machines),
            Source.CODEC.optionalFieldOf("source").forGetter(j -> Optional.ofNullable(j.source)),
            Entry.CODEC.listOf().optionalFieldOf("byproducts", List.of()).forGetter(CraftingJob::byproductEntries)
    ).apply(i, CraftingJob::new));

    public final Resource target;
    public final int amount;
    private final List<StepState> steps;
    private int stepIndex;
    private final Map<Resource, Long> buffer = new LinkedHashMap<>();
    /** Outputs of processing steps still to come back from machines. */
    private final Map<Resource, Long> awaiting = new LinkedHashMap<>();
    /**
     * Byproducts of processing steps the plan counts on for later steps: kept when they come back, but not
     * waited for (a machine may make them only by chance; a step short of them takes from storage instead).
     */
    private final Map<Resource, Long> byproducts = new LinkedHashMap<>();
    private final @Nullable UUID requester;
    /** The crafting memory the plan said this job needs (most intermediate items, and kinds, held at once). */
    private final long memoryItems;
    private final int memoryTypes;
    /** The same for fluids made along the way, in millibuckets. */
    private final long memoryFluid;
    private final int memoryFluidTypes;
    /** Machines working on this job's processing steps, oldest first. */
    private final List<Machine> machines = new ArrayList<>();
    /** The Job Requester row that asked for this job, if one did. */
    private final @Nullable Source source;
    private int status = STATUS_RUNNING;
    /** How many spare Autocrafters did work on this job in its last operation (not saved). */
    private int helpers;

    private CraftingJob(Resource target, int amount, List<StepState> steps, int stepIndex, List<Entry> buffer, Optional<UUID> requester,
                        List<Entry> awaiting, long memoryItems, int memoryTypes, long memoryFluid, int memoryFluidTypes,
                        List<Machine> machines, Optional<Source> source, List<Entry> byproducts) {
        this.target = target;
        this.amount = amount;
        this.steps = new ArrayList<>(steps);
        this.stepIndex = stepIndex;
        for (Entry e : buffer) this.buffer.merge(e.resource(), e.amount(), Long::sum);
        this.requester = requester.orElse(null);
        for (Entry e : awaiting) this.awaiting.merge(e.resource(), e.amount(), Long::sum);
        this.memoryItems = memoryItems;
        this.memoryTypes = memoryTypes;
        this.memoryFluid = memoryFluid;
        this.memoryFluidTypes = memoryFluidTypes;
        this.machines.addAll(machines);
        this.source = source.orElse(null);
        for (Entry e : byproducts) this.byproducts.merge(e.resource(), e.amount(), Long::sum);
    }

    /** Starts a job from a plan, taking its ingredients out of the network. Returns null if they are no longer there. */
    public static @Nullable CraftingJob start(CraftingPlan plan, StorageNetwork network, @Nullable UUID requester) {
        return start(plan, network, requester, null);
    }

    /** As {@link #start(CraftingPlan, StorageNetwork, UUID)}, for a job a Job Requester asked for. */
    public static @Nullable CraftingJob start(CraftingPlan plan, StorageNetwork network, @Nullable UUID requester, @Nullable Source source) {
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            return startNow(plan, network, requester, source);
        } finally {
            dev.ironvault.TickProfiler.end("network: starting a crafting job", profile);
        }
    }

    private static @Nullable CraftingJob startNow(CraftingPlan plan, StorageNetwork network, @Nullable UUID requester, @Nullable Source source) {
        Map<Resource, Long> taken = new LinkedHashMap<>();
        for (Map.Entry<Resource, Long> e : plan.reserve.entrySet()) {
            long got = network.extractAny(e.getKey(), e.getValue(), false);
            taken.merge(e.getKey(), got, Long::sum);
            if (got < e.getValue()) {
                taken.forEach((res, amt) -> network.store(res, amt, false));
                return null;
            }
        }
        List<StepState> steps = new ArrayList<>();
        for (CraftingPlan.Step s : plan.steps) steps.add(new StepState(s.pattern(), s.crafts(), 0));
        List<Entry> entries = new ArrayList<>();
        taken.forEach((r, a) -> entries.add(new Entry(r, a)));
        List<Entry> expected = new ArrayList<>();
        plan.fromByproducts.forEach((r, a) -> expected.add(new Entry(r, a)));
        return new CraftingJob(plan.target, plan.amount, steps, 0, entries, Optional.ofNullable(requester), List.of(),
                plan.memoryItems(), plan.memoryTypes(), plan.memoryFluid(), plan.memoryFluidTypes(), List.of(), Optional.ofNullable(source),
                expected);
    }

    private List<Entry> bufferEntries() {
        List<Entry> list = new ArrayList<>();
        buffer.forEach((r, a) -> list.add(new Entry(r, a)));
        return list;
    }

    private List<Entry> byproductEntries() {
        List<Entry> list = new ArrayList<>();
        byproducts.forEach((r, a) -> list.add(new Entry(r, a)));
        return list;
    }

    private List<Entry> awaitingEntries() {
        List<Entry> list = new ArrayList<>();
        awaiting.forEach((r, a) -> list.add(new Entry(r, a)));
        return list;
    }

    /** Every step has run (processing outputs may still be on their way). */
    public boolean stepsDone() {
        return stepIndex >= steps.size();
    }

    /** Every step has run and every processing output has come back. */
    public boolean isFinished() {
        return stepsDone() && awaiting.isEmpty();
    }

    public boolean isAwaiting() {
        return !awaiting.isEmpty();
    }

    /** How much of an item or fluid this job is still waiting for. */
    public long awaited(Resource resource) {
        return awaiting.getOrDefault(resource, 0L);
    }

    public Map<Resource, Long> awaitingView() {
        return java.util.Collections.unmodifiableMap(awaiting);
    }

    public long memoryItems() {
        return memoryItems;
    }

    public int memoryTypes() {
        return memoryTypes;
    }

    public long memoryFluid() {
        return memoryFluid;
    }

    public int memoryFluidTypes() {
        return memoryFluidTypes;
    }

    /**
     * Takes up to {@code amount} of an item or fluid that is entering the network, if this job is waiting for
     * it. Returns how much it took (or would take, when simulating).
     */
    public long credit(Resource resource, long amount, boolean simulate, CraftingMemory memory, @Nullable StorageNetwork network) {
        long want = awaiting.getOrDefault(resource, 0L);
        long awaited = Math.max(0, Math.min(want, amount));
        // Byproducts a later step will use are kept too, while that step hasn't run yet
        long extra = stepsDone() ? 0 : Math.max(0, Math.min(byproducts.getOrDefault(resource, 0L), amount - awaited));
        long taken = awaited + extra;
        if (taken <= 0 || simulate) return taken;
        if (awaited > 0 && awaited == want) {
            awaiting.remove(resource);
            // Everything that output was awaited from is back: its machines are done with this job
            machines.removeIf(m -> m.step() >= steps.size() || steps.get(m.step()).pattern().mainOutput().equals(resource));
        } else if (awaited > 0) {
            awaiting.put(resource, want - awaited);
        }
        if (extra > 0) {
            long left = byproducts.get(resource) - extra;
            if (left > 0) byproducts.put(resource, left);
            else byproducts.remove(resource);
        }
        keep(resource, taken, memory, network);
        if (awaiting.isEmpty() && stepsDone()) status = STATUS_RUNNING;
        return taken;
    }

    public void setWaitingForResults() {
        status = STATUS_WAITING_RESULTS;
    }

    public int stepIndex() {
        return stepIndex;
    }

    public int stepCount() {
        return steps.size();
    }

    /** The step being crafted, or null once every step is done (the job may still await a machine's results). */
    public @Nullable StepState currentStep() {
        return stepIndex < steps.size() ? steps.get(stepIndex) : null;
    }

    public int status() {
        return status;
    }

    /** How many spare Autocrafters worked on this job in its last operation. */
    public int helpers() {
        return helpers;
    }

    public void setHelpers(int helpers) {
        this.helpers = helpers;
    }

    /** Spare Autocrafters that worked on this job since its owner's last operation (not saved). */
    private int helpedSince;

    /** How many spare Autocrafters worked on it since this was last asked; the owner asks once per operation. */
    public int takeHelpers() {
        int n = helpedSince;
        helpedSince = 0;
        return n;
    }

    /**
     * A spare Autocrafter's turn on this job, in its own operation: like a helper in {@link #tick}, up to its crafts on
     * each of as many steps as it has lanes, the current step topped up from storage and later ones only from what's
     * in hand. @return the first step it worked on, or -1 if it found nothing to do.
     */
    public int help(ServerLevel level, StorageNetwork network, Worker worker, CraftingMemory memory) {
        int first = -1;
        int lanes = worker.lanes();
        for (int i = stepIndex; i < steps.size() && lanes > 0; i++) {
            if (finished(i)) continue;
            boolean current = i == stepIndex;
            int done = 0;
            while (done < worker.crafts() && !finished(i)) {
                int got = attemptMany(level, network, i, memory, current, worker.crafts() - done);
                if (got == 0) break;
                done += got;
            }
            if (done == 0) continue;
            lanes--;
            if (first < 0) first = i;
        }
        advance();
        if (first >= 0) helpedSince++;
        return first;
    }

    /**
     * The status to show: a job whose processing results are still out is waiting for its machines, even when
     * its next step lacks ingredients (they are those results) or every machine is full (they are busy with it).
     */
    public int displayStatus() {
        if (isAwaiting() && (stepsDone() || !machines.isEmpty() && (status == STATUS_WAITING_INPUT || status == STATUS_NO_MACHINE))) {
            return STATUS_WAITING_RESULTS;
        }
        return status;
    }

    /** Machines working on this job's processing steps (results still to come back), oldest first. */
    public List<Machine> machines() {
        return java.util.Collections.unmodifiableList(machines);
    }

    public StepState step(int index) {
        return steps.get(index);
    }

    /**
     * How far along the job is, 0..1: each step counts the same, a processing batch only once its result is
     * back. {@code partial} says how much of a step's main output (by step index) its machines have under way
     * (part-cooked, or done but not yet collected), so the progress moves while a machine works.
     */
    public double progress(java.util.function.IntToDoubleFunction partial) {
        if (steps.isEmpty()) return 0;
        Map<Resource, Long> left = new java.util.HashMap<>(awaiting);
        double sum = 0;
        // Outstanding results belong to the latest steps that make them
        for (int i = steps.size() - 1; i >= 0; i--) {
            StepState s = steps.get(i);
            if (s.crafts() <= 0) {
                sum += 1;
                continue;
            }
            double done = s.done();
            PatternData p = s.pattern();
            if (p.processing() && s.done() > 0) {
                Resource out = p.mainOutput();
                long per = Math.max(1, p.mainAmount());
                long outLeft = left.getOrDefault(out, 0L);
                long mine = Math.min(outLeft, s.done() * per);
                if (mine > 0) left.put(out, outLeft - mine);
                double pending = (double) mine / per;
                done -= pending - Math.min(pending, Math.max(0, partial.applyAsDouble(i)) / per);
            }
            sum += Math.min(1, Math.max(0, done) / s.crafts());
        }
        return sum / steps.size();
    }

    public @Nullable Source source() {
        return source;
    }

    public @Nullable UUID requester() {
        return requester;
    }

    private long take(Resource res, long amount) {
        long have = buffer.getOrDefault(res, 0L);
        long taken = Math.min(have, amount);
        if (taken == have) buffer.remove(res);
        else buffer.put(res, have - taken);
        return taken;
    }

    /** Uses up ingredients for a craft: intermediates in memory first, then the buffer. */
    private void consume(Resource res, long amount, CraftingMemory memory) {
        long fromMemory = memory.extract(res, amount, false);
        if (fromMemory < amount) take(res, amount - fromMemory);
    }

    /**
     * Keeps something the job made. The target goes into storage right away (no later step needs it: a
     * plan never uses its own target); intermediates go to memory while there's room. What doesn't fit
     * waits in the buffer.
     */
    private void keep(Resource res, long amount, CraftingMemory memory, @Nullable StorageNetwork network) {
        keep(res, amount, memory, network, false);
    }

    /** As above; {@code isTarget} also sends a result that only carries other data than the target (a charge) to storage. */
    private void keep(Resource res, long amount, CraftingMemory memory, @Nullable StorageNetwork network, boolean isTarget) {
        long stored;
        if (isTarget || res.equals(target)) stored = network == null ? 0 : network.store(res, amount, false);
        else stored = memory.insert(res, amount, false);
        if (stored < amount) buffer.merge(res, amount - stored, Long::sum);
    }

    /** What one attempt at a craft (or processing batch) came to. */
    private enum Attempt { DONE, NO_INPUT, NO_MACHINE }

    /** Performs up to {@code crafts} crafts (or processing batches) of the current step. */
    public void tick(ServerLevel level, StorageNetwork network, int crafts, CraftingMemory memory) {
        tick(level, network, crafts, 1, memory);
    }

    /**
     * One Autocrafter's share of an operation on a job: up to {@code crafts} crafts (or processing batches) on each of
     * up to {@code lanes} different steps.
     */
    public record Worker(int crafts, int lanes) {
    }

    /**
     * Performs up to {@code crafts} crafts of the current step and, with more than one lane, up to
     * {@code crafts} crafts each of as many as {@code lanes - 1} later steps whose ingredients are already in
     * hand (in the buffer or memory; nothing is taken from storage for them). A later step never blocks: it
     * just waits its turn. Steps that make an item always come before the steps that use it, so running
     * later steps early only uses their own share and can't hold up the current one.
     */
    public void tick(ServerLevel level, StorageNetwork network, int crafts, int lanes, CraftingMemory memory) {
        tick(level, network, List.of(new Worker(crafts, lanes)), memory);
    }

    /**
     * One operation of the job, shared out between Autocrafters: the first worker runs it, the rest are spare
     * Autocrafters on the network helping. The first worker's first lane works on the current step as
     * {@link #tick(ServerLevel, StorageNetwork, int, int, CraftingMemory)} describes, and its other lanes on later steps.
     * Each helper's lanes then take the earliest steps that can run: the current step (topping up from storage, so a
     * long step goes faster for every helper) or, while it waits, a later step whose ingredients are in hand. One
     * Autocrafter's lanes each work a different step; several Autocrafters may work the same one.
     *
     * @return for each worker, the first step it did any work on, or -1 if it found nothing it could do
     */
    public int[] tick(ServerLevel level, StorageNetwork network, List<Worker> workers, CraftingMemory memory) {
        int[] worked = new int[workers.size()];
        java.util.Arrays.fill(worked, -1);
        if (workers.isEmpty()) return worked;
        java.util.Set<Integer> blocked = new java.util.HashSet<>();
        Worker owner = workers.getFirst();
        int first = stepIndex;
        int budget = owner.crafts();
        while (budget > 0 && !stepsDone()) {
            int at = stepIndex;
            int done = attemptMany(level, network, at, memory, true, budget);
            if (done == 0) {
                status = lastFailure == Attempt.NO_MACHINE ? STATUS_NO_MACHINE : STATUS_WAITING_INPUT;
                blocked.add(at);
                break;
            }
            budget -= done;
            status = STATUS_RUNNING;
            if (worked[0] < 0) worked[0] = first;
            advance();
        }
        for (int w = 0; w < workers.size(); w++) {
            Worker worker = workers.get(w);
            java.util.Set<Integer> mine = new java.util.HashSet<>();
            int lanes = worker.lanes();
            if (w == 0) {
                // The owner's first lane had the current step
                lanes--;
                mine.add(stepIndex);
            }
            for (int i = stepIndex; i < steps.size() && lanes > 0; i++) {
                if (finished(i) || blocked.contains(i) || mine.contains(i)) continue;
                boolean current = i == stepIndex;
                int done = 0;
                boolean stuck = false;
                while (done < worker.crafts() && !finished(i)) {
                    int got = attemptMany(level, network, i, memory, current, worker.crafts() - done);
                    if (got == 0) {
                        stuck = true;
                        break;
                    }
                    done += got;
                }
                if (stuck) blocked.add(i);
                if (done == 0) continue;
                mine.add(i);
                lanes--;
                if (worked[w] < 0) worked[w] = i;
            }
            advance();
        }
        return worked;
    }

    private boolean finished(int index) {
        StepState step = steps.get(index);
        return step.done() >= step.crafts();
    }

    /** Moves past steps that are finished (later ones may have finished early, in another lane). */
    private void advance() {
        while (stepIndex < steps.size() && finished(stepIndex)) stepIndex++;
    }

    /** Why the last {@link #attemptMany} did nothing. */
    private Attempt lastFailure = Attempt.NO_INPUT;

    /**
     * Up to {@code max} crafts of step {@code index}. A plain crafting, stonecutting or smithing pattern does them all at
     * once: one recipe lookup, its ingredients and results moved in bulk, so a fast Autocrafter can do thousands a tick.
     * Processing patterns (one batch to a machine at a time) and patterns with substitutes (each craft may use other
     * items) go one at a time. @return how many were done; when none, {@link #lastFailure} says why.
     */
    private int attemptMany(ServerLevel level, StorageNetwork network, int index, CraftingMemory memory, boolean topUp, int max) {
        StepState step = steps.get(index);
        PatternData pattern = step.pattern();
        // A Level Emitter set to craft takes the whole step at once: nothing goes in, the job waits for it all to come in
        net.minecraft.core.GlobalPos emitter = pattern.processing() && pattern.ingredients().isEmpty() ? network.emitToCraft(pattern) : null;
        if (emitter != null) {
            int n = step.crafts() - step.done();
            if (n <= 0) return 0;
            noteMachine(new Machine(emitter, index));
            awaiting.merge(pattern.mainOutput(), pattern.mainAmount() * n, Long::sum);
            steps.set(index, new StepState(pattern, step.crafts(), step.done() + n));
            return n;
        }
        if (pattern.processing() || pattern.substitutes()) {
            long profile = dev.ironvault.TickProfiler.begin();
            int done = 0;
            while (done < max && !finished(index)) {
                Attempt result = attempt(level, network, index, memory, topUp);
                if (result != Attempt.DONE) {
                    lastFailure = result;
                    break;
                }
                done++;
            }
            dev.ironvault.TickProfiler.end(pattern.processing() ? "job: batches to machines, one at a time" : "job: crafts with substitutes, one at a time", profile);
            dev.ironvault.TickProfiler.count("job: batches and crafts one at a time (count)", done);
            return done;
        }
        int n = Math.min(max, step.crafts() - step.done());
        if (n <= 0) return 0;
        Map<Resource, Long> need = pattern.ingredients();
        for (Map.Entry<Resource, Long> e : need.entrySet()) {
            long per = e.getValue();
            long have = buffer.getOrDefault(e.getKey(), 0L) + memory.amount(e.getKey());
            if (topUp && have < per * n) {
                long got = network.extractAny(e.getKey(), per * n - have, false);
                if (got > 0) buffer.merge(e.getKey(), got, Long::sum);
                have += got;
            }
            n = (int) Math.min(n, have / per);
            if (n <= 0) {
                lastFailure = Attempt.NO_INPUT;
                return 0;
            }
        }
        PatternRecipes.Crafted crafted = PatternRecipes.craft(pattern, pattern.inputs(), level);
        if (crafted == null) {
            lastFailure = Attempt.NO_INPUT;
            return 0;
        }
        final long times = n;
        need.forEach((res, count) -> consume(res, count * times, memory));
        ItemStack result = crafted.result();
        if (!result.isEmpty()) keep(ItemResource.of(result), result.getCount() * times, memory, network);
        for (ItemStack r : crafted.remainders()) {
            if (!r.isEmpty()) buffer.merge(ItemResource.of(r), r.getCount() * times, Long::sum);
        }
        steps.set(index, new StepState(pattern, step.crafts(), step.done() + n));
        return n;
    }

    /**
     * One craft or processing batch of step {@code index}. With {@code topUp}, missing ingredients are taken
     * from storage (e.g. after a reload lost track of them); without, the step only runs on what's in hand.
     */
    private Attempt attempt(ServerLevel level, StorageNetwork network, int index, CraftingMemory memory, boolean topUp) {
        StepState step = steps.get(index);
        if (step.pattern().substitutes()) {
            Attempt substituted = attemptWithSubstitutes(level, network, index, memory, topUp);
            if (substituted != null) return substituted;
        }
        Map<Resource, Long> need = step.pattern().ingredients();
        for (Map.Entry<Resource, Long> e : need.entrySet()) {
            long have = buffer.getOrDefault(e.getKey(), 0L) + memory.amount(e.getKey());
            if (topUp && have < e.getValue()) {
                long got = network.extractAny(e.getKey(), e.getValue() - have, false);
                if (got > 0) buffer.merge(e.getKey(), got, Long::sum);
                have += got;
            }
            if (have < e.getValue()) return Attempt.NO_INPUT;
        }
        if (step.pattern().processing()) {
            GlobalPos machine = null;
            // Providers whose machines had no room earlier this tick aren't asked again until the next
            for (PatternProviderLogic p : network.providersWith(step.pattern())) {
                if (network.hadNoRoom(p, step.pattern())) continue;
                if ((machine = p.push(step.pattern())) != null) break;
                network.noteNoRoom(p, step.pattern());
            }
            if (machine == null && step.pattern().ingredients().isEmpty()) machine = network.emitToCraft(step.pattern());
            if (machine == null) return Attempt.NO_MACHINE;
            noteMachine(new Machine(machine, index));
            need.forEach((res, count) -> consume(res, count, memory));
            awaiting.merge(step.pattern().mainOutput(), step.pattern().mainAmount(), Long::sum);
        } else {
            // A crafting-table, stonecutter or smithing-table recipe, done here
            PatternRecipes.Crafted crafted = PatternRecipes.craft(step.pattern(), step.pattern().inputs(), level);
            if (crafted == null) return Attempt.NO_INPUT;
            ItemStack result = crafted.result();
            List<ItemStack> remainders = crafted.remainders();
            need.forEach((res, count) -> consume(res, count, memory));
            if (!result.isEmpty()) keep(ItemResource.of(result), result.getCount(), memory, network);
            for (ItemStack r : remainders) {
                if (!r.isEmpty()) buffer.merge(ItemResource.of(r), (long) r.getCount(), Long::sum);
            }
        }
        steps.set(index, new StepState(step.pattern(), step.crafts(), step.done() + 1));
        return Attempt.DONE;
    }

    /**
     * One craft of a pattern that allows substitutes: each slot gets the encoded item if the job holds one,
     * otherwise another item the recipe takes there. A slot whose ingredient wears with each craft takes a worn
     * copy the job holds first, the most worn first (see {@link Reusables}). Returns null when the encoded grid
     * should be tried instead (no substitutes, or the mix doesn't make the result).
     */
    private @Nullable Attempt attemptWithSubstitutes(ServerLevel level, StorageNetwork network, int index, CraftingMemory memory, boolean topUp) {
        StepState step = steps.get(index);
        PatternData pattern = step.pattern();
        List<List<ItemResource>> alternatives = Substitutes.slots(pattern, level);
        Map<Resource, Reusables.Wear> wearing = Reusables.wearing(pattern, level);
        if (alternatives.isEmpty() && wearing.isEmpty() && !holdsCopies(pattern, memory, level)) return null;
        Optional<RecipeHolder<CraftingRecipe>> recipe = pattern.findRecipe(level);
        if (recipe.isEmpty()) return null;
        Map<Resource, Long> use = new LinkedHashMap<>();
        List<ItemStack> grid = new ArrayList<>(PatternData.INPUTS);
        boolean swapped = false;
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack encoded = pattern.inputs().get(i);
            if (encoded.isEmpty()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            ItemResource wanted = ItemResource.of(encoded);
            List<ItemResource> options = new ArrayList<>();
            Reusables.Wear wear = wearing.get(wanted);
            if (wear != null) options.addAll(wornCopies(wanted, wear, memory));
            if (!options.contains(wanted)) options.add(wanted);
            // Copies with other data the job holds (a charged jetpack for the uncharged one encoded)
            for (ItemResource copy : heldCopies(wanted, memory)) {
                if (!options.contains(copy) && Substitutes.acceptsVariant(pattern, wanted, copy, level)) options.add(copy);
            }
            if (!alternatives.isEmpty()) options.addAll(alternatives.get(i));
            ItemResource pick = null;
            for (ItemResource option : options) {
                if (held(option, memory) > use.getOrDefault(option, 0L)) {
                    pick = option;
                    break;
                }
            }
            if (pick == null && topUp) {
                for (ItemResource option : options) {
                    long got = network.extractAny(option, 1, false);
                    if (got > 0) {
                        buffer.merge(option, got, Long::sum);
                        pick = option;
                        break;
                    }
                }
            }
            if (pick == null) return Attempt.NO_INPUT;
            swapped |= !pick.equals(wanted);
            use.merge(pick, 1L, Long::sum);
            grid.add(pick.toStack(1));
        }
        if (!swapped) return null;
        CraftingRecipe craft = recipe.get().value();
        if (!Substitutes.makesResult(craft, grid, pattern, level)) return null;
        CraftingInput input = CraftingInput.of(3, 3, grid);
        ItemStack result = craft.assemble(input);
        NonNullList<ItemStack> remainders = craft.getRemainingItems(input);
        use.forEach((res, count) -> consume(res, count, memory));
        // A result carrying a substitute's data (the charge of the jetpack it was made from) is still the job's result
        if (!result.isEmpty()) keep(ItemResource.of(result), result.getCount(), memory, network, pattern.mainOutput().equals(target));
        for (ItemStack r : remainders) {
            if (!r.isEmpty()) buffer.merge(ItemResource.of(r), (long) r.getCount(), Long::sum);
        }
        steps.set(index, new StepState(pattern, step.crafts(), step.done() + 1));
        return Attempt.DONE;
    }

    /** Copies of an item the job holds (buffer or memory) that carry other data than {@code res} itself. */
    private List<ItemResource> heldCopies(ItemResource res, CraftingMemory memory) {
        java.util.Set<ItemResource> found = new java.util.LinkedHashSet<>();
        for (Resource r : buffer.keySet()) {
            if (r instanceof ItemResource item && item.getItem() == res.getItem() && !item.equals(res)) found.add(item);
        }
        for (Resource r : memory.contents().keySet()) {
            if (r instanceof ItemResource item && item.getItem() == res.getItem() && !item.equals(res)) found.add(item);
        }
        return new ArrayList<>(found);
    }

    /** Whether the job holds a copy with other data of an encoded ingredient that the pattern can use instead. */
    private boolean holdsCopies(PatternData pattern, CraftingMemory memory, ServerLevel level) {
        if (!pattern.substitutes()) return false;
        for (ItemStack encoded : pattern.inputs()) {
            if (encoded.isEmpty()) continue;
            ItemResource wanted = ItemResource.of(encoded);
            for (ItemResource copy : heldCopies(wanted, memory)) {
                if (Substitutes.acceptsVariant(pattern, wanted, copy, level)) return true;
            }
        }
        return false;
    }

    /** Copies of a wearing ingredient the job holds, worn or not, the most worn first. */
    private List<ItemResource> wornCopies(ItemResource res, Reusables.Wear wear, CraftingMemory memory) {
        java.util.Set<ItemResource> found = new java.util.LinkedHashSet<>();
        for (Resource r : buffer.keySet()) {
            if (r instanceof ItemResource item && Reusables.sameButWear(item, res)) found.add(item);
        }
        for (Resource r : memory.contents().keySet()) {
            if (r instanceof ItemResource item && Reusables.sameButWear(item, res)) found.add(item);
        }
        List<ItemResource> copies = new ArrayList<>(found);
        copies.removeIf(c -> wear.usesLeft(c) <= 0);
        copies.sort(java.util.Comparator.comparingLong(wear::usesLeft));
        return copies;
    }

    /** How much of {@code res} the job holds, in its buffer and in crafting memory. */
    private long held(Resource res, CraftingMemory memory) {
        return buffer.getOrDefault(res, 0L) + memory.amount(res);
    }

    private void noteMachine(Machine machine) {
        if (machines.contains(machine)) return;
        if (machines.size() == MAX_MACHINES) machines.removeFirst();
        machines.add(machine);
    }

    /** Moves everything in the buffer, and what is left in memory, into storage. Returns true once both are empty. */
    public boolean flush(StorageNetwork network, CraftingMemory memory) {
        boolean all = true;
        for (Map.Entry<Resource, Long> e : List.copyOf(buffer.entrySet())) {
            long stored = network.store(e.getKey(), e.getValue(), false);
            take(e.getKey(), stored);
            if (stored < e.getValue()) all = false;
        }
        if (!emptyMemory(network, memory)) all = false;
        status = all ? STATUS_RUNNING : STATUS_OUTPUT_BLOCKED;
        return buffer.isEmpty() && memory.isEmpty();
    }

    /** Moves what is in a crafting memory into storage. Returns true once it is empty. */
    public static boolean emptyMemory(StorageNetwork network, CraftingMemory memory) {
        for (Map.Entry<Resource, Long> e : memory.contents().entrySet()) {
            long fits = network.store(e.getKey(), e.getValue(), true);
            long taken = memory.extract(e.getKey(), fits, false);
            long stored = network.store(e.getKey(), taken, false);
            if (stored < taken) memory.insert(e.getKey(), taken - stored, false);
        }
        return memory.isEmpty();
    }

    /** Remaining items, e.g. to drop if the Autocrafter is broken mid-job (fluids can't be dropped). */
    public List<ItemStack> bufferStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        buffer.forEach((key, amount) -> {
            if (!(key instanceof ItemResource res)) return;
            long left = amount;
            while (left > 0) {
                int n = (int) Math.min(left, res.getMaxStackSize());
                stacks.add(res.toStack(n));
                left -= n;
            }
        });
        return stacks;
    }
}
