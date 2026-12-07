package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The result of planning a crafting request: the crafting steps in order, the items to take from
 * storage, and anything missing. Sub-crafts are planned recursively from the available patterns.
 */
public final class CraftingPlan {
    public record Step(PatternData pattern, int crafts) {
    }

    private static final int MAX_DEPTH = 32;

    public final ItemResource target;
    public final int amount;
    public final List<Step> steps = new ArrayList<>();
    /** Items taken from network storage. */
    public final Map<ItemResource, Long> reserve = new LinkedHashMap<>();
    /** Items that are neither stored nor craftable. */
    public final Map<ItemResource, Long> missing = new LinkedHashMap<>();
    /** Items the plan crafts (totals, including the target). */
    public final Map<ItemResource, Long> crafted = new LinkedHashMap<>();

    private final Map<ItemResource, Long> stock;
    private final Map<ItemResource, Long> surplus = new HashMap<>();
    private final Map<ItemResource, List<PatternData>> patterns;
    private final Set<ItemResource> visiting = new HashSet<>();

    private CraftingPlan(ItemResource target, int amount, Map<ItemResource, Long> stock, Map<ItemResource, List<PatternData>> patterns) {
        this.target = target;
        this.amount = amount;
        this.stock = new HashMap<>(stock);
        this.patterns = patterns;
    }

    public boolean isPossible() {
        return missing.isEmpty() && !steps.isEmpty();
    }

    /**
     * Plans crafting {@code amount} of {@code target}. The target itself is always crafted (never just
     * taken from storage); its ingredients come from storage first, then from sub-crafts.
     */
    public static CraftingPlan plan(ItemResource target, int amount, Map<ItemResource, Long> stock, Map<ItemResource, List<PatternData>> patterns) {
        CraftingPlan plan = new CraftingPlan(target, amount, stock, patterns);
        plan.craft(target, amount, 0);
        return plan;
    }

    private void need(ItemResource res, long amount, int depth) {
        long fromSurplus = Math.min(amount, surplus.getOrDefault(res, 0L));
        if (fromSurplus > 0) surplus.merge(res, -fromSurplus, Long::sum);
        long remaining = amount - fromSurplus;
        long fromStock = Math.min(remaining, stock.getOrDefault(res, 0L));
        if (fromStock > 0) {
            stock.merge(res, -fromStock, Long::sum);
            reserve.merge(res, fromStock, Long::sum);
        }
        remaining -= fromStock;
        if (remaining > 0) craft(res, remaining, depth);
    }

    private void craft(ItemResource res, long amount, int depth) {
        List<PatternData> options = patterns.get(res);
        if (options == null || options.isEmpty() || depth > MAX_DEPTH || visiting.contains(res)) {
            missing.merge(res, amount, Long::sum);
            return;
        }
        PatternData pattern = options.getFirst();
        int perCraft = Math.max(1, pattern.outputCount());
        int crafts = (int) Math.min(Integer.MAX_VALUE, (amount + perCraft - 1) / perCraft);
        visiting.add(res);
        for (Map.Entry<ItemResource, Integer> in : pattern.inputCounts().entrySet()) {
            need(in.getKey(), (long) in.getValue() * crafts, depth + 1);
        }
        visiting.remove(res);
        steps.add(new Step(pattern, crafts));
        long made = (long) crafts * perCraft;
        crafted.merge(res, made, Long::sum);
        if (made > amount) surplus.merge(res, made - amount, Long::sum);
    }
}
