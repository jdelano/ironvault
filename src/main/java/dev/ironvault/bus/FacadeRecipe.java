package dev.ironvault.bus;

import com.mojang.serialization.MapCodec;
import dev.ironvault.setup.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Four Cables around any full solid block (a plus shape) = 4 facades of that block. */
public class FacadeRecipe extends CustomRecipe {
    public static final FacadeRecipe INSTANCE = new FacadeRecipe();
    public static final MapCodec<FacadeRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, FacadeRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<FacadeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private static ItemStack findBlock(CraftingInput input) {
        if (input.width() != 3 || input.height() != 3 || input.ingredientCount() != 5) return ItemStack.EMPTY;
        ItemStack center = input.getItem(1, 1);
        if (!FacadeItem.canBeFacade(center)) return ItemStack.EMPTY;
        int[][] cables = {{1, 0}, {0, 1}, {2, 1}, {1, 2}};
        for (int[] c : cables) {
            if (!input.getItem(c[0], c[1]).is(ModItems.CABLE.get())) return ItemStack.EMPTY;
        }
        return center;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !findBlock(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack block = findBlock(input);
        if (block.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = FacadeItem.create(((BlockItem) block.getItem()).getBlock().defaultBlockState());
        out.setCount(4);
        return out;
    }

    @Override
    public RecipeSerializer<FacadeRecipe> getSerializer() {
        return SERIALIZER;
    }
}
