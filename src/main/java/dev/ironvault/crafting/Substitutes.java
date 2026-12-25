package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * What else a crafting pattern that allows substitutes may use in each grid slot: the other items the
 * recipe accepts there that still make exactly the pattern's result. Worked out from the recipe (each
 * candidate is tried in the grid), so a slot that takes any plank offers every plank, and a slot that
 * only takes oak offers nothing. Answers are cached until recipes reload.
 */
public final class Substitutes {
    /** Candidates looked at per slot; a recipe accepting a huge tag offers its first ones. */
    private static final int MAX_CANDIDATES = 64;
    private static final int MAX_CACHED = 4096;
    private static final List<List<ItemResource>> NONE = List.of();

    private static final Map<PatternData, List<List<ItemResource>>> CACHE = new HashMap<>();
    private static @Nullable RecipeManager cachedFor;

    private Substitutes() {
    }

    /** Whether stored copies of an encoded ingredient with other data stand in for it, by pattern and copy. */
    private static final Map<PatternData, Map<ItemResource, Boolean>> VARIANTS = new HashMap<>();

    private static void forgetIfReloaded(ServerLevel level) {
        RecipeManager manager = level.getServer().getRecipeManager();
        if (manager != cachedFor || CACHE.size() >= MAX_CACHED || VARIANTS.size() >= MAX_CACHED) {
            CACHE.clear();
            VARIANTS.clear();
            cachedFor = manager;
        }
    }

    /**
     * Whether a copy of an encoded ingredient that carries other data (a charged jetpack for the uncharged one encoded,
     * a filled shulker box for an empty one) can stand in for it in a pattern that allows substitutes: the recipe still
     * takes it there, and makes the pattern's result, which may carry that data over (the charge moves to the new
     * jetpack) but differs in nothing else.
     */
    public static boolean acceptsVariant(PatternData pattern, Resource encoded, Resource candidate, ServerLevel level) {
        if (!pattern.substitutes() || pattern.processing() || candidate.equals(encoded)
                || !(encoded instanceof ItemResource want) || !(candidate instanceof ItemResource copy) || want.getItem() != copy.getItem()) {
            return false;
        }
        forgetIfReloaded(level);
        Map<ItemResource, Boolean> known = VARIANTS.computeIfAbsent(pattern, k -> new HashMap<>());
        Boolean ok = known.get(copy);
        if (ok == null) {
            ok = variantWorks(pattern, want, copy, level);
            if (known.size() < MAX_CANDIDATES * 16) known.put(copy, ok);
        }
        return ok;
    }

    /** What the planner asks about copies of an ingredient with other data, on this server. */
    public static CraftingPlan.Variants variants(ServerLevel level) {
        return (pattern, encoded, candidate) -> acceptsVariant(pattern, encoded, candidate, level);
    }

    private static boolean variantWorks(PatternData pattern, ItemResource encoded, ItemResource copy, ServerLevel level) {
        Optional<RecipeHolder<CraftingRecipe>> holder = pattern.findRecipe(level);
        if (holder.isEmpty()) return false;
        List<ItemStack> grid = new ArrayList<>(pattern.inputs());
        for (int i = 0; i < grid.size(); i++) {
            ItemStack s = grid.get(i);
            if (s.isEmpty() || !ItemResource.of(s).equals(encoded)) continue;
            grid.set(i, copy.toStack(s.getCount()));
            return makesResult(holder.get().value(), grid, pattern, level);
        }
        return false;
    }

    /** For each of the 9 grid slots, the other items that work there (an empty list when none or not allowed). */
    public static List<List<ItemResource>> slots(PatternData pattern, ServerLevel level) {
        if (!pattern.substitutes()) return NONE;
        forgetIfReloaded(level);
        List<List<ItemResource>> known = CACHE.get(pattern);
        if (known == null) {
            known = compute(pattern, level);
            CACHE.put(pattern, known);
        }
        return known;
    }

