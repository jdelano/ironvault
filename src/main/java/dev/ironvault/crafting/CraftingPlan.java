package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * The result of planning a crafting request: the crafting steps in order, the items and fluids to take
 * from storage, and anything missing. Items and fluids are planned alike (fluid amounts in millibuckets).
 *
 * <p>Planning works on the recipe graph rather than the recipe tree. Each item gets one pattern, picked
 * so that no item ends up needing itself, and the graph is put in order with a depth-first search
 * (ingredients before what they make). Demand then flows down that order once: every item's total is
 * known before its own ingredients are worked out, so it is taken from storage once, rounded up to whole
 * crafts once, and crafted in a single step. The work grows with the number of different items and
 * patterns involved, not with the number of ways an ingredient can be reached: a recipe tree with
 * thousands of shared sub-components plans in milliseconds.
 */
public final class CraftingPlan {
    public record Step(PatternData pattern, int crafts) {
    }

    /** Deeper chains than this are treated as uncraftable (a guard against absurd pattern sets). */
    private static final int MAX_DEPTH = 512;

    public final Resource target;
    public final int amount;
    /** Steps in the order they run: every step's ingredients are made by earlier steps (or come from storage). */
    public final List<Step> steps = new ArrayList<>();
    /** Items taken from network storage. */
    public final Map<Resource, Long> reserve = new LinkedHashMap<>();
    /** Items that are neither stored nor craftable. */
    public final Map<Resource, Long> missing = new LinkedHashMap<>();
    /** Items the plan crafts (totals, including the target). */
    public final Map<Resource, Long> crafted = new LinkedHashMap<>();
    /**
     * The most crafted intermediate items the job holds at once (and the most kinds of them): what an
     * Autocrafter's crafting memory needs room for. Ingredients from storage and the final result don't count.
     * The same for fluids made along the way, in millibuckets.
     */
    private long memoryItems;
    private int memoryTypes;
    private long memoryFluid;
    private int memoryFluidTypes;
    /** Some step would need more crafts than a job can count. */
    private boolean tooLarge;

    private final Map<Resource, Long> stock;
    private final Map<Resource, List<PatternData>> patterns;
    /** The pattern used for each item that has one. */
    private final Map<Resource, PatternData> chosen = new HashMap<>();
    /** Every item looked at, each after all of its chosen pattern's ingredients. */
    private final List<Resource> order = new ArrayList<>();
    private final Map<Resource, Boolean> resolvable = new HashMap<>();
    private final Map<Resource, Boolean> onPath = new HashMap<>();

