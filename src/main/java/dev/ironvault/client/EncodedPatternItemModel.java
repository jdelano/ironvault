package dev.ironvault.client;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws an encoded pattern as its pattern sheet, or, while Shift is held, as what the pattern makes (for a fluid, its
 * bucket), wherever the pattern is shown: in a slot, on the cursor, in a hand. Only the look changes.
 */
public class EncodedPatternItemModel implements ItemModel {
    private final ItemModel sheet;

    public EncodedPatternItemModel(ItemModel sheet) {
        this.sheet = sheet;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        ItemStack makes = Minecraft.getInstance().hasShiftDown() ? makes(item) : ItemStack.EMPTY;
        if (makes.isEmpty()) {
            sheet.update(output, item, resolver, displayContext, level, owner, seed);
        } else {
            resolver.appendItemLayers(output, makes, displayContext, level, owner, seed);
        }
    }

    /** What a pattern makes, as an item to draw (a fluid as its bucket); empty if there's nothing to show instead of the sheet. */
    static ItemStack makes(ItemStack pattern) {
        PatternData data = PatternItem.data(pattern);
        if (data == null) return ItemStack.EMPTY;
        ItemStack out = data.output();
        if (out.isEmpty() && !data.fluidOutputs().isEmpty()) {
            FluidStack fluid = data.fluidOutputs().getFirst();
            out = new ItemStack(fluid.getFluid().getBucket());
        }
        // A pattern that makes patterns keeps its own look (drawing the inner one would only show another sheet)
        return out.isEmpty() || out.getItem() instanceof PatternItem ? ItemStack.EMPTY : out;
    }

    /** JSON: {"type": "ironvault:encoded_pattern", "sheet": the item model to draw without Shift}. */
    public record Unbaked(ItemModel.Unbaked sheet) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ItemModels.CODEC.fieldOf("sheet").forGetter(Unbaked::sheet)
        ).apply(i, Unbaked::new));

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            sheet.resolveDependencies(resolver);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return new EncodedPatternItemModel(sheet.bake(context, transformation));
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
