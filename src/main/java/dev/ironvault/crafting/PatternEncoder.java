package dev.ironvault.crafting;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

/**
 * What a Pattern Encoding Terminal holds: the ghost input grid and outputs (which only record what to
 * encode, never real items), the Blank Pattern slot, the encoded pattern slot and the mode. Kept by the
 * terminal block or part, so it is still there next time.
 * <p>Modes: crafting (3x3 grid, result from the recipe), processing (inputs and outputs with amounts, and optionally a
 * face of the machine per input), stonecutting (one input; the result is picked among what the stonecutter makes from
 * it) and smithing (template, base and addition; the result from the recipe).
 */
public class PatternEncoder {
    public enum Mode {
        CRAFTING, PROCESSING, STONECUTTING, SMITHING;

        /** The pattern kind an Autocrafter runs, for the modes that aren't processing. */
        public PatternData.Kind kind() {
            return switch (this) {
                case STONECUTTING -> PatternData.Kind.STONECUTTING;
                case SMITHING -> PatternData.Kind.SMITHING;
                default -> PatternData.Kind.CRAFTING;
            };
        }

        /** Input slots in use: all nine, one for the stonecutter, three for the smithing table. */
        public int inputSlots() {
            return this == PROCESSING ? PatternData.INPUTS : kind().inputSlots();
        }

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public static Mode of(PatternData data) {
            if (data.processing()) return PROCESSING;
            return switch (data.kind()) {
                case STONECUTTING -> STONECUTTING;
                case SMITHING -> SMITHING;
                default -> CRAFTING;
            };
        }
    }

    public static final int BLANK = 0;
    public static final int ENCODED = 1;
    /** Largest amount a processing slot can ask for. */
    public static final int MAX_AMOUNT = 99;