    private CraftingPlan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns) {
        this.target = target;
        this.amount = amount;
        this.stock = stock;
        this.patterns = patterns;
    }

    public boolean isPossible() {
        return missing.isEmpty() && !steps.isEmpty() && !tooLarge;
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
     * Plans crafting {@code amount} of {@code target}. The target itself is always crafted (never just
     * taken from storage); its ingredients come from storage first, then from sub-crafts.
     */
    public static CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns) {
        CraftingPlan plan = new CraftingPlan(target, amount, stock, patterns);
        plan.visit(target, 0);
        plan.distribute();
        plan.measureMemory();
        return plan;
    }

    // ------------------------------------------------------------------ 1. pick patterns, order the graph

    /**
     * Picks a pattern for {@code res} and orders everything it needs before it. Returns whether the item
     * can be had at all: some in storage, or a pattern whose ingredients can all be had.
     * Among several patterns the first whose ingredients can all be had wins; failing that, the first
     * that doesn't loop back, so the preview can say what is missing. A pattern needing an item that is
     * already being worked out further up (iron ingots from blocks from ingots...) is never picked.
     */
    private boolean visit(Resource res, int depth) {
        Boolean known = resolvable.get(res);
        if (known != null) return known;
        onPath.put(res, true);
        PatternData pick = null;
        boolean ok = false;
        List<PatternData> options = patterns.get(res);
        if (options != null && depth < MAX_DEPTH) {
            for (PatternData p : options) {
                Map<Resource, Long> inputs = p.ingredients();
                if (inputs.isEmpty() || loopsBack(inputs)) continue;
                boolean all = true;
                for (Resource in : inputs.keySet()) {
                    if (!visit(in, depth + 1)) all = false;
                }
                if (pick == null) pick = p;
                if (all) {
                    pick = p;
                    ok = true;
                    break;
                }
            }
        }
        onPath.remove(res);
        if (pick != null) chosen.put(res, pick);
        boolean result = ok || stock.getOrDefault(res, 0L) > 0;
        resolvable.put(res, result);
        order.add(res);
        return result;
    }

    private boolean loopsBack(Map<Resource, Long> inputs) {
        for (Resource in : inputs.keySet()) {
            if (onPath.containsKey(in)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 2. push demand down the graph

    /** Works out, item by item from the target down, what comes from storage and how many crafts make the rest. */
    private void distribute() {
        Map<Resource, Long> demand = new HashMap<>();
        Map<Resource, Long> crafts = new HashMap<>();
        demand.put(target, (long) amount);
        for (int i = order.size() - 1; i >= 0; i--) {
            Resource res = order.get(i);
            long need = demand.getOrDefault(res, 0L);
            if (need <= 0) continue;
            if (!res.equals(target)) {
                long fromStock = Math.min(need, stock.getOrDefault(res, 0L));
                if (fromStock > 0) {
                    reserve.put(res, fromStock);
                    need -= fromStock;
                }
            }
            if (need <= 0) continue;
            PatternData pattern = chosen.get(res);
            if (pattern == null) {
                missing.put(res, need);
                continue;
            }
            long perCraft = Math.max(1, pattern.mainAmount());
            long n = need / perCraft + (need % perCraft == 0 ? 0 : 1);
            if (n > Integer.MAX_VALUE) tooLarge = true;
            crafts.put(res, n);
            crafted.put(res, saturatedMultiply(n, perCraft));
            for (Map.Entry<Resource, Long> in : pattern.ingredients().entrySet()) {
                demand.merge(in.getKey(), saturatedMultiply(n, in.getValue()), CraftingPlan::saturatedAdd);
            }
        }
        for (Resource res : order) {
            Long n = crafts.get(res);
            if (n != null) steps.add(new Step(chosen.get(res), (int) Math.min(Integer.MAX_VALUE, n)));
        }
        // The previews list the target first, like before
        if (crafted.containsKey(target)) {
            Map<Resource, Long> sorted = new LinkedHashMap<>();
            sorted.put(target, crafted.get(target));
            for (int i = order.size() - 1; i >= 0; i--) {
                Resource res = order.get(i);
                if (crafted.containsKey(res)) sorted.putIfAbsent(res, crafted.get(res));
            }
            crafted.clear();
            crafted.putAll(sorted);
        }
    }

    // ------------------------------------------------------------------ 3. crafting memory

    /**
     * Runs the steps on paper. Crafted items other than the target are intermediates and wait in the
     * Autocrafter's crafting memory until a later step uses them; steps use intermediates before items
     * from storage, the same as {@link CraftingJob} does.
     */
    private void measureMemory() {
        Map<Resource, Long> held = new HashMap<>();
        long items = 0;
        long fluid = 0;
        for (Step step : steps) {
            Resource out = step.pattern().mainOutput();
            long made = saturatedMultiply(step.crafts(), Math.max(1, step.pattern().mainAmount()));
            boolean intermediate = !out.equals(target);
            // Mid-step, the last ingredients and the first results are in memory together
            int itemTypes = 0;
            int fluidTypes = 0;
            for (Resource r : held.keySet()) {
                if (Resources.isFluid(r)) fluidTypes++;
                else itemTypes++;
            }
            if (intermediate && !held.containsKey(out)) {
                if (Resources.isFluid(out)) fluidTypes++;
                else itemTypes++;
            }
            memoryTypes = Math.max(memoryTypes, itemTypes);
            memoryFluidTypes = Math.max(memoryFluidTypes, fluidTypes);
            for (Map.Entry<Resource, Long> in : step.pattern().ingredients().entrySet()) {
                long want = saturatedMultiply(step.crafts(), in.getValue());
                long have = held.getOrDefault(in.getKey(), 0L);
                long used = Math.min(want, have);
                if (used == 0) continue;
                if (Resources.isFluid(in.getKey())) fluid -= used;
                else items -= used;
                if (used == have) held.remove(in.getKey());
                else held.put(in.getKey(), have - used);
            }
            if (intermediate) {
                held.merge(out, made, CraftingPlan::saturatedAdd);
                if (Resources.isFluid(out)) fluid = saturatedAdd(fluid, made);
                else items = saturatedAdd(items, made);
            }
            memoryItems = Math.max(memoryItems, items);
            memoryFluid = Math.max(memoryFluid, fluid);
        }
    }

    static long saturatedMultiply(long a, long b) {
        long high = Math.multiplyHigh(a, b);
        long low = a * b;
        return (high == 0 && low >= 0) ? low : Long.MAX_VALUE;
    }

    static long saturatedAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }
}
