package dev.ironvault.client;

import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.bus.FacadeItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws a facade item as a thin plate cut from its block's own model, so a stone facade looks like a
 * slice of stone. Facades without a block (never normally seen) use the flat fallback model.
 */
public class FacadeItemModel implements ItemModel {
    /** The plate: full width and height, 2 px thick, centred so it turns about its middle. */
    private static final float[] MIN = {0f, 0f, 7f / 16f};
    private static final float[] MAX = {1f, 1f, 9f / 16f};

    private final ItemModel fallback;
    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final Map<BlockState, Plate> plates = new ConcurrentHashMap<>();

    private record Plate(List<BakedQuad> quads, Vector3fc[] extents, int[] tints, boolean animated) {
    }

    public FacadeItemModel(ItemModel fallback, ModelRenderProperties properties, Matrix4fc transformation) {
        this.fallback = fallback;
        this.properties = properties;
        this.transformation = transformation;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        BlockState state = FacadeItem.stateOf(item);
        if (state == null) {
            fallback.update(output, item, resolver, displayContext, level, owner, seed);
            return;
        }
        Plate plate = plates.computeIfAbsent(state, FacadeItemModel::cut);
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(state);
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        for (int tint : plate.tints()) layer.tintLayers().add(tint);
        layer.setExtents(plate::extents);
        layer.setLocalTransform(transformation);
        properties.applyToLayer(layer, displayContext);
        layer.prepareQuadList().addAll(plate.quads());
        if (plate.animated()) output.setAnimated();
    }

    /** Clips every quad of the block's model to the plate, and works out its tint colours. */
    private static Plate cut(BlockState state) {
        Minecraft mc = Minecraft.getInstance();
        BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        List<BakedQuad> quads = new ArrayList<>();
        int maxTint = -1;
        boolean animated = false;
        for (BlockStateModelPart part : parts) {
            List<BakedQuad> all = new ArrayList<>(part.getQuads(null));
            for (Direction d : Direction.values()) all.addAll(part.getQuads(d));
            for (BakedQuad quad : all) {
                BakedQuad clipped = CableBusModel.clip(quad, MIN, MAX);
                if (clipped == null) continue;
                quads.add(clipped);
                maxTint = Math.max(maxTint, clipped.materialInfo().tintIndex());
                animated |= clipped.materialInfo().sprite().contents().isAnimated();
            }
        }
        int[] tints = new int[maxTint + 1];
        for (int i = 0; i < tints.length; i++) {
            BlockTintSource source = mc.getBlockColors().getTintSource(state, i);
            tints[i] = source == null ? -1 : 0xFF000000 | source.color(state);
        }
        return new Plate(List.copyOf(quads), CuboidItemModelWrapper.computeExtents(quads), tints, animated);
    }

    /**
     * JSON: {"type": "ironvault:facade", "display": model id whose display transforms to use,
     * "fallback": an item model for facades without a block}.
     */
    public record Unbaked(Identifier display, ItemModel.Unbaked fallback) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("display").forGetter(Unbaked::display),
                ItemModels.CODEC.fieldOf("fallback").forGetter(Unbaked::fallback)
        ).apply(i, Unbaked::new));

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(display);
            fallback.resolveDependencies(resolver);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel resolved = baker.getModel(display);
            ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, resolved, resolved.getTopTextureSlots());
            return new FacadeItemModel(fallback.bake(context, transformation), properties, transformation);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