    private final Runnable onChange;
    public final Ghosts inputs = new Ghosts(PatternData.INPUTS);
    public final Ghosts outputs = new Ghosts(PatternData.OUTPUTS);
    public final SimpleContainer patterns = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == BLANK ? stack.is(ModItems.BLANK_PATTERN.get()) : stack.is(ModItems.ENCODED_PATTERN.get());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            onChange.run();
        }
    };
    private Mode mode = Mode.CRAFTING;
    /** Whether crafting patterns encoded here may use substitutes. */
    private boolean substitutes;
    /** Encode and upload: a pattern goes straight into an Autocrafter or Pattern Provider once encoded. */
    private boolean upload;
    /** The machines the grid's recipe is for, as a recipe viewer named them (which providers it belongs in). */
    private final java.util.List<net.minecraft.world.item.Item> machines = new java.util.ArrayList<>();
    /** Processing mode: the face of the machine each input goes into ({@link PatternData#AUTO} for any). */
    private final int[] faces = new int[PatternData.INPUTS];
    /** Processing mode: clicking an input picks its face instead of changing the item. */
    private boolean editingFaces;
    /** Stonecutting mode: which of the stonecutter's results is picked, and how many there are (server side). */
    private int stoneChoice;
    private int stoneOptions;
    /** A stonecutter result to pick once the results are known (from a loaded pattern or a recipe viewer). */
    private ItemStack wantedStoneResult = ItemStack.EMPTY;

    {
        java.util.Arrays.fill(faces, PatternData.AUTO);
    }

    public PatternEncoder(Runnable onChange) {
        this.onChange = onChange;
    }

    /** A container of ghost stacks: up to {@link #MAX_AMOUNT} of an item, whatever its stack size. */
    public class Ghosts extends SimpleContainer {
        Ghosts(int size) {
            super(size);
        }

        @Override
        public int getMaxStackSize() {
            return MAX_AMOUNT;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return MAX_AMOUNT;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            onChange.run();
        }
    }

    public boolean isProcessing() {
        return mode == Mode.PROCESSING;
    }

    public Mode mode() {
        return mode;
    }

    /** The face of the machine a processing input goes into, or {@link PatternData#AUTO}. */
    public int face(int input) {
        return faces[input];
    }

    public void setFace(int input, int face) {
        int f = face >= 0 && face < 6 ? face : PatternData.AUTO;
        if (faces[input] == f) return;
        faces[input] = f;
        onChange.run();
    }

    /** The next face for an input, or the one before: any, down, up, north, south, west, east, then any again. */
    public void cycleFace(int input, boolean back) {
        int f = faces[input] + 1; // 0 = any, 1..6 = the directions
        f = Math.floorMod(f + (back ? -1 : 1), 7);
        setFace(input, f - 1);
    }

    public boolean editingFaces() {
        return editingFaces;
    }

    public void setEditingFaces(boolean on) {
        if (editingFaces == on) return;
        editingFaces = on;
        onChange.run();
    }

    public int stoneChoice() {
        return stoneChoice;
    }

    public int stoneOptions() {
        return stoneOptions;
    }

    /** Client side: the synced choice and count, for the result's tooltip. */
    public void setStoneState(int choice, int options) {
        stoneChoice = choice;
        stoneOptions = options;
    }

    /** Picks the next (or previous) stonecutter result. */
    public void cycleStone(boolean back) {
        if (stoneOptions <= 0) return;
        stoneChoice = Math.floorMod(stoneChoice + (back ? -1 : 1), stoneOptions);
        onChange.run();
    }

    /** Picks this stonecutter result once the results are worked out (next refresh). */
    public void wantStoneResult(ItemStack result) {
        wantedStoneResult = result.copy();
    }

    public boolean substitutes() {
        return substitutes;
    }

    public void setSubstitutes(boolean substitutes) {
        if (this.substitutes == substitutes) return;
        this.substitutes = substitutes;
        onChange.run();
    }

    public void setProcessing(boolean processing) {
        setMode(processing ? Mode.PROCESSING : Mode.CRAFTING);
    }

    /**
     * Switches mode. Only processing takes amounts and fluids, so in any other mode amounts drop back to 1 and fluids
     * go. The other modes work their result out from the recipe again (see {@link #refresh}).
     */
    public void setMode(Mode mode) {
        if (this.mode == mode) return;
        this.mode = mode;
        editingFaces = editingFaces && mode == Mode.PROCESSING;
        if (mode != Mode.PROCESSING) {
            for (int i = 0; i < inputs.getContainerSize(); i++) {
                ItemStack s = inputs.getItem(i);
                if (GhostFluid.isFluid(s) || GhostChemical.isChemical(s)) inputs.setItem(i, ItemStack.EMPTY);
                else if (s.getCount() > 1) inputs.setItem(i, s.copyWithCount(1));
            }
            for (int i = 0; i < outputs.getContainerSize(); i++) {
                if (GhostFluid.isFluid(outputs.getItem(i)) || GhostChemical.isChemical(outputs.getItem(i))) outputs.setItem(i, ItemStack.EMPTY);
            }
        }
        onChange.run();
    }

    public boolean upload() {
        return upload;
    }

    public void setUpload(boolean upload) {
        this.upload = upload;
    }

    /** The machines the grid's recipe is for (empty when it was filled by hand). */
    public java.util.List<net.minecraft.world.item.Item> machines() {
        return machines;
    }

    public void setMachines(java.util.Collection<net.minecraft.world.item.Item> items) {
        machines.clear();
        machines.addAll(items);
    }

    public void clear() {
        machines.clear();
        inputs.clearContent();
        outputs.clearContent();
        java.util.Arrays.fill(faces, PatternData.AUTO);
        stoneChoice = 0;
        onChange.run();
    }

    /** Recomputes the result in the modes that take it from the recipe (server side). */
    public void refresh(ServerLevel level) {
        if (mode == Mode.PROCESSING) return;
        if (mode == Mode.STONECUTTING) {
            List<ItemStack> results = PatternRecipes.stonecutterResults(plain(inputs.getItem(0)), level);
            stoneOptions = results.size();
            if (!wantedStoneResult.isEmpty()) {
                for (int i = 0; i < results.size(); i++) {
                    if (ItemStack.isSameItemSameComponents(results.get(i), wantedStoneResult)) stoneChoice = i;
                }
                if (!results.isEmpty()) wantedStoneResult = ItemStack.EMPTY;
            }
            if (stoneChoice >= stoneOptions) stoneChoice = 0;
            ItemStack result = results.isEmpty() ? ItemStack.EMPTY : results.get(stoneChoice);
            if (!ItemStack.matches(result, outputs.getItem(0))) outputs.setItem(0, result);
            return;
        }
        if (mode == Mode.SMITHING) {
            ItemStack result = PatternRecipes.smithingResult(plain(inputs.getItem(0)), plain(inputs.getItem(1)), plain(inputs.getItem(2)), level);
            if (!ItemStack.matches(result, outputs.getItem(0))) outputs.setItem(0, result);
            return;
        }
        ItemStack result = ItemStack.EMPTY;
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            ItemStack s = inputs.getItem(i);
            grid.add(GhostFluid.isFluid(s) || GhostChemical.isChemical(s) ? ItemStack.EMPTY : s.copyWithCount(Math.min(1, s.getCount())));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getServer().getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
        if (recipe.isPresent()) result = recipe.get().value().assemble(input);
        if (!ItemStack.matches(result, outputs.getItem(0))) outputs.setItem(0, result);
    }

    /** How much a ghost stack asks for: millibuckets for a fluid or chemical marker, the count for an item. */
    public static int ghostAmount(ItemStack s) {
        if (GhostFluid.isFluid(s)) return GhostFluid.fluid(s).getAmount();
        if (GhostChemical.isChemical(s)) return GhostChemical.amount(s);
        return s.getCount();
    }

    /** The most a ghost slot can ask for of what {@code s} is: 99 items, or 99 buckets of a fluid or chemical. */
    private static int ghostMax(ItemStack s) {
        return GhostFluid.isFluid(s) || GhostChemical.isChemical(s) ? GhostFluid.MAX_AMOUNT : MAX_AMOUNT;
    }

    /** {@code s} asking for {@code amount} instead. */
    private static ItemStack withAmount(ItemStack s, int amount) {
        if (GhostFluid.isFluid(s)) return GhostFluid.stack(GhostFluid.resource(s), amount);
        if (GhostChemical.isChemical(s)) return GhostChemical.stack(GhostChemical.resource(s), amount);
        return s.copyWithCount(amount);
    }

    /** What a ghost stack is: 0 an item, 1 a fluid, 2 a chemical. */
    public static int ghostKind(ItemStack s) {
        return GhostFluid.isFluid(s) ? 1 : GhostChemical.isChemical(s) ? 2 : 0;
    }

    /** Whether two ghost stacks stand for the same thing, whatever their amounts: the same item and data, fluid or chemical. */
    public static boolean sameGhost(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || ghostKind(a) != ghostKind(b)) return false;
        return switch (ghostKind(a)) {
            case 1 -> GhostFluid.resource(a).equals(GhostFluid.resource(b));
            case 2 -> GhostChemical.resource(a).equals(GhostChemical.resource(b));
            default -> ItemStack.isSameItemSameComponents(a, b);
        };
    }

    /**
     * Processing mode: multiplies (or divides) every amount in the grid, inputs and outputs, by {@code factor}. Changes
     * nothing and answers false outside processing mode, with an empty grid, when an amount would pass what a slot can ask
     * for (99 items, 99 buckets), or, dividing, when an amount doesn't divide evenly.
     */
    public boolean scale(int factor, boolean divide) {
        if (!canScale(factor, divide)) return false;
        for (SimpleContainer grid : List.of(inputs, outputs)) {
            for (int i = 0; i < grid.getContainerSize(); i++) {
                ItemStack s = grid.getItem(i);
                if (s.isEmpty()) continue;
                int amount = ghostAmount(s);
                grid.setItem(i, withAmount(s, divide ? amount / factor : amount * factor));
            }
        }
        onChange.run();
        return true;
    }

    /** Whether {@link #scale} would change the grid. */
    public boolean canScale(int factor, boolean divide) {
        if (mode != Mode.PROCESSING || factor < 2 || isEmpty()) return false;
        for (SimpleContainer grid : List.of(inputs, outputs)) {
            for (int i = 0; i < grid.getContainerSize(); i++) {
                ItemStack s = grid.getItem(i);
                if (s.isEmpty()) continue;
                int amount = ghostAmount(s);
                if (divide ? amount % factor != 0 : (long) amount * factor > ghostMax(s)) return false;
            }
        }
        return true;
    }

    /**
     * Puts {@code to} in place of every ghost that is {@code from}, each keeping its amount, and answers how many slots
     * changed. In processing mode outputs change too; in the other modes only inputs, and {@link #refresh} works out the
     * result again. An item is only replaced by an item, a fluid by a fluid and a chemical by a chemical.
     */
    public int replace(ItemStack from, ItemStack to) {
        if (from.isEmpty() || to.isEmpty() || ghostKind(from) != ghostKind(to) || sameGhost(from, to)) return 0;
        int changed = 0;
        for (int i = 0; i < mode.inputSlots(); i++) {
            ItemStack s = inputs.getItem(i);
            if (sameGhost(s, from)) {
                inputs.setItem(i, withAmount(to, ghostAmount(s)));
                changed++;
            }
        }
        if (mode == Mode.PROCESSING) {
            for (int i = 0; i < outputs.getContainerSize(); i++) {
                ItemStack s = outputs.getItem(i);
                if (sameGhost(s, from)) {
                    outputs.setItem(i, withAmount(to, ghostAmount(s)));
                    changed++;
                }
            }
        }
        if (changed > 0) onChange.run();
        return changed;
    }

    /** An input as a recipe sees it: one item, nothing for a fluid. */
    private static ItemStack plain(ItemStack s) {
        return s.isEmpty() || GhostFluid.isFluid(s) || GhostChemical.isChemical(s) ? ItemStack.EMPTY : s.copyWithCount(1);
    }

    /** The pattern the grid describes, or null if it is not a complete pattern. */
    public @Nullable PatternData pattern() {
        if (mode == Mode.STONECUTTING || mode == Mode.SMITHING) {
            List<ItemStack> in = new ArrayList<>();
            boolean any = false;
            for (int i = 0; i < PatternData.INPUTS; i++) {
                ItemStack s = i < mode.inputSlots() ? plain(inputs.getItem(i)) : ItemStack.EMPTY;
                in.add(s);
                any |= !s.isEmpty();
            }
            ItemStack result = outputs.getItem(0);
            return !any || result.isEmpty() || GhostFluid.isFluid(result) ? null : PatternData.of(mode.kind(), in, result);
        }
        boolean processing = isProcessing();
        List<ItemStack> in = new ArrayList<>();
        List<FluidStack> fluidIn = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            ItemStack s = inputs.getItem(i);
            FluidStack fluid = GhostFluid.fluid(s);
            if (!fluid.isEmpty() && !processing) fluid = FluidStack.EMPTY;
            // A chemical marker stays in its slot as it is (only processing patterns keep one)
            boolean chemical = GhostChemical.isChemical(s);
            in.add(fluid.isEmpty() && !GhostFluid.isFluid(s) && (processing || !chemical) ? s.copy() : ItemStack.EMPTY);
            fluidIn.add(fluid);
            any |= !in.getLast().isEmpty() || !fluid.isEmpty();
        }
        if (!any) return null;
        if (!processing) {
            ItemStack result = outputs.getItem(0);
            return result.isEmpty() || GhostFluid.isFluid(result) || GhostChemical.isChemical(result) ? null : new PatternData(in, result, substitutes);
        }
        List<ItemStack> out = new ArrayList<>();
        List<FluidStack> fluidOut = new ArrayList<>();
        for (int i = 0; i < outputs.getContainerSize(); i++) {
            ItemStack s = outputs.getItem(i);
            FluidStack fluid = GhostFluid.fluid(s);
            out.add(GhostFluid.isFluid(s) ? ItemStack.EMPTY : s.copy());
            fluidOut.add(fluid);
        }
        if (out.stream().allMatch(ItemStack::isEmpty) && fluidOut.stream().allMatch(FluidStack::isEmpty)) return null;
        List<Integer> sides = new ArrayList<>();
        for (int f : faces) sides.add(f);
        return PatternData.processing(in, fluidIn, out, fluidOut).withFaces(sides);
    }

    /**
     * Writes the grid onto a pattern: rewrites the pattern in the encoded slot if there is one, or uses up a
     * Blank Pattern. An empty grid written over an encoded pattern wipes it: it goes back to the blank slot as a
     * Blank Pattern. Returns whether a pattern was written (or wiped).
     */
    public boolean encode(ServerLevel level) {
        refresh(level);
        PatternData data = pattern();
        if (data == null) return isEmpty() && wipe();
        ItemStack encoded = patterns.getItem(ENCODED);
        if (encoded.isEmpty()) {
            ItemStack blank = patterns.getItem(BLANK);
            if (blank.isEmpty()) return false;
            blank.shrink(1);
            encoded = new ItemStack(ModItems.ENCODED_PATTERN.get());
        } else {
            encoded = encoded.copy();
        }
        encoded.set(ModComponents.PATTERN.get(), data);
        patterns.setItem(ENCODED, encoded);
        patterns.setChanged();
        return true;
    }

    /** Whether every ghost slot is empty. */
    public boolean isEmpty() {
        return inputs.isEmpty() && outputs.isEmpty();
    }

    /** Turns the pattern in the encoded slot back into a Blank Pattern in the blank slot, if there is room. */
    private boolean wipe() {
        if (patterns.getItem(ENCODED).isEmpty()) return false;
        ItemStack blanks = patterns.getItem(BLANK);
        if (blanks.isEmpty()) {
            patterns.setItem(BLANK, new ItemStack(ModItems.BLANK_PATTERN.get()));
        } else if (blanks.getCount() < blanks.getMaxStackSize()) {
            blanks.grow(1);
        } else {
            return false;
        }
        patterns.setItem(ENCODED, ItemStack.EMPTY);
        patterns.setChanged();
        return true;
    }

    /** Copies an encoded pattern back into the grid, so it can be changed and encoded again. */
    public void load(PatternData data) {
        mode = Mode.of(data);
        if (mode == Mode.CRAFTING) substitutes = data.substitutes();
        for (int i = 0; i < faces.length; i++) faces[i] = data.processing() ? data.faces().get(i) : PatternData.AUTO;
        if (mode == Mode.STONECUTTING) wantStoneResult(data.output());
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            ItemStack item = data.inputs().get(i);
            inputs.setItem(i, item.isEmpty() ? GhostFluid.stack(data.fluidInputs().get(i)) : item.copy());
        }
        // Main output first (item or fluid), then item byproducts, then fluid byproducts
        List<ItemStack> outs = new ArrayList<>();
        List<FluidStack> fluids = data.fluidOutputs();
        int fluidFrom = 0;
        if (!data.output().isEmpty()) {
            outs.add(data.output().copy());
        } else if (!fluids.isEmpty()) {
            outs.add(GhostFluid.stack(fluids.getFirst()));
            fluidFrom = 1;
        }
        for (ItemStack s : data.byproducts()) outs.add(s.copy());
        for (int i = fluidFrom; i < fluids.size(); i++) outs.add(GhostFluid.stack(fluids.get(i)));
        for (int i = 0; i < outputs.getContainerSize(); i++) outputs.setItem(i, i < outs.size() ? outs.get(i) : ItemStack.EMPTY);
        onChange.run();
    }

    /** The real items inside (the patterns); the ghost stacks are never dropped. */
    public List<ItemStack> drops() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < patterns.getContainerSize(); i++) if (!patterns.getItem(i).isEmpty()) list.add(patterns.getItem(i).copy());
        return list;
    }

    public void save(ValueOutput output) {
        output.putString("mode", mode.name().toLowerCase(java.util.Locale.ROOT));
        output.putBoolean("substitutes", substitutes);
        if (upload) output.putBoolean("upload", true);
        if (!machines.isEmpty()) output.store("machines", net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec().listOf(), List.copyOf(machines));
        output.putIntArray("faces", faces.clone());
        output.putInt("stone_choice", stoneChoice);
        ContainerHelper.saveAllItems(output.child("inputs"), inputs.getItems());
        ContainerHelper.saveAllItems(output.child("outputs"), outputs.getItems());
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
    }

    public void load(ValueInput input) {
        String saved = input.getStringOr("mode", input.getBooleanOr("processing", false) ? "processing" : "crafting");
        mode = Mode.CRAFTING;
        for (Mode m : Mode.values()) if (m.name().equalsIgnoreCase(saved)) mode = m;
        substitutes = input.getBooleanOr("substitutes", false);
        upload = input.getBooleanOr("upload", false);
        machines.clear();
        machines.addAll(input.read("machines", net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec().listOf()).orElse(List.of()));
        java.util.Arrays.fill(faces, PatternData.AUTO);
        input.getIntArray("faces").ifPresent(a -> {
            for (int i = 0; i < Math.min(a.length, faces.length); i++) faces[i] = a[i] >= 0 && a[i] < 6 ? a[i] : PatternData.AUTO;
        });
        stoneChoice = Math.max(0, input.getIntOr("stone_choice", 0));
        inputs.getItems().clear();
        outputs.getItems().clear();
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("inputs"), inputs.getItems());
        ContainerHelper.loadAllItems(input.childOrEmpty("outputs"), outputs.getItems());
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
    }
}
