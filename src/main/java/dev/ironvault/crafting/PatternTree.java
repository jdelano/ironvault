package dev.ironvault.crafting;

import dev.ironvault.Ironvault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToLongFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * The tree of patterns behind one: the pattern in the Pattern Encoding Terminal's grid, and a pattern for each part it
 * needs (and their parts, and so on) that the network has no pattern for yet. Each part gets a row, worked out by rules
 * the player can then change one row at a time:
 * <ul>
 *     <li>Something the network already has a pattern for stops there.</li>
 *     <li>A raw material (in {@link #RAW}: ingots, gems, dusts, ores, logs, crops, ... so not Mystical Agriculture's
 *     iron ingot from essence) stops there unless ticked.</li>
 *     <li>Something only a furnace makes stops there unless ticked (its pattern needs a furnace by a Pattern Provider).</li>
 *     <li>Anything else gets a pattern from its first recipe: crafting table first (vanilla's own recipes before other
 *     mods'), then stonecutter, smithing table and furnace. A recipe that needs something already being worked out
 *     further up (planks from a log from planks...) is passed over, and so is one whose ingredient can only be made
 *     from the item itself (cobblestone from stone, when stone only comes from cobblestone) unless the player picks it.</li>
 * </ul>
 * Recipes are indexed once per recipe reload.
 */
public final class PatternTree {
    /** Raw materials: the tree makes no pattern for them unless the player ticks one. Packs can add to it. */
    public static final TagKey<Item> RAW = TagKey.create(Registries.ITEM, Ironvault.id("tree_raw_materials"));
    public static final int MAX_ROWS = 96;
    public static final int MAX_DEPTH = 10;

    public enum Status {
        /** A pattern will be encoded for it. */
        ENCODE,
        /** The network has a pattern for it already. */
        HAS_PATTERN,
        /** A raw material: no pattern unless ticked. */
        RAW,
        /** Only a furnace makes it: no pattern unless ticked. */
        FURNACE,
        /** Unticked by the player. */
        EXCLUDED,
        /** No recipe makes it. */
        NO_RECIPE,
        /** Every recipe for it needs something being worked out further up. */
        LOOP;

        /** Whether the player can tick or untick it (a raw material only if some recipe makes it). */
        public boolean toggleable(int recipes) {
            return this == ENCODE || this == FURNACE || this == EXCLUDED || this == RAW && recipes > 0;
        }
    }

    /** A recipe for an item, as a pattern (its first choice of item for each ingredient). */
    public record Candidate(PatternData pattern, String recipe) {
    }

    /** The player's change to a row: tick it (1) or untick it (2) rather than follow the rules (0); which recipe (-1: the rules'). */
    public record Choice(int include, int recipe) {
        public static final Choice NONE = new Choice(0, -1);
    }

    /** One row: an item, how deep in the tree, what happens to it, which of how many recipes, and that recipe's pattern. */
    public record Row(ItemResource item, int depth, Status status, int recipe, int recipes, @Nullable PatternData pattern, long stored) {
    }

    /** The rows, the patterns to encode (in row order) and whether the tree went on past {@link #MAX_ROWS}. */
    public record Result(List<Row> rows, List<PatternData> patterns, boolean truncated) {
    }

    private static final Map<Item, List<Candidate>> INDEX = new HashMap<>();
    private static @Nullable RecipeManager indexedFor;

    private PatternTree() {
    }

    /**
     * Works out the tree under {@code root}. {@code patterned} is what the network has patterns for, {@code stored} how
     * much of something it holds; {@code choices} are the player's changes, by item. New patterns allow substitutes if
     * {@code substitutes}.
     */
    public static Result build(PatternData root, ServerLevel level, Set<Resource> patterned, ToLongFunction<ItemResource> stored,
                               Map<ItemResource, Choice> choices, boolean substitutes) {
        Builder b = new Builder(level, patterned, stored, choices, substitutes);
        ItemResource top = ItemResource.of(root.output());
        Choice choice = choices.getOrDefault(top, Choice.NONE);
        Status status = choice.include() == 2 ? Status.EXCLUDED : Status.ENCODE;
        b.seen.add(top);
        b.rows.add(new Row(top, 0, status, 0, 1, root, stored.applyAsLong(top)));
        if (status == Status.ENCODE) b.patterns.add(root);
        Set<ItemResource> path = new HashSet<>(Set.of(top));
        for (ItemResource in : parts(root, top)) b.visit(in, 1, path);
        return new Result(b.rows, b.patterns, b.truncated);
    }

    /** The distinct items a pattern takes, leaving out the item it copies (a seed it gets back). */
    private static List<ItemResource> parts(PatternData pattern, ItemResource self) {
        Set<ItemResource> parts = new LinkedHashSet<>();
        for (Resource r : pattern.ingredients().keySet()) {
            if (r instanceof ItemResource item && !item.isEmpty() && !(pattern.seed() > 0 && item.equals(self))) parts.add(item);
        }
        return new ArrayList<>(parts);
    }

    private static final class Builder {
        final ServerLevel level;
        final Set<Resource> patterned;
        final ToLongFunction<ItemResource> stored;
        final Map<ItemResource, Choice> choices;
        final boolean substitutes;
        final List<Row> rows = new ArrayList<>();
        final List<PatternData> patterns = new ArrayList<>();
        final Set<ItemResource> seen = new HashSet<>();
        boolean truncated;

        Builder(ServerLevel level, Set<Resource> patterned, ToLongFunction<ItemResource> stored, Map<ItemResource, Choice> choices,
                boolean substitutes) {
            this.level = level;
            this.patterned = patterned;
            this.stored = stored;
            this.choices = choices;
            this.substitutes = substitutes;
        }

        void visit(ItemResource item, int depth, Set<ItemResource> path) {
            if (!seen.add(item)) return;
            if (rows.size() >= MAX_ROWS || depth > MAX_DEPTH) {
                truncated = true;
                return;
            }
            long have = stored.applyAsLong(item);
            Choice choice = choices.getOrDefault(item, Choice.NONE);
            List<Candidate> all = candidates(item, level);
            if (patterned.contains(item)) {
                rows.add(new Row(item, depth, Status.HAS_PATTERN, 0, all.size(), null, have));
                return;
            }
            if (all.isEmpty()) {
                // A raw material says so even when nothing makes it (a log); it can't be ticked then
                rows.add(new Row(item, depth, isRaw(item) ? Status.RAW : Status.NO_RECIPE, 0, 0, null, have));
                return;
            }
            // The player's recipe if it doesn't loop back; otherwise the first that doesn't
            int pick = -1;
            if (choice.recipe() >= 0 && choice.recipe() < all.size() && !loops(all.get(choice.recipe()).pattern(), item, path)) pick = choice.recipe();
            for (int i = 0; i < all.size() && pick < 0; i++) {
                if (!loops(all.get(i).pattern(), item, path) && !convertsBack(all.get(i).pattern(), item)) pick = i;
            }
            if (pick < 0) {
                rows.add(new Row(item, depth, Status.LOOP, 0, all.size(), null, have));
                return;
            }
            PatternData pattern = all.get(pick).pattern();
            if (pattern.kind() == PatternData.Kind.CRAFTING && !pattern.processing()) pattern = pattern.withSubstitutes(substitutes);
            Status status = isRaw(item) ? Status.RAW : pattern.processing() ? Status.FURNACE : Status.ENCODE;
            if (choice.include() == 1) status = Status.ENCODE;
            else if (choice.include() == 2) status = Status.EXCLUDED;
            rows.add(new Row(item, depth, status, pick, all.size(), pattern, have));
            if (status != Status.ENCODE) return;
            patterns.add(pattern);
            Set<ItemResource> below = new HashSet<>(path);
            below.add(item);
            for (ItemResource in : parts(pattern, item)) visit(in, depth + 1, below);
        }

        /**
         * Whether a recipe turns something back into the item that is itself only made from the item (cobblestone from
         * stone, when stone only comes from cobblestone): a round trip, never the way to make it.
         */
        boolean convertsBack(PatternData pattern, ItemResource item) {
            for (ItemResource in : parts(pattern, item)) {
                if (patterned.contains(in) || isRaw(in)) continue;
                List<Candidate> makers = candidates(in, level);
                if (makers.isEmpty()) continue;
                boolean onlyFromItem = true;
                for (Candidate c : makers) {
                    if (!parts(c.pattern(), in).contains(item)) {
                        onlyFromItem = false;
                        break;
                    }
                }
                if (onlyFromItem) return true;
            }
            return false;
        }

        /** Whether a recipe needs something being worked out further up (or the item itself, unless as a seed). */
        boolean loops(PatternData pattern, ItemResource item, Set<ItemResource> path) {
            for (ItemResource in : parts(pattern, item)) {
                if (path.contains(in) || in.equals(item)) return true;
            }
            return false;
        }
    }

    public static boolean isRaw(ItemResource item) {
        return item.toStack(1).is(RAW);
    }

    // ------------------------------------------------------------------ recipes, indexed by what they make

    /** The recipes that make an item (with the same data), best first. */
    public static List<Candidate> candidates(ItemResource item, ServerLevel level) {
        List<Candidate> list = new ArrayList<>();
        for (Candidate c : index(level).getOrDefault(item.getItem(), List.of())) {
            if (ItemResource.of(c.pattern().output()).equals(item)) list.add(c);
        }
        return list;
    }

    private static synchronized Map<Item, List<Candidate>> index(ServerLevel level) {
        RecipeManager manager = level.getServer().getRecipeManager();
        if (manager == indexedFor) return INDEX;
        INDEX.clear();
        indexedFor = manager;
        Map<Item, List<Ranked>> ranked = new HashMap<>();
        for (RecipeHolder<?> holder : manager.recipeMap().values()) {
            Ranked r;
            try {
                r = rank(holder, level);
            } catch (RuntimeException e) {
                r = null; // a recipe some mod's code can't run on a plain grid: leave it out
            }
            if (r != null) ranked.computeIfAbsent(r.candidate().pattern().output().getItem(), k -> new ArrayList<>()).add(r);
        }
        ranked.forEach((item, list) -> {
            String ns = BuiltInRegistries.ITEM.getKey(item).getNamespace();
            list.sort(Comparator.comparingInt((Ranked r) -> r.order)
                    .thenComparingInt(r -> r.namespace.equals("minecraft") ? 0 : r.namespace.equals(ns) ? 1 : 2)
                    .thenComparing(r -> r.candidate.recipe()));
            List<Candidate> out = new ArrayList<>();
            Set<PatternData> distinct = new HashSet<>();
            for (Ranked r : list) if (distinct.add(r.candidate.pattern())) out.add(r.candidate);
            INDEX.put(item, out);
        });
        return INDEX;
    }

    private record Ranked(Candidate candidate, int order, String namespace) {
    }

    /** A recipe as a pattern, and how it ranks (crafting table, stonecutter, smithing table, furnace); null if it can't be one. */
    private static @Nullable Ranked rank(RecipeHolder<?> holder, ServerLevel level) {
        Recipe<?> recipe = holder.value();
        String id = holder.id().identifier().toString();
        String ns = holder.id().identifier().getNamespace();
        if (recipe instanceof ShapedRecipe shaped) {
            var p = shaped.pattern;
            if (p.width() > 3 || p.height() > 3) return null;
            List<ItemStack> grid = new ArrayList<>(PatternData.INPUTS);
            for (int i = 0; i < PatternData.INPUTS; i++) grid.add(ItemStack.EMPTY);
            for (int y = 0; y < p.height(); y++) {
                for (int x = 0; x < p.width(); x++) {
                    Optional<Ingredient> ing = p.ingredients().get(y * p.width() + x);
                    grid.set(y * 3 + x, ing.map(PatternTree::first).orElse(ItemStack.EMPTY));
                }
            }
            return crafting(shaped, grid, level, id, ns);
        }
        if (recipe instanceof ShapelessRecipe shapeless) {
            List<Ingredient> ings = shapeless.placementInfo().ingredients();
            if (ings.size() > PatternData.INPUTS) return null;
            List<ItemStack> grid = new ArrayList<>(PatternData.INPUTS);
            for (int i = 0; i < PatternData.INPUTS; i++) grid.add(i < ings.size() ? first(ings.get(i)) : ItemStack.EMPTY);
            return crafting(shapeless, grid, level, id, ns);
        }
        if (recipe instanceof StonecutterRecipe cut) {
            ItemStack in = first(cut.input());
            SingleRecipeInput input = new SingleRecipeInput(in);
            if (in.isEmpty() || !cut.matches(input, level)) return null;
            ItemStack out = cut.assemble(input);
            return out.isEmpty() ? null : new Ranked(new Candidate(PatternData.of(PatternData.Kind.STONECUTTING, List.of(in), out), id), 1, ns);
        }
        if (recipe instanceof SmithingTransformRecipe smith) {
            ItemStack t = smith.templateIngredient().map(PatternTree::first).orElse(ItemStack.EMPTY);
            ItemStack b = first(smith.baseIngredient());
            ItemStack a = smith.additionIngredient().map(PatternTree::first).orElse(ItemStack.EMPTY);
            SmithingRecipeInput input = new SmithingRecipeInput(t, b, a);
            if (b.isEmpty() || !smith.matches(input, level)) return null;
            ItemStack out = smith.assemble(input);
            return out.isEmpty() ? null : new Ranked(new Candidate(PatternData.of(PatternData.Kind.SMITHING, List.of(t, b, a), out), id), 2, ns);
        }
        if (recipe instanceof SmeltingRecipe smelt) {
            ItemStack in = first(smelt.input());
            SingleRecipeInput input = new SingleRecipeInput(in);
            if (in.isEmpty() || !smelt.matches(input, level)) return null;
            ItemStack out = smelt.assemble(input);
            return out.isEmpty() ? null : new Ranked(new Candidate(PatternData.processing(List.of(in), List.of(out)), id), 3, ns);
        }
        return null;
    }

    private static @Nullable Ranked crafting(net.minecraft.world.item.crafting.CraftingRecipe recipe, List<ItemStack> grid, ServerLevel level,
                                             String id, String ns) {
        if (grid.stream().allMatch(ItemStack::isEmpty) || grid.stream().anyMatch(s -> s == null)) return null;
        CraftingInput input = CraftingInput.of(3, 3, grid);
        if (!recipe.matches(input, level)) return null;
        ItemStack out = recipe.assemble(input);
        if (out.isEmpty()) return null;
        // Unpacking a storage block (one block into nine) is never a part worth a pattern of its own
        long kinds = grid.stream().filter(s -> !s.isEmpty()).count();
        if (kinds == 1 && out.getCount() >= 9) return null;
        return new Ranked(new Candidate(new PatternData(grid, out), id), 0, ns);
    }

    /** An ingredient's first item. */
    private static ItemStack first(Ingredient ingredient) {
        return ingredient.items().findFirst().map(Holder::value).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** The patterns a result encodes, as rows say. */
    public static Map<ItemResource, PatternData> byItem(Result result) {
        Map<ItemResource, PatternData> map = new LinkedHashMap<>();
        for (Row row : result.rows()) if (row.status() == Status.ENCODE && row.pattern() != null) map.put(row.item(), row.pattern());
        return map;
    }
}
