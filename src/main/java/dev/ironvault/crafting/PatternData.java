package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * An encoded pattern.
 * <ul>
 *     <li>A <b>crafting</b> pattern is the exact 3x3 grid (one item per slot) and the result it makes. The
 *     recipe is looked up again at craft time, so container items (buckets, ...) come back correctly.
 *     Autocrafters run these.</li>
 *     <li>A <b>processing</b> pattern lists up to 9 inputs and up to 3 outputs, each an item stack or an
 *     amount of fluid, for a machine to process. The first output is the main one; the rest are
 *     byproducts. Pattern Providers push the inputs into the machine next to them; the job waits for the
 *     main output to come back into the network.</li>
 * </ul>
 * Fluid inputs sit in {@link #fluidInputs()} at the same index as their slot (an input slot holds an item
 * or a fluid, never both). {@link #fluidOutputs()} lists fluid outputs in order; when the main output is a
 * fluid, {@link #output()} is empty and the main output is the first fluid output.
 * A crafting pattern with {@link #substitutes()} may use other items its recipe accepts in a slot (birch
 * planks for oak, ...) when the encoded one runs short; see {@link Substitutes}.
 * <p>A pattern an Autocrafter runs has a {@link #kind()}: a crafting-table recipe (the 3x3 grid), a stonecutter recipe
 * (its one input in slot 0, the chosen result as the output) or a smithing-table recipe (template, base and addition
 * in slots 0 to 2). A processing pattern may say which face of the machine each input goes into ({@link #faces()}:
 * a {@link Direction} ordinal per input, or {@link #AUTO}); an Advanced Pattern Provider follows it.
 */
public record PatternData(List<ItemStack> inputs, ItemStack output, List<ItemStack> byproducts, boolean processing,
                          List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, boolean substitutes, Kind kind, List<Integer> faces) {
    /** What an Autocrafter does with a pattern that isn't a processing one. */
    public enum Kind implements net.minecraft.util.StringRepresentable {
        CRAFTING, STONECUTTING, SMITHING;

        public static final Codec<Kind> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** Grid slots the recipe reads: all nine, one, or three. */
        public int inputSlots() {
            return switch (this) {
                case CRAFTING -> INPUTS;
                case STONECUTTING -> 1;
                case SMITHING -> 3;
            };
        }
    }

    /** An input with no face chosen: the provider picks one, as it always did. */
    public static final int AUTO = -1;
    public static final int INPUTS = 9;
    /** Outputs of a processing pattern, the main one included. */
    public static final int OUTPUTS = 3;

    public static final Codec<PatternData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PatternData::inputs),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("output", ItemStack.EMPTY).forGetter(PatternData::output),
            ItemStack.CODEC.listOf().optionalFieldOf("byproducts", List.of()).forGetter(PatternData::byproducts),
            Codec.BOOL.optionalFieldOf("processing", false).forGetter(PatternData::processing),
            FluidStack.OPTIONAL_CODEC.listOf().optionalFieldOf("fluid_inputs", List.of()).forGetter(PatternData::fluidInputs),
            FluidStack.CODEC.listOf().optionalFieldOf("fluid_outputs", List.of()).forGetter(PatternData::fluidOutputs),
            Codec.BOOL.optionalFieldOf("substitutes", false).forGetter(PatternData::substitutes),
            Kind.CODEC.optionalFieldOf("kind", Kind.CRAFTING).forGetter(PatternData::kind),
            Codec.INT.listOf().optionalFieldOf("faces", List.of()).forGetter(p -> p.hasFaces() ? p.faces() : List.of())
    ).apply(i, PatternData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(INPUTS)), PatternData::inputs,
            ItemStack.OPTIONAL_STREAM_CODEC, PatternData::output,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(OUTPUTS)), PatternData::byproducts,
            ByteBufCodecs.BOOL, PatternData::processing,
            FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(INPUTS)), PatternData::fluidInputs,
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list(OUTPUTS)), PatternData::fluidOutputs,
            ByteBufCodecs.BOOL, PatternData::substitutes,
            ByteBufCodecs.idMapper(i -> Kind.values()[Math.clamp(i, 0, Kind.values().length - 1)], Kind::ordinal), PatternData::kind,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(INPUTS)), PatternData::faces,
            PatternData::new);

    public PatternData {
        List<ItemStack> copy = new ArrayList<>(INPUTS);
        List<FluidStack> fluidCopy = new ArrayList<>(INPUTS);
        for (int i = 0; i < INPUTS; i++) {
            ItemStack s = i < inputs.size() ? inputs.get(i) : ItemStack.EMPTY;
            copy.add(s.isEmpty() ? ItemStack.EMPTY : processing ? s.copy() : s.copyWithCount(1));
            FluidStack f = processing && s.isEmpty() && i < fluidInputs.size() ? fluidInputs.get(i) : FluidStack.EMPTY;
            fluidCopy.add(f.isEmpty() ? FluidStack.EMPTY : f.copy());
        }
        inputs = List.copyOf(copy);
        fluidInputs = List.copyOf(fluidCopy);
        output = output.copy();
        List<FluidStack> fluidsOut = new ArrayList<>();
        // At most OUTPUTS outputs in all: the main one, then item byproducts, then fluid byproducts
        int slots = output.isEmpty() ? OUTPUTS : OUTPUTS - 1;
        if (processing) {
            for (FluidStack f : fluidOutputs) if (!f.isEmpty() && fluidsOut.size() < slots) fluidsOut.add(f.copy());
        }
        List<ItemStack> extra = new ArrayList<>();
        if (processing && !(output.isEmpty() && fluidsOut.isEmpty())) {
            int room = slots - fluidsOut.size();
            for (ItemStack s : byproducts) if (!s.isEmpty() && extra.size() < room) extra.add(s.copy());
        }
        byproducts = List.copyOf(extra);
        fluidOutputs = List.copyOf(fluidsOut);
        if (kind == null || processing) kind = Kind.CRAFTING;
        substitutes = substitutes && !processing && kind == Kind.CRAFTING;
        List<Integer> sides = new ArrayList<>(INPUTS);
        for (int i = 0; i < INPUTS; i++) {
            int face = processing && faces != null && i < faces.size() ? faces.get(i) : AUTO;
            sides.add(face >= 0 && face < 6 ? face : AUTO);
        }
        faces = List.copyOf(sides);
    }

    public PatternData(List<ItemStack> inputs, ItemStack output, List<ItemStack> byproducts, boolean processing,
                       List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, boolean substitutes) {
        this(inputs, output, byproducts, processing, fluidInputs, fluidOutputs, substitutes, Kind.CRAFTING, List.of());
    }

    public PatternData(List<ItemStack> inputs, ItemStack output, List<ItemStack> byproducts, boolean processing,
                       List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs) {
        this(inputs, output, byproducts, processing, fluidInputs, fluidOutputs, false);
    }

    /** A stonecutter or smithing-table pattern (or a crafting one): inputs in their slots, and what it makes. */
    public static PatternData of(Kind kind, List<ItemStack> inputs, ItemStack output) {
        return new PatternData(inputs, output, List.of(), false, List.of(), List.of(), false, kind, List.of());
    }

    /** The same processing pattern with a face chosen for each input ({@link #AUTO} for none). */
    public PatternData withFaces(List<Integer> faces) {
        return new PatternData(inputs, output, byproducts, processing, fluidInputs, fluidOutputs, substitutes, kind, faces);
    }

    /**
     * How much of what it makes the pattern also takes in, when it makes more than it takes (a smithing template
     * copied: one template in, two out): a seed the job needs once and gets back. 0 for every other pattern.
     */
    public long seed() {
        Resource main = mainOutput();
        if (main.isEmpty()) return 0;
        long in = ingredients().getOrDefault(main, 0L);
        return in > 0 && mainAmount() > in ? in : 0;
    }

    /** Whether any input has a face chosen. */
    public boolean hasFaces() {
        for (int f : faces) if (f != AUTO) return true;
        return false;
    }

    /** The face of the machine an input goes into, or null to let the provider pick. */
    public @Nullable Direction face(int input) {
        int f = input < faces.size() ? faces.get(input) : AUTO;
        return f == AUTO ? null : Direction.from3DDataValue(f);
    }

    /** A crafting pattern. */
    public PatternData(List<ItemStack> inputs, ItemStack output) {
        this(inputs, output, false);
    }

    /** A crafting pattern that may (or may not) use substitutes. */
    public PatternData(List<ItemStack> inputs, ItemStack output, boolean substitutes) {
        this(inputs, output, List.of(), false, List.of(), List.of(), substitutes);
    }

    /** The same pattern with substitutes allowed or not. */
    public PatternData withSubstitutes(boolean on) {
        return on == substitutes ? this : new PatternData(inputs, output, byproducts, processing, fluidInputs, fluidOutputs, on, kind, faces);
    }

    /** A pattern without fluids. */
    public PatternData(List<ItemStack> inputs, ItemStack output, List<ItemStack> byproducts, boolean processing) {
        this(inputs, output, byproducts, processing, List.of(), List.of());
    }

    /** A processing pattern; empty stacks in {@code outputs} are skipped and the first one left is the main output. */
    public static PatternData processing(List<ItemStack> inputs, List<ItemStack> outputs) {
        return processing(inputs, List.of(), outputs, List.of());
    }

    /**
     * A processing pattern from input and output slots that each hold an item or a fluid ({@code fluidInputs}
     * and {@code fluidOutputs} line up with {@code inputs} and {@code outputs}). The first output slot that
     * holds anything is the main output.
     */
    public static PatternData processing(List<ItemStack> inputs, List<FluidStack> fluidInputs, List<ItemStack> outputs,
                                         List<FluidStack> fluidOutputs) {
        ItemStack main = ItemStack.EMPTY;
        boolean mainIsFluid = false;
        boolean found = false;
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        int slots = Math.max(outputs.size(), fluidOutputs.size());
        for (int i = 0; i < slots; i++) {
            ItemStack item = i < outputs.size() ? outputs.get(i) : ItemStack.EMPTY;
            FluidStack fluid = i < fluidOutputs.size() ? fluidOutputs.get(i) : FluidStack.EMPTY;
            if (!item.isEmpty()) {
                if (!found) main = item;
                else items.add(item);
                found = true;
            } else if (!fluid.isEmpty()) {
                if (!found) mainIsFluid = true;
                fluids.add(fluid);
                found = true;
            }
        }
        if (!found) throw new IllegalArgumentException("A processing pattern needs an output");
        if (mainIsFluid) main = ItemStack.EMPTY;
        return new PatternData(inputs, main, items, true, fluidInputs, fluids);
    }

    /**
     * What a slot's stack stands for: a Mekanism chemical marker ({@link GhostChemical}) in a processing pattern stands for
     * its chemical, any other stack for its item.
     */
    public static Resource resourceOf(ItemStack stack) {
        dev.ironvault.storage.ChemicalResource chemical = GhostChemical.resource(stack);
        return chemical.isEmpty() ? ItemResource.of(stack) : chemical;
    }

    /** How much a slot's stack stands for: a chemical marker's millibuckets, or the stack's count. */
    public static long amountOf(ItemStack stack) {
        return GhostChemical.isChemical(stack) ? GhostChemical.amount(stack) : stack.getCount();
    }

    /** The item the pattern makes; empty when its main output is a fluid or a chemical. */
    public ItemResource outputResource() {
        return GhostChemical.isChemical(output) ? ItemResource.EMPTY : ItemResource.of(output);
    }

    /** How many of {@link #outputResource()} one craft makes (0 when the main output is a fluid). */
    public int outputCount() {
        return output.getCount();
    }

    /** What the pattern makes: an item, or a fluid. */
    public Resource mainOutput() {
        return !output.isEmpty() || fluidOutputs.isEmpty() ? resourceOf(output) : FluidResource.of(fluidOutputs.getFirst());
    }

    /** How much of {@link #mainOutput()} one craft or batch makes (millibuckets for a fluid). */
    public long mainAmount() {
        return !output.isEmpty() || fluidOutputs.isEmpty() ? amountOf(output) : fluidOutputs.getFirst().getAmount();
    }

    /** The main output (if an item) followed by the item byproducts. */
    public List<ItemStack> outputs() {
        List<ItemStack> list = new ArrayList<>(1 + byproducts.size());
        if (!output.isEmpty()) list.add(output);
        list.addAll(byproducts);
        return list;
    }

    /** Every output with its amount, the main one first. */
    public Map<Resource, Long> results() {
        Map<Resource, Long> map = new LinkedHashMap<>();
        map.put(mainOutput(), mainAmount());
        for (ItemStack s : byproducts) map.merge(resourceOf(s), amountOf(s), Long::sum);
        for (int i = output.isEmpty() ? 1 : 0; i < fluidOutputs.size(); i++) {
            FluidStack f = fluidOutputs.get(i);
            map.merge(FluidResource.of(f), (long) f.getAmount(), Long::sum);
        }
        return map;
    }

    public boolean usesFluids() {
        if (!fluidOutputs.isEmpty()) return true;
        for (FluidStack f : fluidInputs) if (!f.isEmpty()) return true;
        return false;
    }

    /** How many of each item one craft (or one batch of a processing pattern) consumes. Fluids are left out. */
    public Map<ItemResource, Integer> inputCounts() {
        Map<ItemResource, Integer> counts = new LinkedHashMap<>();
        for (ItemStack s : inputs) {
            if (!s.isEmpty() && !GhostChemical.isChemical(s)) counts.merge(ItemResource.of(s), s.getCount(), Integer::sum);
        }
        return counts;
    }

    /** How much of each item and fluid one craft or batch consumes (fluids in millibuckets). */
    public Map<Resource, Long> ingredients() {
        Map<Resource, Long> map = new LinkedHashMap<>();
        for (ItemStack s : inputs) {
            if (!s.isEmpty()) map.merge(resourceOf(s), amountOf(s), Long::sum);
        }
        for (FluidStack f : fluidInputs) {
            if (!f.isEmpty()) map.merge(FluidResource.of(f), (long) f.getAmount(), Long::sum);
        }
        return map;
    }

    public CraftingInput craftingInput() {
        return CraftingInput.of(3, 3, inputs);
    }

    /** The crafting-table recipe of a crafting pattern; empty for processing, stonecutter and smithing patterns. */
    public Optional<RecipeHolder<CraftingRecipe>> findRecipe(ServerLevel level) {
        if (processing || kind != Kind.CRAFTING) return Optional.empty();
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftingInput(), level);
    }

    private static boolean fluidsMatch(List<FluidStack> a, List<FluidStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!FluidStack.matches(a.get(i), b.get(i))) return false;
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PatternData other)) return false;
        if (processing != other.processing || substitutes != other.substitutes || kind != other.kind || !faces.equals(other.faces)
                || !ItemStack.matches(output, other.output)) return false;
        if (!ItemStack.listMatches(byproducts, other.byproducts)) return false;
        for (int i = 0; i < INPUTS; i++) if (!ItemStack.matches(inputs.get(i), other.inputs.get(i))) return false;
        return fluidsMatch(fluidInputs, other.fluidInputs) && fluidsMatch(fluidOutputs, other.fluidOutputs);
    }

    @Override
    public int hashCode() {
        int h = (ItemStack.hashItemAndComponents(output) * 31 + output.getCount()) * 31 + (processing ? 1 : 0) + (substitutes ? 2 : 0)
                + kind.ordinal() * 4 + faces.hashCode() * 31;
        for (ItemStack s : inputs) h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s) * 31 + s.getCount());
        for (ItemStack s : byproducts) h = h * 31 + ItemStack.hashItemAndComponents(s);
        for (FluidStack f : fluidInputs) h = h * 31 + (f.isEmpty() ? 0 : FluidStack.hashFluidAndComponents(f) * 31 + f.getAmount());
        for (FluidStack f : fluidOutputs) h = h * 31 + FluidStack.hashFluidAndComponents(f) * 31 + f.getAmount();
        return h;
    }
}