    /** The other items the pattern may use for each of its ingredients (for the planner). */
    public static Map<Resource, List<Resource>> byIngredient(PatternData pattern, ServerLevel level) {
        List<List<ItemResource>> slots = slots(pattern, level);
        if (slots.isEmpty()) return Map.of();
        Map<Resource, Set<Resource>> sets = new LinkedHashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).isEmpty()) continue;
            sets.computeIfAbsent(ItemResource.of(pattern.inputs().get(i)), k -> new LinkedHashSet<>()).addAll(slots.get(i));
        }
        Map<Resource, List<Resource>> map = new LinkedHashMap<>();
        sets.forEach((k, v) -> map.put(k, List.copyOf(v)));
        return map;
    }

    /** What the planner asks for each pattern on this server. */
    public static Function<PatternData, Map<Resource, List<Resource>>> planner(ServerLevel level) {
        return pattern -> byIngredient(pattern, level);
    }

    private static List<List<ItemResource>> compute(PatternData pattern, ServerLevel level) {
        Optional<RecipeHolder<CraftingRecipe>> holder = pattern.findRecipe(level);
        if (holder.isEmpty()) return NONE;
        CraftingRecipe recipe = holder.get().value();
        List<Ingredient> ingredients = recipe.placementInfo().ingredients();
        List<List<ItemResource>> slots = new ArrayList<>(PatternData.INPUTS);
        boolean any = false;
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack encoded = pattern.inputs().get(i);
            List<ItemResource> found = new ArrayList<>();
            if (!encoded.isEmpty()) {
                Set<Item> candidates = new LinkedHashSet<>();
                for (Ingredient ingredient : ingredients) {
                    if (ingredient.test(encoded)) ingredient.items().limit(MAX_CANDIDATES).forEach(h -> candidates.add(h.value()));
                }
                candidates.remove(encoded.getItem());
                List<ItemStack> grid = new ArrayList<>(pattern.inputs());
                for (Item item : candidates) {
                    if (found.size() >= MAX_CANDIDATES) break;
                    ItemStack candidate = new ItemStack(item);
                    grid.set(i, candidate);
                    if (makesResult(recipe, grid, pattern, level)) found.add(ItemResource.of(candidate));
                }
            }
            any |= !found.isEmpty();
            slots.add(List.copyOf(found));
        }
        return any ? List.copyOf(slots) : NONE;
    }

    /**
     * Whether the grid crafts the pattern's result with this recipe: exactly, or differing only in data that the grid's
     * ingredients differ in from the encoded ones (a jetpack made from a charged one carries the charge over).
     */
    static boolean makesResult(CraftingRecipe recipe, List<ItemStack> grid, PatternData pattern, ServerLevel level) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        if (!recipe.matches(input, level)) return false;
        ItemStack result = recipe.assemble(input);
        return ItemStack.matches(result, pattern.output()) || carriesOver(result, grid, pattern);
    }

    /**
     * Whether a result that isn't exactly the pattern's differs from it only in data carried over from a copy used in
     * place of the encoded item: data the copy itself differs in (a charge), or data the result took from it as it is
     * (some mods copy all of an ingredient's data onto the result, and work some of it out again later).
     */
    private static boolean carriesOver(ItemStack result, List<ItemStack> grid, PatternData pattern) {
        ItemStack expected = pattern.output();
        if (!ItemStack.isSameItem(result, expected) || result.getCount() != expected.getCount()) return false;
        Set<net.minecraft.core.component.DataComponentType<?>> changed = new java.util.HashSet<>();
        List<ItemStack> copies = new ArrayList<>();
        for (int i = 0; i < grid.size() && i < pattern.inputs().size(); i++) {
            ItemStack held = grid.get(i);
            ItemStack encoded = pattern.inputs().get(i);
            if (held.isEmpty() || encoded.isEmpty() || held.getItem() != encoded.getItem()) continue;
            Set<net.minecraft.core.component.DataComponentType<?>> differs = differing(held, encoded);
            if (differs.isEmpty()) continue;
            changed.addAll(differs);
            copies.add(held);
        }
        if (changed.isEmpty()) return false;
        for (var type : differing(result, expected)) {
            if (changed.contains(type)) continue;
            Object value = result.get(type);
            if (copies.stream().noneMatch(c -> java.util.Objects.equals(c.get(type), value))) return false;
        }
        return true;
    }

    /** The kinds of data two stacks of an item differ in. */
    private static Set<net.minecraft.core.component.DataComponentType<?>> differing(ItemStack a, ItemStack b) {
        Set<net.minecraft.core.component.DataComponentType<?>> types = new java.util.HashSet<>();
        for (var c : a.getComponents()) if (!java.util.Objects.equals(c.value(), b.get(c.type()))) types.add(c.type());
        for (var c : b.getComponents()) if (!java.util.Objects.equals(c.value(), a.get(c.type()))) types.add(c.type());
        return types;
    }
}
