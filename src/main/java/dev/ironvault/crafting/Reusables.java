package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Ingredients a crafting pattern gets back after each craft, worked out from what the recipe hands back
 * ({@link CraftingRecipe#getRemainingItems}):
 * <ul>
 *     <li><b>Unchanged</b>, such as Mystical Agriculture's Master Infusion Crystal: the next craft uses it again, so a job
 *     needs one however many crafts it runs.</li>
 *     <li><b>Worn</b>, such as the regular Infusion Crystal: it comes back with one more damage until its last craft
 *     uses it up. With substitutes allowed, a worn copy can stand in for a new one, so a job counts the crafts each
 *     copy has left ({@link Wear}): five crystals with 200 uses left make 1,000 crafts.</li>
 * </ul>
 * Anything else that comes back (an empty bucket) isn't the ingredient again. Answers are cached until recipes reload.
 */
public final class Reusables {
    private static final int MAX_CACHED = 4096;
    private static final Map<PatternData, Returned> CACHE = new HashMap<>();
    private static @Nullable RecipeManager cachedFor;

    private Reusables() {
    }

    /**
     * What a pattern gets back after a craft: the ingredients that come back unchanged, and those that wear (each with
     * how it wears).
     */
    public record Returned(Set<Resource> unchanged, Map<Resource, Wear> wearing) {
        public static final Returned NONE = new Returned(Set.of(), Map.of());
    }

    /**
     * How an ingredient wears: each craft adds one damage, and the craft made at {@code lastDamage} is its last (it
     * comes back no more).
     */
    public record Wear(int lastDamage) {
        /** How many crafts a copy with this much damage has left. */
        public long usesLeft(int damage) {
            return Math.max(0, (long) lastDamage - damage + 1);
        }

        public long usesLeft(ItemResource copy) {
            return usesLeft(damage(copy));
        }
    }

    /** For the planner: what each pattern gets back. */
    public static Function<PatternData, Returned> planner(ServerLevel level) {
        return pattern -> of(pattern, level);
    }

    /** What the pattern gets back after a craft (nothing for processing patterns, or when its recipe is gone). */
    public static Returned of(PatternData pattern, ServerLevel level) {
        if (pattern.processing()) return Returned.NONE;
        RecipeManager manager = level.getServer().getRecipeManager();
        if (manager != cachedFor || CACHE.size() >= MAX_CACHED) {
            CACHE.clear();
            cachedFor = manager;
        }
        return CACHE.computeIfAbsent(pattern, p -> compute(p, level));
    }

    /** The pattern's ingredients that come back unchanged after a craft. */
    public static Set<Resource> unchanged(PatternData pattern, ServerLevel level) {
        return of(pattern, level).unchanged();
    }

    /** The pattern's ingredients that wear with each craft. */
    public static Map<Resource, Wear> wearing(PatternData pattern, ServerLevel level) {
        return of(pattern, level).wearing();
    }

    private static Returned compute(PatternData pattern, ServerLevel level) {
        Optional<RecipeHolder<CraftingRecipe>> holder = pattern.findRecipe(level);
        if (holder.isEmpty()) return Returned.NONE;
        CraftingRecipe recipe = holder.get().value();
        List<ItemStack> back = remainders(recipe, pattern.inputs());
        if (back.isEmpty()) return Returned.NONE;
        Map<ItemResource, Long> counts = new HashMap<>();
        for (ItemStack r : back) counts.merge(ItemResource.of(r), (long) r.getCount(), Long::sum);
        Set<Resource> unchanged = new HashSet<>();
        Map<Resource, Wear> wearing = new LinkedHashMap<>();
        pattern.inputCounts().forEach((res, count) -> {
            if (counts.getOrDefault(res, 0L) >= count) {
                unchanged.add(res);
                return;
            }
            Wear wear = wear(recipe, pattern.inputs(), res, back);
            if (wear != null) wearing.put(res, wear);
        });
        return unchanged.isEmpty() && wearing.isEmpty() ? Returned.NONE : new Returned(Set.copyOf(unchanged), Map.copyOf(wearing));
    }

    /**
     * How {@code res} wears, if it comes back as itself with one more damage; null otherwise. Its last craft is found by
     * asking the recipe what comes back from copies near the end of their life (mods differ by one on whether a copy at
     * its maximum damage still works).
     */
    private static @Nullable Wear wear(CraftingRecipe recipe, List<ItemStack> grid, ItemResource res, List<ItemStack> back) {
        ItemStack in = res.toStack(1);
        int max = in.getMaxDamage();
        if (max <= 0) return null;
        int damage = in.getDamageValue();
        boolean worn = false;
        for (ItemStack r : back) {
            if (sameButWear(ItemResource.of(r), res) && r.getDamageValue() == damage + 1) worn = true;
        }
        if (!worn) return null;
        if (!comesBack(recipe, grid, res, max - 1)) return new Wear(max - 1);
        return new Wear(max);
    }

    /** Whether a copy of {@code res} with this much damage, crafted in the pattern's grid, comes back. */
    private static boolean comesBack(CraftingRecipe recipe, List<ItemStack> grid, ItemResource res, int damage) {
        List<ItemStack> probe = new ArrayList<>(grid.size());
        for (ItemStack s : grid) {
            if (!s.isEmpty() && res.matches(s)) {
                ItemStack copy = s.copy();
                copy.set(DataComponents.DAMAGE, damage);
                probe.add(copy);
            } else {
                probe.add(s);
            }
        }
        for (ItemStack r : remainders(recipe, probe)) {
            if (sameButWear(ItemResource.of(r), res)) return true;
        }
        return false;
    }

    private static List<ItemStack> remainders(CraftingRecipe recipe, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        NonNullList<ItemStack> list = recipe.getRemainingItems(input);
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack r : list) if (!r.isEmpty()) out.add(r);
        return out;
    }

    /** How much damage a copy has. */
    public static int damage(ItemResource res) {
        return res.toStack(1).getDamageValue();
    }

    /** Whether two items are the same but for how worn they are. */
    public static boolean sameButWear(ItemResource a, ItemResource b) {
        if (a.getItem() != b.getItem()) return false;
        if (a.equals(b)) return true;
        ItemStack x = a.toStack(1);
        ItemStack y = b.toStack(1);
        x.set(DataComponents.DAMAGE, 0);
        y.set(DataComponents.DAMAGE, 0);
        return ItemStack.isSameItemSameComponents(x, y);
    }
}
