package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * An encoded pattern.
 * <ul>
 *     <li>A <b>crafting</b> pattern is the exact 3x3 grid (one item per slot) and the result it makes. The
 *     recipe is looked up again at craft time, so container items (buckets, ...) come back correctly.
 *     Autocrafters run these.</li>
 *     <li>A <b>processing</b> pattern lists up to 9 input stacks (with amounts) that a machine turns into
 *     {@link #output()}, plus optional {@link #byproducts()}. Pattern Providers push the inputs into the
 *     machine next to them; the job waits for the main output to come back into the network.</li>
 * </ul>
 */
public record PatternData(List<ItemStack> inputs, ItemStack output, List<ItemStack> byproducts, boolean processing) {
    public static final int INPUTS = 9;
    /** Outputs of a processing pattern, the main one included. */
    public static final int OUTPUTS = 3;

    public static final Codec<PatternData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PatternData::inputs),
            ItemStack.CODEC.fieldOf("output").forGetter(PatternData::output),
            ItemStack.CODEC.listOf().optionalFieldOf("byproducts", List.of()).forGetter(PatternData::byproducts),
            Codec.BOOL.optionalFieldOf("processing", false).forGetter(PatternData::processing)
    ).apply(i, PatternData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(INPUTS)), PatternData::inputs,
            ItemStack.STREAM_CODEC, PatternData::output,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(OUTPUTS)), PatternData::byproducts,
            ByteBufCodecs.BOOL, PatternData::processing,
            PatternData::new);

    public PatternData {
        List<ItemStack> copy = new ArrayList<>(INPUTS);
        for (int i = 0; i < INPUTS; i++) {
            ItemStack s = i < inputs.size() ? inputs.get(i) : ItemStack.EMPTY;
            copy.add(s.isEmpty() ? ItemStack.EMPTY : processing ? s.copy() : s.copyWithCount(1));
        }
        inputs = List.copyOf(copy);
        output = output.copy();
        List<ItemStack> extra = new ArrayList<>();
        if (processing) {
            for (ItemStack s : byproducts) if (!s.isEmpty() && extra.size() < OUTPUTS - 1) extra.add(s.copy());
        }
        byproducts = List.copyOf(extra);
    }

    /** A crafting pattern. */
    public PatternData(List<ItemStack> inputs, ItemStack output) {
        this(inputs, output, List.of(), false);
    }

    /** A processing pattern; empty stacks in {@code outputs} are skipped and the first one left is the main output. */
    public static PatternData processing(List<ItemStack> inputs, List<ItemStack> outputs) {
        List<ItemStack> outs = outputs.stream().filter(s -> !s.isEmpty()).toList();
        if (outs.isEmpty()) throw new IllegalArgumentException("A processing pattern needs an output");
        return new PatternData(inputs, outs.getFirst(), outs.subList(1, outs.size()), true);
    }

    public ItemResource outputResource() {
        return ItemResource.of(output);
    }

    public int outputCount() {
        return output.getCount();
    }

    /** The main output followed by the byproducts. */
    public List<ItemStack> outputs() {
        List<ItemStack> list = new ArrayList<>(1 + byproducts.size());
        list.add(output);
        list.addAll(byproducts);
        return list;
    }

    /** How many of each item one craft (or one batch of a processing pattern) consumes. */
    public Map<ItemResource, Integer> inputCounts() {
        Map<ItemResource, Integer> counts = new LinkedHashMap<>();
        for (ItemStack s : inputs) {
            if (!s.isEmpty()) counts.merge(ItemResource.of(s), s.getCount(), Integer::sum);
        }
        return counts;
    }

    public CraftingInput craftingInput() {
        return CraftingInput.of(3, 3, inputs);
    }

    public Optional<RecipeHolder<CraftingRecipe>> findRecipe(ServerLevel level) {
        if (processing) return Optional.empty();
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftingInput(), level);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PatternData other)) return false;
        if (processing != other.processing || !ItemStack.matches(output, other.output)) return false;
        if (!ItemStack.listMatches(byproducts, other.byproducts)) return false;
        for (int i = 0; i < INPUTS; i++) if (!ItemStack.matches(inputs.get(i), other.inputs.get(i))) return false;
        return true;
    }

    @Override
    public int hashCode() {
        int h = (ItemStack.hashItemAndComponents(output) * 31 + output.getCount()) * 31 + (processing ? 1 : 0);
        for (ItemStack s : inputs) h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s) * 31 + s.getCount());
        for (ItemStack s : byproducts) h = h * 31 + ItemStack.hashItemAndComponents(s);
        return h;
    }
}
