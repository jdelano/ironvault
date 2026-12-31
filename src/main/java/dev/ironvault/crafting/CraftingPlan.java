package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.transfer.item.ItemResource;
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
 *
 * <p>Byproducts count too: what a processing step makes besides its main output (a second output it
 * was encoded with) can serve a later step that uses it, before storage or a sub-craft does. Planning
 * runs again with those byproducts, until what the steps make covers what the plan counts on.
 *
 * <p>A crafting pattern that allows substitutes takes what its ingredients are short of from other stored
 * items its recipe accepts (birch planks for oak) before anything is crafted for it. What storage still lacks of an
 * ingredient no pattern makes is crafted as another item the recipe accepts that a pattern does make (birch planks
 * from birch logs, with no oak and no oak planks pattern). Where no pattern makes any other accepted item either, it may be
 * made with a recipe from the same family as a pattern for the encoded item ({@link RecipeFamily}: Acacia Planks from
 * Acacia Logs, next to an Oak Planks pattern), but only there: a request for oak planks still needs oak. The job picks
 * which item goes in each slot when it crafts.
 *
 * <p>An ingredient the recipe gives back unchanged after each craft (a Master Infusion Crystal, see
 * {@link Reusables}) is needed once, not once per craft: the job puts it back after every craft and uses it
 * again. Steps run one craft at a time, so all the steps using it share it: the plan needs as many as the
 * one step that uses the most per craft, on top of any that other steps use up.
 *
 * <p>An ingredient that wears with each craft (a regular Infusion Crystal) is counted in crafts, not items, when
 * the pattern allows substitutes: stored copies, the most worn first, cover the crafts they have left, and only
 * what they can't cover needs new ones (each good for a new copy's crafts).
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
    /** Byproducts of earlier steps that later steps use (instead of storage or a sub-craft). */
    public final Map<Resource, Long> fromByproducts = new LinkedHashMap<>();
    /** How many rounds of planning with byproducts are tried before giving up on them. */
    private static final int BYPRODUCT_ROUNDS = 4;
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
    private final Function<PatternData, Map<Resource, List<Resource>>> substitutes;
    private final Function<PatternData, Reusables.Returned> reusables;
    /** Items whose demand has been worked out already. */
    private final Set<Resource> settled = new HashSet<>();
    /** The pattern used for each item that has one. */
    private final Map<Resource, PatternData> chosen = new HashMap<>();
    /** Every item looked at, each after all of its chosen pattern's ingredients. */
    private final List<Resource> order = new ArrayList<>();
    private final Map<Resource, Boolean> resolvable = new HashMap<>();
    /** Items a chosen pattern can make (all its ingredients can be had), not only ones storage has. */
    private final Set<Resource> craftable = new HashSet<>();
    private Function<PatternData, List<PatternData>> family = p -> List.of();
    private Variants variants = (p, encoded, candidate) -> false;
    /** Stored items by item type, for finding copies of an ingredient with other data (built when first needed). */
    private @org.jspecify.annotations.Nullable Map<net.minecraft.world.item.Item, List<ItemResource>> stockByItem;
    /** Recipes borrowed from a pattern's family to make a substitute no pattern makes, by the item they make. */
    private final Map<Resource, List<PatternData>> borrowed = new HashMap<>();
    private final Map<Resource, Boolean> onPath = new HashMap<>();

    private CraftingPlan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns,
                         Function<PatternData, Map<Resource, List<Resource>>> substitutes, Function<PatternData, Reusables.Returned> reusables) {
        this.target = target;
        this.amount = amount;
        this.stock = stock;
        this.patterns = patterns;
        this.substitutes = substitutes;
        this.reusables = reusables;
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
        return plan(target, amount, stock, patterns, p -> Map.of());
    }

    /**
     * Plans with substitutes: {@code substitutes} gives, for a pattern that allows them, the other items it
     * may use for each ingredient (see {@link Substitutes#planner}).
     */
    public static CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns,
                                    Function<PatternData, Map<Resource, List<Resource>>> substitutes) {
        return plan(target, amount, stock, patterns, substitutes, p -> Reusables.Returned.NONE);
    }

    /**
     * Plans with substitutes and the ingredients recipes give back: {@code reusables} says, for a crafting pattern,
     * which ingredients come back unchanged after each craft and which come back worn (see {@link Reusables#planner}).
     */
    public static CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns,
                                    Function<PatternData, Map<Resource, List<Resource>>> substitutes,
                                    Function<PatternData, Reusables.Returned> reusables) {
        return plan(target, amount, stock, patterns, substitutes, reusables, p -> List.of());
    }

    /**
     * Plans with substitutes, reusable ingredients, and {@code family}: the recipes in the same family as a pattern (see
     * {@link RecipeFamily#planner}), which may make an item a recipe takes instead of its encoded one.
     */
    public static CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns,
                                    Function<PatternData, Map<Resource, List<Resource>>> substitutes,
                                    Function<PatternData, Reusables.Returned> reusables, Function<PatternData, List<PatternData>> family) {
        return plan(target, amount, stock, patterns, substitutes, reusables, family, (p, encoded, candidate) -> false);
    }

    /**
     * Whether a stored copy of an encoded ingredient that carries other data (a charged jetpack for an uncharged one) can
     * stand in for it in a pattern that allows substitutes (see {@link Substitutes#variants}).
     */
    @FunctionalInterface
    public interface Variants {
        boolean accepts(PatternData pattern, Resource encoded, Resource candidate);
    }

    /** Plans with everything above, and {@code variants}: stored copies of an ingredient with other data. */
    public static CraftingPlan plan(Resource target, int amount, Map<Resource, Long> stock, Map<Resource, List<PatternData>> patterns,
                                    Function<PatternData, Map<Resource, List<Resource>>> substitutes,
                                    Function<PatternData, Reusables.Returned> reusables, Function<PatternData, List<PatternData>> family,
                                    Variants variants) {
        CraftingPlan plan = new CraftingPlan(target, amount, stock, patterns, substitutes, reusables);
        plan.family = family;
        plan.variants = variants;
        plan.visit(target, 0);
        plan.distribute(Map.of());
        plan.useByproducts();
        plan.measureMemory();
        return plan;
    }

    /**
     * Plans again counting on the byproducts the steps make for later steps that use them. A plan that
     * counts on byproducts may run fewer of the steps making them, so this repeats with what the new plan
     * makes until the two agree; if they don't settle, byproducts are left out.
     */
    private void useByproducts() {
        Map<Resource, Long> bonus = usableByproducts();
        for (int round = 0; round < BYPRODUCT_ROUNDS && !bonus.isEmpty(); round++) {
            distribute(bonus);
            Map<Resource, Long> made = usableByproducts();
            boolean covered = true;
            Map<Resource, Long> next = new HashMap<>();
            for (Map.Entry<Resource, Long> e : fromByproducts.entrySet()) {
                long have = made.getOrDefault(e.getKey(), 0L);
                if (have < e.getValue()) covered = false;
                if (have > 0) next.put(e.getKey(), have);
            }
            if (covered) return;
            bonus = next;
        }
        distribute(Map.of());
    }

    /**
     * Byproducts the current steps make that later steps can use: for each item, what the steps running
     * before the first step that uses it make of it.
     */
    private Map<Resource, Long> usableByproducts() {
        Map<Resource, Integer> firstUse = new HashMap<>();
        for (int i = 0; i < steps.size(); i++) {
            for (Resource in : steps.get(i).pattern().ingredients().keySet()) firstUse.putIfAbsent(in, i);
        }
        Map<Resource, Long> usable = new HashMap<>();
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            for (Map.Entry<Resource, Long> out : byproducts(step.pattern()).entrySet()) {
                Integer use = firstUse.get(out.getKey());
                if (use == null || use <= i || out.getKey().equals(target)) continue;
                usable.merge(out.getKey(), saturatedMultiply(step.crafts(), out.getValue()), CraftingPlan::saturatedAdd);
            }
        }
        return usable;
    }

    /** What one craft or batch of the pattern makes besides its main output. */
    private static Map<Resource, Long> byproducts(PatternData pattern) {
        Map<Resource, Long> results = new LinkedHashMap<>(pattern.results());
        Resource main = pattern.mainOutput();
        long extra = results.getOrDefault(main, 0L) - pattern.mainAmount();
        if (extra > 0) results.put(main, extra);
        else results.remove(main);
        return results;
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
        List<PatternData> extra = borrowed.get(res);
        if (extra != null) {
            List<PatternData> all = new ArrayList<>(options == null ? List.of() : options);
            all.addAll(extra);
            options = all;
        }
        if (options != null && depth < MAX_DEPTH) {
            for (PatternData p : options) {
                Map<Resource, Long> inputs = p.ingredients();
                // A pattern that copies its own output (a smithing template) takes it in as a seed, not as a loop
                long seed = p.seed();
                // Only a processing pattern makes something from nothing: a Level Emitter's, whose farm delivers
                if (inputs.isEmpty() && !p.processing() || loopsBack(inputs, seed > 0 ? res : null)) continue;
                Map<Resource, List<Resource>> alternatives = p.substitutes() ? substitutes.apply(p) : Map.of();
                boolean all = true;
                for (Resource in : inputs.keySet()) {
                    if (seed > 0 && in.equals(res)) {
                        // The seed can only come from storage: making it would need itself
                        if (stock.getOrDefault(res, 0L) < seed) all = false;
                        continue;
                    }
                    boolean had = visit(in, depth + 1);
                    // A stored copy with other data (a charged jetpack) can stand in for it
                    if (!had && p.substitutes() && !copies(p, in).isEmpty()) had = true;
                    // An ingredient no pattern makes can be crafted as another item the recipe accepts (looked at
                    // here, so it's ordered before this item and its crafts come first)
                    List<Resource> others = alternatives.get(in);
                    if (others != null && !craftable.contains(in)) {
                        borrowFamily(in, others);
                        for (Resource other : others) {
                            if (other.equals(target) || onPath.containsKey(other)) continue;
                            if (visit(other, depth + 1)) had = true;
                        }
                    }
                    if (!had) all = false;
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
        if (ok) craftable.add(res);
        boolean result = ok || stock.getOrDefault(res, 0L) > 0;
        resolvable.put(res, result);
        order.add(res);
        return result;
    }

    /**
     * Lets substitutes no pattern makes be crafted with the recipes in the family of a pattern for the encoded item
     * (Acacia Planks from Acacia Logs, for a recipe that takes any planks, next to an Oak Planks pattern).
     */
    private void borrowFamily(Resource encoded, List<Resource> others) {
        List<PatternData> makers = patterns.get(encoded);
        if (makers == null) return;
        Set<Resource> wanted = new HashSet<>(others);
        for (PatternData maker : makers) {
            for (PatternData sibling : family.apply(maker)) {
                Resource out = sibling.mainOutput();
                if (!wanted.contains(out) || patterns.containsKey(out)) continue;
                List<PatternData> list = borrowed.computeIfAbsent(out, k -> new ArrayList<>());
                if (list.contains(sibling)) continue;
                list.add(sibling);
                // Looked at before without this recipe (and found wanting): look again
                if (Boolean.FALSE.equals(resolvable.get(out)) && !onPath.containsKey(out)) {
                    resolvable.remove(out);
                    order.remove(out);
                }
            }
        }
    }

    private boolean loopsBack(Map<Resource, Long> inputs, @Nullable Resource except) {
        for (Resource in : inputs.keySet()) {
            if (onPath.containsKey(in) && !in.equals(except)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 2. push demand down the graph

    /**
     * Works out, item by item from the target down, what comes from byproducts ({@code bonus}: how much of
     * each the steps make for later ones), then storage, and how many crafts make the rest.
     */
    private void distribute(Map<Resource, Long> bonus) {
        steps.clear();
        reserve.clear();
        missing.clear();
        crafted.clear();
        fromByproducts.clear();
        settled.clear();
        tooLarge = false;
        Map<Resource, Long> demand = new HashMap<>();
        // Reusable ingredients: the most any one step puts in per craft (it comes back, so steps share it)
        Map<Resource, Long> reused = new HashMap<>();
        Map<Resource, Long> crafts = new HashMap<>();
        demand.put(target, (long) amount);
        for (int i = order.size() - 1; i >= 0; i--) {
            Resource res = order.get(i);
            settled.add(res);
            long need = saturatedAdd(demand.getOrDefault(res, 0L), reused.getOrDefault(res, 0L));
            if (need <= 0) continue;
            long availableBefore = Math.max(0, stock.getOrDefault(res, 0L) - reserve.getOrDefault(res, 0L));
            if (!res.equals(target)) {
                long fromBonus = Math.min(need, bonus.getOrDefault(res, 0L));
                if (fromBonus > 0) {
                    fromByproducts.put(res, fromBonus);
                    need -= fromBonus;
                }
                long fromStock = Math.min(need, Math.max(0, stock.getOrDefault(res, 0L) - reserve.getOrDefault(res, 0L)));
                if (fromStock > 0) {
                    reserve.merge(res, fromStock, CraftingPlan::saturatedAdd);
                    need -= fromStock;
                }
            }
            if (need <= 0) continue;
            PatternData pattern = chosen.get(res);
            if (pattern == null) {
                missing.put(res, need);
                continue;
            }
            // A pattern that copies its own output only gains what it makes beyond its seed, and needs the seed once,
            // from storage (for the target, set aside now; otherwise it's among what was just taken from storage)
            long seed = pattern.seed();
            long perCraft = Math.max(1, pattern.mainAmount() - seed);
            if (seed > 0) {
                if (availableBefore < seed) missing.merge(res, seed - availableBefore, CraftingPlan::saturatedAdd);
                else if (res.equals(target)) reserve.merge(res, seed, CraftingPlan::saturatedAdd);
            }
            long n = need / perCraft + (need % perCraft == 0 ? 0 : 1);
            if (n > Integer.MAX_VALUE) tooLarge = true;
            crafts.put(res, n);
            crafted.put(res, saturatedMultiply(n, perCraft));
            Map<Resource, List<Resource>> alternatives = pattern.substitutes() ? substitutes.apply(pattern) : Map.of();
            Reusables.Returned back = pattern.processing() ? Reusables.Returned.NONE : reusables.apply(pattern);
            for (Map.Entry<Resource, Long> in : pattern.ingredients().entrySet()) {
                if (seed > 0 && in.getKey().equals(res)) continue;
                if (back.unchanged().contains(in.getKey())) {
                    reused.merge(in.getKey(), in.getValue(), Math::max);
                    continue;
                }
                long want = saturatedMultiply(n, in.getValue());
                Reusables.Wear wear = pattern.substitutes() ? back.wearing().get(in.getKey()) : null;
                if (wear != null && in.getKey() instanceof ItemResource item) want = wornFirst(item, wear, want, demand);
                List<Resource> others = alternatives.get(in.getKey());
                if (pattern.substitutes() && want > 0) {
                    List<Resource> copies = copies(pattern, in.getKey());
                    if (!copies.isEmpty()) want = substitute(in.getKey(), want, copies, demand);
                }
                if (others != null && !others.isEmpty() && want > 0) {
                    want = substitute(in.getKey(), want, others, demand);
                    if (want > 0 && !craftable.contains(in.getKey())) want = craftSubstitute(in.getKey(), want, others, demand);
                }
                if (want > 0) demand.merge(in.getKey(), want, CraftingPlan::saturatedAdd);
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

    /**
     * For an ingredient that wears: covers {@code crafts} crafts with stored copies of it, worn or not, the most worn
     * first, reserving them. Returns how many new copies the rest needs.
     */
    private long wornFirst(ItemResource res, Reusables.Wear wear, long crafts, Map<Resource, Long> demand) {
        List<ItemResource> copies = new ArrayList<>();
        // Copies of an item are variants of it: a network's stock lists those without going through every kind
        Iterable<? extends Resource> candidates = stock instanceof StockView view ? view.itemVariants(res.getItem()) : stock.keySet();
        for (Resource r : candidates) {
            if (r instanceof ItemResource item && Reusables.sameButWear(item, res) && wear.usesLeft(item) > 0) copies.add(item);
        }
        copies.sort(java.util.Comparator.comparingLong(wear::usesLeft));
        long left = crafts;
        for (ItemResource copy : copies) {
            long uses = wear.usesLeft(copy);
            long take = Math.min(free(copy, demand), left / uses + (left % uses == 0 ? 0 : 1));
            if (take <= 0) continue;
            reserve.merge(copy, take, CraftingPlan::saturatedAdd);
            left -= saturatedMultiply(take, uses);
            if (left <= 0) return 0;
        }
        long perNew = Math.max(1, wear.usesLeft(res));
        return left / perNew + (left % perNew == 0 ? 0 : 1);
    }

    /**
     * Covers what storage is short of {@code res} (after the demand already on it) with stored
     * {@code others}, reserving them. Returns how much is still wanted of {@code res} itself.
     */
    private long substitute(Resource res, long want, List<Resource> others, Map<Resource, Long> demand) {
        long lacking = want - Math.max(0, free(res, demand));
        if (lacking <= 0) return want;
        for (Resource other : others) {
            if (other.equals(target)) continue;
            long take = Math.min(lacking, free(other, demand));
            if (take <= 0) continue;
            reserve.merge(other, take, CraftingPlan::saturatedAdd);
            lacking -= take;
            want -= take;
            if (lacking == 0) break;
        }
        return want;
    }

    /**
     * For an ingredient no pattern makes: what storage still lacks of it is asked of the first of {@code others} a
     * pattern makes, which is crafted in its place. Returns how much is still wanted of {@code res} itself.
     */
    private long craftSubstitute(Resource res, long want, List<Resource> others, Map<Resource, Long> demand) {
        long lacking = want - Math.max(0, free(res, demand));
        if (lacking <= 0) return want;
        for (Resource other : others) {
            if (other.equals(target) || !craftable.contains(other) || settled.contains(other)) continue;
            demand.merge(other, lacking, CraftingPlan::saturatedAdd);
            return want - lacking;
        }
        return want;
    }

    /**
     * Stored copies of an encoded ingredient that carry other data (a charged jetpack for the uncharged one encoded) and
     * that the pattern can use instead of it.
     */
    private List<Resource> copies(PatternData pattern, Resource encoded) {
        if (!(encoded instanceof ItemResource item)) return List.of();
        if (stock instanceof StockView view) {
            List<Resource> found = new ArrayList<>();
            for (ItemResource stored : view.itemVariants(item.getItem())) {
                if (!stored.equals(item) && stock.getOrDefault(stored, 0L) > 0 && variants.accepts(pattern, item, stored)) found.add(stored);
            }
            return found;
        }
        if (stockByItem == null) {
            stockByItem = new HashMap<>();
            for (Resource r : stock.keySet()) {
                if (r instanceof ItemResource stored) stockByItem.computeIfAbsent(stored.getItem(), k -> new ArrayList<>()).add(stored);
            }
        }
        List<Resource> found = new ArrayList<>();
        for (ItemResource stored : stockByItem.getOrDefault(item.getItem(), List.of())) {
            if (!stored.equals(item) && stock.getOrDefault(stored, 0L) > 0 && variants.accepts(pattern, item, stored)) found.add(stored);
        }
        return found;
    }

    /** How much of {@code res} storage has that nothing in the plan claims yet. */
    private long free(Resource res, Map<Resource, Long> demand) {
        long claimed = saturatedAdd(reserve.getOrDefault(res, 0L), settled.contains(res) ? 0 : demand.getOrDefault(res, 0L));
        return stock.getOrDefault(res, 0L) - claimed;
    }

    // ------------------------------------------------------------------ 3. crafting memory

    /**
     * Runs the steps on paper. Crafted items other than the target are intermediates and wait in the
     * Autocrafter's crafting memory until a later step uses them; steps use intermediates before items
     * from storage, the same as {@link CraftingJob} does.
     */
    private void measureMemory() {
        Map<Resource, Long> held = new HashMap<>();
        Map<Resource, Long> byproductsLeft = new HashMap<>(fromByproducts);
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
                if (Resources.bucketed(r)) fluidTypes++;
                else itemTypes++;
            }
            if (intermediate && !held.containsKey(out)) {
                if (Resources.bucketed(out)) fluidTypes++;
                else itemTypes++;
            }
            memoryTypes = Math.max(memoryTypes, itemTypes);
            memoryFluidTypes = Math.max(memoryFluidTypes, fluidTypes);
            Map<Resource, List<Resource>> alternatives = step.pattern().substitutes() ? substitutes.apply(step.pattern()) : Map.of();
            for (Map.Entry<Resource, Long> in : step.pattern().ingredients().entrySet()) {
                long want = saturatedMultiply(step.crafts(), in.getValue());
                // The item itself first, then what the recipe takes instead (a substitute crafted for it)
                List<Resource> takes = new ArrayList<>();
                takes.add(in.getKey());
                takes.addAll(alternatives.getOrDefault(in.getKey(), List.of()));
                for (Resource r : takes) {
                    if (want <= 0) break;
                    long have = held.getOrDefault(r, 0L);
                    long used = Math.min(want, have);
                    if (used == 0) continue;
                    want -= used;
                    if (Resources.bucketed(r)) fluid -= used;
                    else items -= used;
                    if (used == have) held.remove(r);
                    else held.put(r, have - used);
                }
            }
            if (intermediate) {
                held.merge(out, made, CraftingPlan::saturatedAdd);
                if (Resources.bucketed(out)) fluid = saturatedAdd(fluid, made);
                else items = saturatedAdd(items, made);
            }
            for (Map.Entry<Resource, Long> extra : byproducts(step.pattern()).entrySet()) {
                long keep = Math.min(byproductsLeft.getOrDefault(extra.getKey(), 0L), saturatedMultiply(step.crafts(), extra.getValue()));
                if (keep <= 0) continue;
                byproductsLeft.merge(extra.getKey(), -keep, Long::sum);
                held.merge(extra.getKey(), keep, CraftingPlan::saturatedAdd);
                if (Resources.bucketed(extra.getKey())) fluid = saturatedAdd(fluid, keep);
                else items = saturatedAdd(items, keep);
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
