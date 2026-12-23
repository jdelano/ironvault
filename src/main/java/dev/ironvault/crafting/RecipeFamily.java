package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
import net.minecraft.world.item.crafting.RecipeType;
import org.jspecify.annotations.Nullable;

/**
 * The recipes in the same family as a crafting pattern's: the other recipes in its recipe group (vanilla puts every
 * planks recipe in "planks", every wooden door in "wooden_door") that take the same grid with an ingredient or two
 * swapped and make another item. Next to an Oak Log -> Oak Planks pattern that's Acacia Log -> Acacia Planks, and so on.
 * <p>
 * The planner uses them only where a recipe takes any of the family (a Crafting Table pattern with substitutes takes
 * any planks): then it may craft Acacia Planks this way when there's no oak to be had. They never make the pattern's
 * own item from other things. Answers are cached until recipes reload.
 */
public final class RecipeFamily {
    /** Items looked at per ingredient when finding the swap. */
    private static final int MAX_CANDIDATES = 16;
    private static final int MAX_SIBLINGS = 64;
    private static final int MAX_CACHED = 4096;

    private static final Map<PatternData, List<PatternData>> CACHE = new HashMap<>();
    private static @Nullable RecipeManager cachedFor;

    private RecipeFamily() {
    }

    /** What the planner asks for each pattern on this server. */
    public static Function<PatternData, List<PatternData>> planner(ServerLevel level) {
        return pattern -> siblings(pattern, level);
    }

    /** The other recipes of the pattern's family, each as a pattern (allowing substitutes when the pattern does). */
    public static List<PatternData> siblings(PatternData pattern, ServerLevel level) {
        if (pattern.processing()) return List.of();
        RecipeManager manager = level.getServer().getRecipeManager();
        if (manager != cachedFor || CACHE.size() >= MAX_CACHED) {
            CACHE.clear();
            cachedFor = manager;
        }
        List<PatternData> known = CACHE.get(pattern);
        if (known == null) {
            known = compute(pattern, level, manager);
            CACHE.put(pattern, known);
        }
        return known;
    }

    private static List<PatternData> compute(PatternData pattern, ServerLevel level, RecipeManager manager) {
        Optional<RecipeHolder<CraftingRecipe>> own = pattern.findRecipe(level);
        if (own.isEmpty()) return List.of();
        String group = own.get().value().group();
        if (group.isEmpty()) return List.of();
        List<PatternData> found = new ArrayList<>();
        Set<Item> made = new HashSet<>();
        made.add(pattern.output().getItem());
        for (RecipeHolder<CraftingRecipe> holder : manager.recipeMap().byType(RecipeType.CRAFTING)) {
            if (found.size() >= MAX_SIBLINGS) break;
            if (holder.id().equals(own.get().id()) || !group.equals(holder.value().group())) continue;
            PatternData sibling = sibling(pattern, holder.value(), level);
            if (sibling != null && made.add(sibling.output().getItem())) found.add(sibling);
        }
        return List.copyOf(found);
    }

    /**
     * The pattern's grid made fit {@code recipe}: encoded items the recipe takes as they are stay, and each of the
     * others (at most two kinds) is swapped, everywhere it is, for one item the recipe takes. Null if no swap fits.
     */
    private static @Nullable PatternData sibling(PatternData pattern, CraftingRecipe recipe, ServerLevel level) {
        List<Ingredient> ingredients = recipe.placementInfo().ingredients();
        if (ingredients.isEmpty()) return null;
        List<Item> swap = new ArrayList<>();
        for (ItemStack s : pattern.inputs()) {
            if (s.isEmpty() || swap.contains(s.getItem())) continue;
            boolean taken = false;
            for (Ingredient ingredient : ingredients) {
                if (ingredient.test(s)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) swap.add(s.getItem());
        }
        if (swap.isEmpty() || swap.size() > 2) return null;
        Set<Item> pool = new LinkedHashSet<>();
        for (Ingredient ingredient : ingredients) ingredient.items().limit(MAX_CANDIDATES).forEach(h -> pool.add(h.value()));
        pool.removeAll(swap);
        List<Item> candidates = List.copyOf(pool);
        for (Item a : candidates) {
            if (swap.size() == 1) {
                PatternData fit = attempt(pattern, recipe, level, Map.of(swap.get(0), a));
                if (fit != null) return fit;
                continue;
            }
            for (Item b : candidates) {
                if (b == a) continue;
                PatternData fit = attempt(pattern, recipe, level, Map.of(swap.get(0), a, swap.get(1), b));
                if (fit != null) return fit;
            }
        }
        return null;
    }

    private static @Nullable PatternData attempt(PatternData pattern, CraftingRecipe recipe, ServerLevel level, Map<Item, Item> swaps) {
        List<ItemStack> grid = new ArrayList<>(PatternData.INPUTS);
        for (ItemStack s : pattern.inputs()) {
            Item to = s.isEmpty() ? null : swaps.get(s.getItem());
            grid.add(to == null ? s.copy() : new ItemStack(to, s.getCount()));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        if (!recipe.matches(input, level)) return null;
        ItemStack result = recipe.assemble(input);
        if (result.isEmpty()) return null;
        PatternData sibling = new PatternData(grid, result, pattern.substitutes());
        // A job finds the recipe from the grid again: it has to come out the same
        Optional<RecipeHolder<CraftingRecipe>> found = sibling.findRecipe(level);
        if (found.isEmpty() || !ItemStack.isSameItemSameComponents(found.get().value().assemble(input), result)) return null;
        return sibling;
    }
}
