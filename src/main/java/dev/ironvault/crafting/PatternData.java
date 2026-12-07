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
 * An encoded crafting pattern: the exact 3x3 grid (one item per slot) and the result it makes.
 * The recipe is looked up again at craft time, so container items (buckets, ...) come back correctly.
 */
public record PatternData(List<ItemStack> inputs, ItemStack output) {
    public static final Codec<PatternData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PatternData::inputs),
            ItemStack.CODEC.fieldOf("output").forGetter(PatternData::output)
    ).apply(i, PatternData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)), PatternData::inputs,
            ItemStack.STREAM_CODEC, PatternData::output,
            PatternData::new);

    public PatternData {
        List<ItemStack> copy = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) copy.add(i < inputs.size() ? inputs.get(i).copyWithCount(inputs.get(i).isEmpty() ? 0 : 1) : ItemStack.EMPTY);
        inputs = List.copyOf(copy);
        output = output.copy();
    }

    public ItemResource outputResource() {
        return ItemResource.of(output);
    }

    public int outputCount() {
        return output.getCount();
    }

    /** How many of each item one craft consumes. */
    public Map<ItemResource, Integer> inputCounts() {
        Map<ItemResource, Integer> counts = new LinkedHashMap<>();
        for (ItemStack s : inputs) {
            if (!s.isEmpty()) counts.merge(ItemResource.of(s), 1, Integer::sum);
        }
        return counts;
    }

    public CraftingInput craftingInput() {
        return CraftingInput.of(3, 3, inputs);
    }

    public Optional<RecipeHolder<CraftingRecipe>> findRecipe(ServerLevel level) {
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftingInput(), level);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PatternData other)) return false;
        if (!ItemStack.matches(output, other.output)) return false;
        for (int i = 0; i < 9; i++) if (!ItemStack.matches(inputs.get(i), other.inputs.get(i))) return false;
        return true;
    }

    @Override
    public int hashCode() {
        int h = ItemStack.hashItemAndComponents(output) * 31 + output.getCount();
        for (ItemStack s : inputs) h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s));
        return h;
    }
}
