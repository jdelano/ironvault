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
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * A running crafting job. Its ingredients were taken from storage when it started and are held in
 * the job's buffer, so other players can't use them up; every craft consumes from and adds to the buffer.
 * A processing step hands its inputs to a Pattern Provider and then waits for the main output: items
 * entering the network are credited to the job until it has what it is waiting for.
 */
public class CraftingJob {
    public static final int STATUS_RUNNING = 0;
    public static final int STATUS_WAITING_INPUT = 1;
    public static final int STATUS_OUTPUT_BLOCKED = 2;
    /** A processing step found no Pattern Provider with a machine that has room. */
    public static final int STATUS_NO_MACHINE = 3;
    /** Every step has run; waiting for machines to return their outputs. */
    public static final int STATUS_WAITING_RESULTS = 4;

    private record Entry(ItemResource resource, long amount) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemResource.CODEC.fieldOf("resource").forGetter(Entry::resource),
                Codec.LONG.fieldOf("amount").forGetter(Entry::amount)).apply(i, Entry::new));
    }

    public record StepState(PatternData pattern, int crafts, int done) {
        static final Codec<StepState> CODEC = RecordCodecBuilder.create(i -> i.group(
                PatternData.CODEC.fieldOf("pattern").forGetter(StepState::pattern),
                Codec.INT.fieldOf("crafts").forGetter(StepState::crafts),
                Codec.INT.fieldOf("done").forGetter(StepState::done)).apply(i, StepState::new));
    }

    public static final Codec<CraftingJob> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemResource.CODEC.fieldOf("target").forGetter(j -> j.target),
            Codec.INT.fieldOf("amount").forGetter(j -> j.amount),
            StepState.CODEC.listOf().fieldOf("steps").forGetter(j -> j.steps),
            Codec.INT.fieldOf("step").forGetter(j -> j.stepIndex),
            Entry.CODEC.listOf().fieldOf("buffer").forGetter(CraftingJob::bufferEntries),
            UUIDUtil.CODEC.optionalFieldOf("requester").forGetter(j -> Optional.ofNullable(j.requester)),
            Entry.CODEC.listOf().optionalFieldOf("awaiting", List.of()).forGetter(CraftingJob::awaitingEntries)
    ).apply(i, CraftingJob::new));

    public final ItemResource target;
    public final int amount;
    private final List<StepState> steps;
    private int stepIndex;
    private final Map<ItemResource, Long> buffer = new LinkedHashMap<>();
    /** Outputs of processing steps still to come back from machines. */
    private final Map<ItemResource, Long> awaiting = new LinkedHashMap<>();
    private final @Nullable UUID requester;
    private int status = STATUS_RUNNING;

    private CraftingJob(ItemResource target, int amount, List<StepState> steps, int stepIndex, List<Entry> buffer, Optional<UUID> requester,
                        List<Entry> awaiting) {
        this.target = target;
        this.amount = amount;
        this.steps = new ArrayList<>(steps);
        this.stepIndex = stepIndex;
        for (Entry e : buffer) this.buffer.merge(e.resource(), e.amount(), Long::sum);
        this.requester = requester.orElse(null);
        for (Entry e : awaiting) this.awaiting.merge(e.resource(), e.amount(), Long::sum);
    }

    /** Starts a job from a plan, taking its ingredients out of the network. Returns null if they are no longer there. */
    public static @Nullable CraftingJob start(CraftingPlan plan, StorageNetwork network, @Nullable UUID requester) {
        Map<ItemResource, Long> taken = new LinkedHashMap<>();
        for (Map.Entry<ItemResource, Long> e : plan.reserve.entrySet()) {
            long got = network.extract(e.getKey(), e.getValue(), false);
            taken.merge(e.getKey(), got, Long::sum);
            if (got < e.getValue()) {
                taken.forEach((res, amt) -> network.insert(res, amt, false));
                return null;
            }
        }
        List<StepState> steps = new ArrayList<>();
        for (CraftingPlan.Step s : plan.steps) steps.add(new StepState(s.pattern(), s.crafts(), 0));
        List<Entry> entries = new ArrayList<>();
        taken.forEach((r, a) -> entries.add(new Entry(r, a)));
        return new CraftingJob(plan.target, plan.amount, steps, 0, entries, Optional.ofNullable(requester), List.of());
    }

    private List<Entry> bufferEntries() {
        List<Entry> list = new ArrayList<>();
        buffer.forEach((r, a) -> list.add(new Entry(r, a)));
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

    /** How many of an item this job is still waiting for. */
    public long awaited(ItemResource resource) {
        return awaiting.getOrDefault(resource, 0L);
    }

    public Map<ItemResource, Long> awaitingView() {
        return java.util.Collections.unmodifiableMap(awaiting);
    }

    /**
     * Takes up to {@code amount} of an item that is entering the network, if this job is waiting for it.
     * Returns how many it took (or would take, when simulating).
     */
    public long credit(ItemResource resource, long amount, boolean simulate) {
        long want = awaiting.getOrDefault(resource, 0L);
        long taken = Math.min(want, amount);
        if (taken <= 0 || simulate) return Math.max(0, taken);
        if (taken == want) awaiting.remove(resource);
        else awaiting.put(resource, want - taken);
        buffer.merge(resource, taken, Long::sum);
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

    public @Nullable UUID requester() {
        return requester;
    }

    private long take(ItemResource res, long amount) {
        long have = buffer.getOrDefault(res, 0L);
        long taken = Math.min(have, amount);
        if (taken == have) buffer.remove(res);
        else buffer.put(res, have - taken);
        return taken;
    }

    private void give(ItemStack stack) {
        if (!stack.isEmpty()) buffer.merge(ItemResource.of(stack), (long) stack.getCount(), Long::sum);
    }

    /** Performs up to {@code crafts} crafts (or processing batches) of the current step. */
    public void tick(ServerLevel level, StorageNetwork network, int crafts) {
        for (int n = 0; n < crafts && !stepsDone(); n++) {
            StepState step = steps.get(stepIndex);
            Map<ItemResource, Integer> need = step.pattern().inputCounts();
            // Top up the buffer from storage if something went missing (e.g. after a reload).
            for (Map.Entry<ItemResource, Integer> e : need.entrySet()) {
                long short_ = e.getValue() - buffer.getOrDefault(e.getKey(), 0L);
                if (short_ > 0) buffer.merge(e.getKey(), network.extract(e.getKey(), short_, false), Long::sum);
                if (buffer.getOrDefault(e.getKey(), 0L) < e.getValue()) {
                    status = STATUS_WAITING_INPUT;
                    return;
                }
            }
            if (step.pattern().processing()) {
                PatternProviderLogic provider = null;
                for (PatternProviderLogic p : network.patternProviders()) {
                    if (p.hasPattern(step.pattern()) && p.push(step.pattern())) {
                        provider = p;
                        break;
                    }
                }
                if (provider == null) {
                    status = STATUS_NO_MACHINE;
                    return;
                }
                need.forEach((res, count) -> take(res, count));
                awaiting.merge(step.pattern().outputResource(), (long) step.pattern().outputCount(), Long::sum);
            } else {
                Optional<RecipeHolder<CraftingRecipe>> recipe = step.pattern().findRecipe(level);
                if (recipe.isEmpty()) {
                    status = STATUS_WAITING_INPUT;
                    return;
                }
                CraftingInput input = step.pattern().craftingInput();
                ItemStack result = recipe.get().value().assemble(input);
                NonNullList<ItemStack> remainders = recipe.get().value().getRemainingItems(input);
                need.forEach((res, count) -> take(res, count));
                give(result);
                for (ItemStack r : remainders) give(r);
            }
            status = STATUS_RUNNING;
            int done = step.done() + 1;
            steps.set(stepIndex, new StepState(step.pattern(), step.crafts(), done));
            if (done >= step.crafts()) stepIndex++;
        }
    }

    /** Moves everything in the buffer into storage. Returns true once the buffer is empty. */
    public boolean flush(StorageNetwork network) {
        boolean all = true;
        for (Map.Entry<ItemResource, Long> e : List.copyOf(buffer.entrySet())) {
            long stored = network.insert(e.getKey(), e.getValue(), false);
            take(e.getKey(), stored);
            if (stored < e.getValue()) all = false;
        }
        status = all ? STATUS_RUNNING : STATUS_OUTPUT_BLOCKED;
        return buffer.isEmpty();
    }

    /** Remaining items, e.g. to drop if the Autocrafter is broken mid-job. */
    public List<ItemStack> bufferStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        buffer.forEach((res, amount) -> {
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
