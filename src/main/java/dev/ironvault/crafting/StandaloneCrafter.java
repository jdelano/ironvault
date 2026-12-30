package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * An Autocrafter with no network around it (on its own, or beside other Autocrafters only) works by itself: pipes
 * put ingredients into its input slots, it crafts the first of its patterns it has everything for and room for, and
 * pipes take the results out of its output slots.
 * <ul>
 *     <li>Something a recipe gives back as itself (Mystical Agriculture's infusion crystals, worn a little more or
 *     not at all) goes back into the input and is used again; anything else it gives back (an empty bucket) goes to
 *     the output.</li>
 *     <li>Only what its patterns use goes in, into any free slot. So a flood of one ingredient can't crowd out the rest,
 *     the player can <b>reserve</b> an input slot for an item: it takes only that item.</li>
 *     <li>The three <b>Keep</b> slots are the player's alone (pipes can't reach them): a craft takes an ingredient from
 *     there only if its recipe gives it back, and it goes back there, so what's kept is never used up by accident.</li>
 *     <li>A worn copy of an ingredient that wears with each craft counts as the ingredient; the most worn goes first.
 *     A pattern with substitutes takes the other items its recipe accepts.</li>
 *     <li>A pattern can send its result back into the input instead of the output (for the next step of a chain, like
 *     Mystical Agriculture's essence tiers); it then crafts only when the input has room for the result. If none of its
 *     patterns uses the result, the result goes to the output after all (the input would never let it in).</li>
 *     <li>On a network (the one on its sides that aren't Interfaces), it's storage that only takes things in: what its
 *     patterns use, by the same rules as pipes, before any other storage.</li>
 * </ul>
 */
public final class StandaloneCrafter {
    public static final int INPUT_SLOTS = 9;
    /** The output and Keep grids are 2 wide and 3 tall. */
    public static final int OUTPUT_SLOTS = 6;
    public static final int KEEP_SLOTS = 6;

    /** A pattern and whether its result goes back into the input. */
    public record Entry(PatternData pattern, boolean loop) {
    }

    private final Supplier<List<Entry>> patterns;
    private final Supplier<@Nullable ServerLevel> level;
    private final BooleanSupplier standalone;
    private final SimpleContainer input;
    private final SimpleContainer output;
    /** What the player keeps in for every craft (catalysts, crystals): used only when the recipe gives it back. */
    private final SimpleContainer keep;
    /** Per input slot, the item it's reserved for (one, count 1), or empty for a free slot. */
    private final SimpleContainer reserved;
    private final ResourceHandler<ItemResource> pipes;
    /** The input slots alone: they take what pipes (or the network) bring, and give nothing back. */
    private final ResourceHandler<ItemResource> in;
    /** The input as network storage: it takes what its patterns use, first of every storage, and holds nothing to take. */
    private final dev.ironvault.network.ItemStorage storage = new dev.ironvault.network.ItemStorage() {
        @Override
        public void collect(Map<ItemResource, Long> out) {
        }

        @Override
        public long insert(ItemResource resource, long amount, boolean simulate) {
            if (resource.isEmpty() || amount <= 0) return 0;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int n = in.insert(resource, (int) Math.min(Integer.MAX_VALUE, amount), tx);
                if (!simulate) tx.commit();
                return n;
            }
        }

        @Override
        public long extract(ItemResource resource, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public boolean contains(ItemResource resource) {
            return false;
        }

        @Override
        public boolean prefers(ItemResource resource) {
            return insert(resource, 1, true) > 0;
        }

        @Override
        public boolean mayPreferUnheld() {
            return true;
        }

        @Override
        public int priority() {
            return Integer.MAX_VALUE;
        }
    };
    /** What the last craft made, for the window. */
    private ItemStack lastMade = ItemStack.EMPTY;
    /**
     * The last recipe result per pattern and the grid it came from: the same grid gives the same result, so a run of
     * crafts looks the recipe up once (a fast Advanced Autocrafter does hundreds an operation).
     */
    private final Map<PatternData, Cached> recipeCache = new HashMap<>();

    private record Cached(List<ItemStack> grid, PatternRecipes.Crafted crafted) {
        boolean matches(List<ItemStack> other) {
            if (other.size() != grid.size()) return false;
            for (int i = 0; i < grid.size(); i++) {
                if (!ItemStack.isSameItemSameComponents(grid.get(i), other.get(i))) return false;
            }
            return true;
        }
    }

    public StandaloneCrafter(Runnable onChange, Supplier<List<Entry>> patterns, Supplier<@Nullable ServerLevel> level, BooleanSupplier standalone) {
        this.patterns = patterns;
        this.level = level;
        this.standalone = standalone;
        this.input = new SimpleContainer(INPUT_SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return mayInsert(this, slot, stack);
            }

            @Override
            public void setChanged() {
                super.setChanged();
                onChange.run();
            }
        };
        this.output = new SimpleContainer(OUTPUT_SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return false;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                onChange.run();
            }
        };
        this.keep = new SimpleContainer(KEEP_SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                onChange.run();
            }
        };
        this.reserved = new SimpleContainer(INPUT_SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                onChange.run();
            }
        };
        this.in = new DelegatingResourceHandler<>(VanillaContainerWrapper.of(input)) {
            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return standalone.getAsBoolean() ? super.insert(index, resource, amount, transaction) : 0;
            }

            @Override
            public int insert(ItemResource resource, int amount, TransactionContext transaction) {
                return standalone.getAsBoolean() ? super.insert(resource, amount, transaction) : 0;
            }

            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }

            @Override
            public int extract(ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
        // Output slots refuse new items through canPlaceItem, so pipes can only take from them
        this.pipes = new CombinedResourceHandler<>(in, VanillaContainerWrapper.of(output));
    }

    public SimpleContainer input() {
        return input;
    }

    public SimpleContainer output() {
        return output;
    }

    public SimpleContainer keep() {
        return keep;
    }

    /** The item an input slot is reserved for, or an empty stack. */
    public ItemStack reserved(int slot) {
        return reserved.getItem(slot);
    }

    /** Reserves an input slot for an item (any copy of it, worn or not). What's in the slot already stays until used. */
    public void reserve(int slot, ItemStack item) {
        if (item.isEmpty()) {
            clearReservation(slot);
            return;
        }
        reserved.setItem(slot, new ItemStack(item.getItem()));
    }

    public void clearReservation(int slot) {
        reserved.setItem(slot, ItemStack.EMPTY);
    }

    /** The input as storage on its network (working on its own). */
    public dev.ironvault.network.ItemStorage storage() {
        return storage;
    }

    /** What pipes see: they put ingredients in (while it works on its own) and take results out. */
    public ResourceHandler<ItemResource> pipes() {
        return pipes;
    }

    public ItemStack lastMade() {
        return lastMade;
    }

    // ------------------------------------------------------------------ what goes in

    /**
     * Whether a slot takes an item (from pipes, the network or by hand): a slot reserved for another item never does; one
     * holding the same item does; an empty reserved slot does for its item; an empty free slot does for anything a pattern
     * uses. Nothing else limits it: reserve slots to keep room for an ingredient.
     */
    private boolean mayInsert(Container in, int slot, ItemStack stack) {
        ItemStack only = reserved.getItem(slot);
        if (!only.isEmpty() && !stack.is(only.getItem())) return false;
        ItemStack there = in.getItem(slot);
        if (!there.isEmpty()) return ItemStack.isSameItemSameComponents(there, stack);
        if (!only.isEmpty()) return true;
        return usedByPattern(stack);
    }

    /** Whether a pattern uses an item (itself, or as a substitute). */
    public boolean usedByPattern(ItemStack stack) {
        for (Set<Item> ingredient : ingredients()) if (ingredient.contains(stack.getItem())) return true;
        return false;
    }

    /**
     * The ingredients its patterns use, one set per encoded item: the item and whatever substitutes for it. Patterns using
     * the same item share one.
     */
    private List<Set<Item>> ingredients() {
        ServerLevel lvl = level.get();
        Map<Item, Set<Item>> byItem = new java.util.LinkedHashMap<>();
        for (Entry entry : patterns.get()) {
            PatternData pattern = entry.pattern();
            if (pattern.processing()) continue;
            List<List<ItemResource>> alternatives = pattern.substitutes() && lvl != null ? Substitutes.slots(pattern, lvl) : List.of();
            for (int i = 0; i < PatternData.INPUTS; i++) {
                ItemStack encoded = pattern.inputs().get(i);
                if (encoded.isEmpty()) continue;
                Set<Item> set = byItem.computeIfAbsent(encoded.getItem(), k -> new HashSet<>());
                set.add(encoded.getItem());
                if (i < alternatives.size()) for (ItemResource alt : alternatives.get(i)) set.add(alt.getItem());
            }
        }
        // An item never stands for air (empty slots and reservations hold air)
        byItem.values().forEach(set -> set.remove(net.minecraft.world.item.Items.AIR));
        return new ArrayList<>(byItem.values());
    }

    // ------------------------------------------------------------------ crafting

    /** Up to {@code crafts} crafts from what is in the input. @return how many it made. */
    public int craft(ServerLevel level, int crafts) {
        int made = 0;
        for (int n = 0; n < crafts; n++) {
            boolean any = false;
            for (Entry entry : patterns.get()) {
                if (entry.pattern().processing()) continue;
                if (craftOnce(entry.pattern(), entry.loop(), level)) {
                    any = true;
                    made++;
                    break;
                }
            }
            if (!any) break;
        }
        return made;
    }

    /** Where an ingredient is taken from: input slots first in index, then the Keep slots after them. */
    private ItemStack source(int index) {
        return index < INPUT_SLOTS ? input.getItem(index) : keep.getItem(index - INPUT_SLOTS);
    }

    /**
     * One craft of a pattern, if the input has what it takes and there's room for what it makes: in the output, or for a
     * pattern that sends its result back ({@code loop}), in the input, as pipes would put it there.
     */
    private boolean craftOnce(PatternData pattern, boolean loop, ServerLevel level) {
        Map<Integer, Integer> take = new HashMap<>();
        List<ItemStack> grid = match(pattern, level, take);
        if (grid == null) return false;
        Cached cached = recipeCache.get(pattern);
        PatternRecipes.Crafted crafted;
        if (cached != null && cached.matches(grid)) {
            crafted = cached.crafted();
        } else {
            crafted = PatternRecipes.craft(pattern, grid, level);
            if (crafted == null || crafted.result().isEmpty()) return false;
            if (recipeCache.size() > 64) recipeCache.clear();
            recipeCache.put(pattern, new Cached(grid, crafted));
        }
        // Items taken from the Keep slots go back there
        Set<Item> fromKeep = new HashSet<>();
        take.keySet().forEach(index -> {
            if (index >= INPUT_SLOTS) fromKeep.add(source(index).getItem());
        });
        // What comes back as one of the ingredients goes back where it came from; the result and anything else go out
        List<ItemStack> back = new ArrayList<>();
        List<ItemStack> out = new ArrayList<>();
        // Back into the input only if a pattern here uses it; otherwise it would never be let in
        loop = loop && usedByPattern(crafted.result());
        if (!loop) out.add(crafted.result().copy());
        for (ItemStack r : crafted.remainders()) {
            if (r.isEmpty()) continue;
            boolean ingredient = false;
            for (ItemStack used : grid) {
                if (!used.isEmpty() && used.is(r.getItem())) {
                    ingredient = true;
                    break;
                }
            }
            (ingredient ? back : out).add(r.copy());
        }
        // Try it on copies first: nothing changes unless everything fits
        SimpleContainer inCopy = copy(input);
        SimpleContainer keepCopy = copy(keep);
        SimpleContainer outCopy = copy(output);
        take.forEach((index, count) -> (index < INPUT_SLOTS ? inCopy.getItem(index) : keepCopy.getItem(index - INPUT_SLOTS)).shrink(count));
        for (ItemStack r : back) {
            ItemStack left = fromKeep.contains(r.getItem()) ? addTo(keepCopy, r) : addTo(inCopy, r);
            if (!left.isEmpty()) out.add(left);
        }
        for (ItemStack r : out) {
            if (!addTo(outCopy, r).isEmpty()) return false;
        }
        if (loop && !addToInput(inCopy, crafted.result()).isEmpty()) return false;
        for (int i = 0; i < INPUT_SLOTS; i++) input.setItem(i, inCopy.getItem(i));
        for (int i = 0; i < KEEP_SLOTS; i++) keep.setItem(i, keepCopy.getItem(i));
        for (int i = 0; i < OUTPUT_SLOTS; i++) output.setItem(i, outCopy.getItem(i));
        lastMade = crafted.result().copyWithCount(1);
        return true;
    }

    /**
     * The items the input holds for each of the pattern's slots (one each), noting in {@code take} how many come from
     * each input slot; null if something is missing.
     */
    private @Nullable List<ItemStack> match(PatternData pattern, ServerLevel level, Map<Integer, Integer> take) {
        Reusables.Returned returned = Reusables.of(pattern, level);
        List<List<ItemResource>> alternatives = pattern.substitutes() ? Substitutes.slots(pattern, level) : List.of();
        List<ItemStack> grid = new ArrayList<>(PatternData.INPUTS);
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack encoded = pattern.inputs().get(i);
            if (encoded.isEmpty()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            ItemResource wanted = ItemResource.of(encoded);
            Reusables.Wear wear = returned.wearing().get(wanted);
            // Only something the recipe gives back may come from the Keep slots
            boolean reusable = wear != null || returned.unchanged().contains(wanted);
            List<ItemResource> others = i < alternatives.size() ? alternatives.get(i) : List.of();
            int slot = pick(wanted, wear, reusable, others, pattern, level, take);
            if (slot < 0) return null;
            take.merge(slot, 1, Integer::sum);
            grid.add(source(slot).copyWithCount(1));
        }
        return grid;
    }

    /**
     * Where to take one of an ingredient from (an input slot, or a Keep slot as {@code INPUT_SLOTS + i}): the item itself, a
     * worn copy (most worn first), or a substitute. A {@code reusable} one comes from the Keep slots first.
     */
    private int pick(ItemResource wanted, Reusables.@Nullable Wear wear, boolean reusable, List<ItemResource> others, PatternData pattern,
                     ServerLevel level, Map<Integer, Integer> take) {
        if (reusable) {
            int kept = pickFrom(INPUT_SLOTS, INPUT_SLOTS + KEEP_SLOTS, wanted, wear, others, pattern, level, take);
            if (kept >= 0) return kept;
        }
        return pickFrom(0, INPUT_SLOTS, wanted, wear, others, pattern, level, take);
    }

    private int pickFrom(int from, int to, ItemResource wanted, Reusables.@Nullable Wear wear, List<ItemResource> others, PatternData pattern,
                         ServerLevel level, Map<Integer, Integer> take) {
        List<Integer> candidates = new ArrayList<>();
        for (int s = from; s < to; s++) {
            ItemStack stack = source(s);
            if (stack.getCount() - take.getOrDefault(s, 0) <= 0) continue;
            ItemResource have = ItemResource.of(stack);
            if (have.equals(wanted)
                    || wear != null && Reusables.sameButWear(have, wanted) && wear.usesLeft(have) > 0
                    || others.contains(have)
                    || pattern.substitutes() && have.getItem() == wanted.getItem() && Substitutes.acceptsVariant(pattern, wanted, have, level)) {
                candidates.add(s);
            }
        }
        if (candidates.isEmpty()) return -1;
        if (wear != null) candidates.sort(Comparator.comparingInt((Integer s) -> source(s).getDamageValue()).reversed());
        return candidates.getFirst();
    }

    private static SimpleContainer copy(SimpleContainer from) {
        SimpleContainer c = new SimpleContainer(from.getContainerSize());
        for (int i = 0; i < from.getContainerSize(); i++) c.setItem(i, from.getItem(i).copy());
        return c;
    }

    /** Adds a stack to the input (or a copy of it) by the rules pipes follow; returns what didn't fit. */
    private ItemStack addToInput(SimpleContainer c, ItemStack stack) {
        ItemStack left = stack.copy();
        for (int pass = 0; pass < 2 && !left.isEmpty(); pass++) {
            for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) {
                ItemStack there = c.getItem(i);
                if (pass == 0 ? there.isEmpty() : !there.isEmpty()) continue;
                if (!mayInsert(c, i, left)) continue;
                if (there.isEmpty()) {
                    int move = Math.min(left.getCount(), left.getMaxStackSize());
                    c.setItem(i, left.copyWithCount(move));
                    left.shrink(move);
                } else {
                    int move = Math.min(left.getCount(), there.getMaxStackSize() - there.getCount());
                    there.grow(move);
                    left.shrink(move);
                }
            }
        }
        return left;
    }

    /** Adds a stack to a container's slots, the same item's first; returns what didn't fit. */
    private static ItemStack addTo(SimpleContainer c, ItemStack stack) {
        ItemStack left = stack.copy();
        for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) {
            ItemStack there = c.getItem(i);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, left)) {
                int move = Math.min(left.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(move);
                left.shrink(move);
            }
        }
        for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) {
            if (c.getItem(i).isEmpty()) {
                c.setItem(i, left.copy());
                left = ItemStack.EMPTY;
            }
        }
        return left;
    }

    // ------------------------------------------------------------------ saving and dropping

    /** Takes everything out of the Input, Output and Keep slots (switched back to working for jobs). Reservations stay. */
    public void takeAll(java.util.function.Consumer<ItemStack> into) {
        for (SimpleContainer c : List.of(input, output, keep)) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.removeItemNoUpdate(i);
                if (!s.isEmpty()) into.accept(s);
            }
            c.setChanged();
        }
    }

    public boolean isEmpty() {
        return input.isEmpty() && output.isEmpty() && keep.isEmpty();
    }

    public void save(ValueOutput out) {
        net.minecraft.world.ContainerHelper.saveAllItems(out.child("standalone_input"), input.getItems());
        net.minecraft.world.ContainerHelper.saveAllItems(out.child("standalone_output"), output.getItems());
        net.minecraft.world.ContainerHelper.saveAllItems(out.child("standalone_keep"), keep.getItems());
        net.minecraft.world.ContainerHelper.saveAllItems(out.child("standalone_reserved"), reserved.getItems());
    }

    public void load(ValueInput in) {
        input.getItems().clear();
        output.getItems().clear();
        net.minecraft.world.ContainerHelper.loadAllItems(in.childOrEmpty("standalone_input"), input.getItems());
        // Test builds had 9 output slots: load into that many and pack them into the 6 there are now
        net.minecraft.core.NonNullList<ItemStack> saved = net.minecraft.core.NonNullList.withSize(9, ItemStack.EMPTY);
        net.minecraft.world.ContainerHelper.loadAllItems(in.childOrEmpty("standalone_output"), saved);
        for (ItemStack stack : saved) if (!stack.isEmpty()) addTo(output, stack);
        keep.getItems().clear();
        reserved.getItems().clear();
        net.minecraft.world.ContainerHelper.loadAllItems(in.childOrEmpty("standalone_keep"), keep.getItems());
        net.minecraft.world.ContainerHelper.loadAllItems(in.childOrEmpty("standalone_reserved"), reserved.getItems());
    }

    /** How many of an item the Keep slots hold (tests). */
    public int kept(Item item) {
        int n = 0;
        for (int i = 0; i < KEEP_SLOTS; i++) if (keep.getItem(i).is(item)) n += keep.getItem(i).getCount();
        return n;
    }

    /** For counting an item in the input (tests, tooltips). */
    public int count(Item item) {
        int n = 0;
        for (int i = 0; i < INPUT_SLOTS; i++) if (input.getItem(i).is(item)) n += input.getItem(i).getCount();
        return n;
    }
}
