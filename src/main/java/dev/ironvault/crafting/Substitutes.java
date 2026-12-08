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

    /** For each of the 9 grid slots, the other items that work there (an empty list when none or not allowed). */
    public static List<List<ItemResource>> slots(PatternData pattern, ServerLevel level) {
        if (!pattern.substitutes()) return NONE;
        RecipeManager manager = level.getServer().getRecipeManager();
        if (manager != cachedFor || CACHE.size() >= MAX_CACHED) {
            CACHE.clear();
            cachedFor = manager;
        }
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

    /** Whether the grid crafts exactly the pattern's result with this recipe. */
    static boolean makesResult(CraftingRecipe recipe, List<ItemStack> grid, PatternData pattern, ServerLevel level) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        if (!recipe.matches(input, level)) return false;
        ItemStack result = recipe.assemble(input);
        return ItemStack.matches(result, pattern.output());
    }
}
