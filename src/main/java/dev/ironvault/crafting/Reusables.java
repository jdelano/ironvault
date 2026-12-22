package dev.ironvault.crafting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * Ingredients a crafting pattern gets back unchanged after each craft, such as Mystical Agriculture's Master Infusion
 * Crystal: the recipe hands it back as it was, so the next craft uses it again and a job needs only one, however many
 * crafts it runs. The recipe says what comes back ({@link CraftingRecipe#getRemainingItems}); an ingredient counts when
 * at least as many of the very same item (components included) come back as the craft puts in. Something that comes
 * back changed (a worn tool, an empty bucket) doesn't count: the job can't use it as the ingredient again.
 */
public final class Reusables {
    private Reusables() {
    }

    /** For the planner: each pattern's reusable ingredients, worked out once per plan. */
    public static Function<PatternData, Set<Resource>> planner(ServerLevel level) {
        Map<PatternData, Set<Resource>> cache = new HashMap<>();
        return pattern -> cache.computeIfAbsent(pattern, p -> of(p, level));
    }

    /** The pattern's ingredients that come back unchanged after a craft (none for processing patterns). */
    public static Set<Resource> of(PatternData pattern, ServerLevel level) {
        if (pattern.processing()) return Set.of();
        Optional<RecipeHolder<CraftingRecipe>> recipe = pattern.findRecipe(level);
        if (recipe.isEmpty()) return Set.of();
        CraftingInput input = pattern.craftingInput();
        NonNullList<ItemStack> remainders = recipe.get().value().getRemainingItems(input);
        Map<ItemResource, Long> back = new HashMap<>();
        for (ItemStack r : remainders) {
            if (!r.isEmpty()) back.merge(ItemResource.of(r), (long) r.getCount(), Long::sum);
        }
        if (back.isEmpty()) return Set.of();
        Set<Resource> reusable = new HashSet<>();
        pattern.inputCounts().forEach((res, count) -> {
            if (back.getOrDefault(res, 0L) >= count) reusable.add(res);
        });
        return reusable;
    }
}
