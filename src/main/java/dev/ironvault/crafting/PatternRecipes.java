package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import org.jspecify.annotations.Nullable;

/**
 * Runs the recipe behind a pattern an Autocrafter crafts, whatever its kind: a crafting-table recipe (the 3x3 grid),
 * a stonecutter recipe (one input, the pattern's chosen result) or a smithing-table recipe (template, base, addition).
 */
public final class PatternRecipes {
    private PatternRecipes() {
    }

    /** One craft's result, and what the recipe hands back (an empty bucket). */
    public record Crafted(ItemStack result, List<ItemStack> remainders) {
    }

    /**
     * The recipe last found for each result, tried first next time: finding a crafting recipe from scratch checks the
     * grid against every crafting recipe in the game, and an Autocrafter with helpers asks for one per helper per tick.
     * A hint is used only if its recipe takes the grid, and all of them are forgotten when the recipes are reloaded.
     */
    private static @Nullable Object hintsFor;
    private static final java.util.Map<net.minecraft.world.item.Item, RecipeHolder<CraftingRecipe>> CRAFTING_HINTS = new java.util.HashMap<>();
    private static final java.util.Map<net.minecraft.world.item.Item, RecipeHolder<SmithingRecipe>> SMITHING_HINTS = new java.util.HashMap<>();

    private static void checkHints(Object manager) {
        if (manager != hintsFor) {
            hintsFor = manager;
            CRAFTING_HINTS.clear();
            SMITHING_HINTS.clear();
        }
    }

    /** One craft of the pattern with these items in its slots, or null if its recipe doesn't take them. */
    public static @Nullable Crafted craft(PatternData pattern, List<ItemStack> grid, ServerLevel level) {
        if (pattern.processing()) return null;
        var manager = level.getServer().getRecipeManager();
        checkHints(manager);
        net.minecraft.world.item.Item makes = pattern.output().getItem();
        switch (pattern.kind()) {
            case STONECUTTING -> {
                SingleRecipeInput input = new SingleRecipeInput(slot(grid, 0));
                if (input.item().isEmpty()) return null;
                for (RecipeHolder<StonecutterRecipe> holder : manager.recipeMap().getRecipesFor(RecipeType.STONECUTTING, input, level).toList()) {
                    ItemStack result = holder.value().assemble(input);
                    if (ItemStack.isSameItemSameComponents(result, pattern.output())) return new Crafted(result, List.of());
                }
                return null;
            }
            case SMITHING -> {
                SmithingRecipeInput input = new SmithingRecipeInput(slot(grid, 0), slot(grid, 1), slot(grid, 2));
                RecipeHolder<SmithingRecipe> hint = SMITHING_HINTS.get(makes);
                Optional<RecipeHolder<SmithingRecipe>> holder = hint != null ? manager.getRecipeFor(RecipeType.SMITHING, input, level, hint)
                        : manager.getRecipeFor(RecipeType.SMITHING, input, level);
                if (holder.isEmpty()) return null;
                SMITHING_HINTS.put(makes, holder.get());
                ItemStack made = holder.get().value().assemble(input);
                return made.isEmpty() ? null : new Crafted(made, List.of());
            }
            default -> {
                CraftingInput input = CraftingInput.of(3, 3, grid);
                RecipeHolder<CraftingRecipe> hint = CRAFTING_HINTS.get(makes);
                Optional<RecipeHolder<CraftingRecipe>> holder = hint != null ? manager.getRecipeFor(RecipeType.CRAFTING, input, level, hint)
                        : manager.getRecipeFor(RecipeType.CRAFTING, input, level);
                if (holder.isEmpty()) return null;
                CRAFTING_HINTS.put(makes, holder.get());
                return new Crafted(holder.get().value().assemble(input), holder.get().value().getRemainingItems(input));
            }
        }
    }

    private static ItemStack slot(List<ItemStack> grid, int i) {
        return i < grid.size() ? grid.get(i) : ItemStack.EMPTY;
    }

    /** What the stonecutter can make from an item, one per recipe, in a steady order (by name). */
    public static List<ItemStack> stonecutterResults(ItemStack item, ServerLevel level) {
        if (item.isEmpty()) return List.of();
        SingleRecipeInput input = new SingleRecipeInput(item.copyWithCount(1));
        List<ItemStack> results = new ArrayList<>();
        for (RecipeHolder<StonecutterRecipe> holder : level.getServer().getRecipeManager().recipeMap()
                .getRecipesFor(RecipeType.STONECUTTING, input, level).toList()) {
            ItemStack result = holder.value().assemble(input);
            if (!result.isEmpty() && results.stream().noneMatch(r -> ItemStack.isSameItemSameComponents(r, result))) results.add(result);
        }
        results.sort(Comparator.comparing(s -> s.getHoverName().getString()));
        return results;
    }

    /** What the smithing table makes from a template, base and addition, or an empty stack. */
    public static ItemStack smithingResult(ItemStack template, ItemStack base, ItemStack addition, ServerLevel level) {
        SmithingRecipeInput input = new SmithingRecipeInput(template.copyWithCount(1), base.copyWithCount(1), addition.copyWithCount(1));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level)
                .map(h -> h.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
