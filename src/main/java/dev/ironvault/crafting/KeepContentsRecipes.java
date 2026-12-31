package dev.ironvault.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import java.util.List;

/**
 * Crafting recipes that make one device from another and keep what was inside it: a Disk Drive with disks crafted into
 * an Advanced Disk Drive, a Pattern Provider with patterns into its slim form. They read and look like ordinary shaped
 * and shapeless recipes (JEI shows them as such); the result takes the contents of the ingredient that had some.
 */
public final class KeepContentsRecipes {
    private KeepContentsRecipes() {
    }

    /** The contents (and settings) of the first ingredient with any, put on the result. */
    static ItemStack withContents(ItemStack result, CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            var settings = input.getItem(i).get(dev.ironvault.setup.ModComponents.DEVICE_SETTINGS.get());
            if (settings != null) {
                result.set(dev.ironvault.setup.ModComponents.DEVICE_SETTINGS.get(), settings);
                break;
            }
        }
        for (int i = 0; i < input.size(); i++) {
            ItemContainerContents contents = input.getItem(i).get(DataComponents.CONTAINER);
            if (contents != null && !contents.equals(ItemContainerContents.EMPTY)) {
                result.set(DataComponents.CONTAINER, contents);
                break;
            }
        }
        return result;
    }

    public static final class Shaped extends ShapedRecipe {
        private final ItemStackTemplate result;

        public Shaped(Recipe.CommonInfo common, CraftingRecipe.CraftingBookInfo book, ShapedRecipePattern pattern, ItemStackTemplate result) {
            super(common, book, pattern, result);
            this.result = result;
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            return withContents(super.assemble(input), input);
        }

        @Override
        public RecipeSerializer<ShapedRecipe> getSerializer() {
            return SHAPED;
        }

        private static Shaped self(ShapedRecipe r) {
            return (Shaped) r;
        }

        static final MapCodec<ShapedRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(o -> self(o).commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> self(o).bookInfo),
                ShapedRecipePattern.MAP_CODEC.forGetter(o -> o.pattern),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> self(o).result)
        ).apply(i, Shaped::new));
        static final StreamCodec<RegistryFriendlyByteBuf, ShapedRecipe> STREAM_CODEC = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, o -> self(o).commonInfo,
                CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> self(o).bookInfo,
                ShapedRecipePattern.STREAM_CODEC, o -> o.pattern,
                ItemStackTemplate.STREAM_CODEC, o -> self(o).result,
                Shaped::new);
    }

    public static final class Shapeless extends ShapelessRecipe {
        private final ItemStackTemplate result;
        private final List<Ingredient> ingredients;

        public Shapeless(Recipe.CommonInfo common, CraftingRecipe.CraftingBookInfo book, ItemStackTemplate result, List<Ingredient> ingredients) {
            super(common, book, result, ingredients);
            this.result = result;
            this.ingredients = ingredients;
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            return withContents(super.assemble(input), input);
        }

        @Override
        public RecipeSerializer<ShapelessRecipe> getSerializer() {
            return SHAPELESS;
        }

        private static Shapeless self(ShapelessRecipe r) {
            return (Shapeless) r;
        }

        static final MapCodec<ShapelessRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(o -> self(o).commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> self(o).bookInfo),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> self(o).result),
                Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(o -> self(o).ingredients)
        ).apply(i, Shapeless::new));
        static final StreamCodec<RegistryFriendlyByteBuf, ShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, o -> self(o).commonInfo,
                CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> self(o).bookInfo,
                ItemStackTemplate.STREAM_CODEC, o -> self(o).result,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), o -> self(o).ingredients,
                Shapeless::new);
    }

    public static final RecipeSerializer<ShapedRecipe> SHAPED = new RecipeSerializer<>(Shaped.MAP_CODEC, Shaped.STREAM_CODEC);
    public static final RecipeSerializer<ShapelessRecipe> SHAPELESS = new RecipeSerializer<>(Shapeless.MAP_CODEC, Shapeless.STREAM_CODEC);
}
