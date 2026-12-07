package dev.ironvault.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.bus.BusShapes;
import dev.ironvault.bus.CableBusBlock;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.PartType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws a cable bus from its block entity's state: the cable core and arms, each mounted part,
 * and facades (thin plates cut from the covered block's own model, so they use its real textures).
 */
public class CableBusModel implements DynamicBlockStateModel {
    private final BlockStateModel core;
    private final Map<Direction, BlockStateModel> arms;
    private final Map<Direction, BlockStateModel> shortArms;
    private final Map<String, Map<Direction, BlockStateModel>> parts;
    private final Map<FacadeKey, BlockStateModelPart> facadeCache = new ConcurrentHashMap<>();

    /** A facade's look on one side, with a hole cut for the part on that side (if any). */
    private record FacadeKey(BlockState state, Direction side, @Nullable PartType hole) {
    }

    public CableBusModel(BlockStateModel core, Map<Direction, BlockStateModel> arms, Map<Direction, BlockStateModel> shortArms,
                         Map<String, Map<Direction, BlockStateModel>> parts) {
        this.core = core;
        this.arms = arms;
        this.shortArms = shortArms;
        this.parts = parts;
    }

    private static CableBusBlockEntity.@Nullable RenderState renderState(BlockAndTintGetter level, BlockPos pos) {
        return level.getModelData(pos).get(CableBusBlockEntity.RENDER_STATE);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        CableBusBlockEntity.RenderState rs = renderState(level, pos);
        boolean hasCore = rs == null || rs.core();
        Map<Direction, PartType> mounted = rs == null ? Map.of() : rs.parts();
        Map<Direction, BlockState> facades = rs == null ? Map.of() : rs.facades();
        // A part mounted without a cable still joins whatever network block it touches; draw a junction so the
        // neighbour's cable visibly reaches the part instead of ending in mid-air.
        if (hasCore || joinsNeighbour(state, mounted)) {
            core.collectParts(level, pos, state, random, out);
            for (Direction d : Direction.values()) {
                // A part fills the space the arm would use (drawing both makes their faces flicker);
                // behind a facade the arm stops short of the plate for the same reason.
                if (mounted.containsKey(d) || !CableBusBlock.isConnected(state, d)) continue;
                (facades.containsKey(d) ? shortArms : arms).get(d).collectParts(level, pos, state, random, out);
            }
        }
        mounted.forEach((side, type) -> {
            Map<Direction, BlockStateModel> byDir = parts.get(type.id());
            if (byDir != null && byDir.containsKey(side)) byDir.get(side).collectParts(level, pos, state, random, out);
        });
        if (rs != null) {
            rs.facades().forEach((side, facade) -> out.add(facade(new FacadeKey(facade, side, mounted.get(side)))));
        }
    }

    /** Whether a cable-less bus has a part and touches a network block on a side without a part. */
    private static boolean joinsNeighbour(BlockState state, Map<Direction, PartType> mounted) {
        if (mounted.isEmpty()) return false;
        for (Direction d : Direction.values()) {
            if (!mounted.containsKey(d) && CableBusBlock.isConnected(state, d)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ facades

    private BlockStateModelPart facade(FacadeKey key) {
        return facadeCache.computeIfAbsent(key, k -> buildFacade(k.state(), k.side(), k.hole()));
    }

    /**
     * Cuts a facade plate from the covered block's model. A part on the same side sits in the facade's
     * layer, so its plate is cut out and the facade becomes a frame around it (as AE2 does).
     */
    private BlockStateModelPart buildFacade(BlockState facade, Direction side, @Nullable PartType hole) {
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(facade);
        List<BlockStateModelPart> source = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), source);
        List<float[][]> pieces = frame(BusShapes.facade(side).bounds(), hole == null ? null : hole.plate(side), side.getAxis());
        QuadCollection.Builder builder = new QuadCollection.Builder();
        for (BlockStateModelPart part : source) {
            List<BakedQuad> quads = new ArrayList<>(part.getQuads(null));
            for (Direction d : Direction.values()) quads.addAll(part.getQuads(d));
            for (BakedQuad quad : quads) {
                for (float[][] piece : pieces) {
                    BakedQuad clipped = clip(quad, piece[0], piece[1]);
                    if (clipped == null) continue;
                    if (clipped.direction() == side) builder.addCulledFace(side, clipped);
                    else builder.addUnculledFace(clipped);
                }
            }
        }
        Material.Baked particle = source.isEmpty() ? core.particleMaterial() : source.getFirst().particleMaterial();
        return new SimpleModelWrapper(builder.build(), true, particle);
    }

    /**
     * The facade slab as boxes ({min, max}): the whole slab, or four strips framing the hole when a part's
     * plate is cut out of it. {@code normal} is the facade's facing axis; the hole is cut across the other two.
     */
    static List<float[][]> frame(AABB slab, @Nullable AABB hole, Direction.Axis normal) {
        float[] min = {(float) slab.minX, (float) slab.minY, (float) slab.minZ};
        float[] max = {(float) slab.maxX, (float) slab.maxY, (float) slab.maxZ};
        List<float[][]> out = new ArrayList<>();
        if (hole == null) {
            out.add(new float[][]{min, max});
            return out;
        }
        float[] hMin = {(float) hole.minX, (float) hole.minY, (float) hole.minZ};
        float[] hMax = {(float) hole.maxX, (float) hole.maxY, (float) hole.maxZ};
        int u = normal == Direction.Axis.X ? 1 : 0;
        int v = normal == Direction.Axis.Z ? 1 : 2;
        // Left and right strips span the full height; bottom and top strips fill between them.
        addPiece(out, min, max, u, min[u], hMin[u], v, min[v], max[v]);
        addPiece(out, min, max, u, hMax[u], max[u], v, min[v], max[v]);
        addPiece(out, min, max, u, hMin[u], hMax[u], v, min[v], hMin[v]);
        addPiece(out, min, max, u, hMin[u], hMax[u], v, hMax[v], max[v]);
        return out;
    }

    private static void addPiece(List<float[][]> out, float[] min, float[] max, int u, float u0, float u1, int v, float v0, float v1) {
        if (u1 - u0 < 1e-4f || v1 - v0 < 1e-4f) return;
        float[] pMin = min.clone();
        float[] pMax = max.clone();
        pMin[u] = u0;
        pMax[u] = u1;
        pMin[v] = v0;
        pMax[v] = v1;
        out.add(new float[][]{pMin, pMax});
    }

    /** Clamps a quad into a box, re-mapping its UVs so the texture is cropped rather than squashed. */
    static @Nullable BakedQuad clip(BakedQuad q, float[] min, float[] max) {
        Vector3fc p0 = q.position(0);
        Vector3f a = new Vector3f(q.position(1)).sub(p0);
        Vector3f b = new Vector3f(q.position(3)).sub(p0);
        float aa = a.lengthSquared();
        float bb = b.lengthSquared();
        if (aa < 1e-8f || bb < 1e-8f) return null;
        float u0 = UVPair.unpackU(q.packedUV(0)), v0 = UVPair.unpackV(q.packedUV(0));
        float u1 = UVPair.unpackU(q.packedUV(1)), v1 = UVPair.unpackV(q.packedUV(1));
        float u3 = UVPair.unpackU(q.packedUV(3)), v3 = UVPair.unpackV(q.packedUV(3));
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) {
            Vector3fc src = q.position(i);
            Vector3f c = new Vector3f(
                    Math.clamp(src.x(), min[0], max[0]),
                    Math.clamp(src.y(), min[1], max[1]),
                    Math.clamp(src.z(), min[2], max[2]));
            Vector3f rel = new Vector3f(c).sub(p0);
            float s = rel.dot(a) / aa;
            float t = rel.dot(b) / bb;
            uv[i] = UVPair.pack(u0 + s * (u1 - u0) + t * (u3 - u0), v0 + s * (v1 - v0) + t * (v3 - v0));
            p[i] = c;
        }
        Vector3f e1 = new Vector3f(p[1]).sub(p[0]);
        Vector3f e2 = new Vector3f(p[3]).sub(p[0]);
        if (e1.cross(e2).lengthSquared() < 1e-10f) return null; // clipped away entirely
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], q.direction(), q.materialInfo());
    }

    // ------------------------------------------------------------------ misc

    @Override
    public Material.Baked particleMaterial() {
        return core.particleMaterial();
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags() {
        return core.materialFlags();
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        int flags = core.materialFlags();
        CableBusBlockEntity.RenderState rs = renderState(level, pos);
        if (rs != null) {
            for (Map.Entry<Direction, BlockState> e : rs.facades().entrySet()) {
                flags |= facade(new FacadeKey(e.getValue(), e.getKey(), rs.parts().get(e.getKey()))).materialFlags();
            }
        }
        return flags;
    }

    /** JSON: {"type": "ironvault:cable_bus", "core": ..., "arms": {dir: ...}, "parts": {part: {dir: ...}}} */
    public record Unbaked(BlockStateModel.Unbaked core, Map<Direction, BlockStateModel.Unbaked> arms,
                          Map<Direction, BlockStateModel.Unbaked> shortArms,
                          Map<String, Map<Direction, BlockStateModel.Unbaked>> parts) implements CustomUnbakedBlockStateModel {
        private static final Codec<Map<Direction, BlockStateModel.Unbaked>> BY_DIRECTION =
                Codec.unboundedMap(Direction.CODEC, BlockStateModel.Unbaked.CODEC);
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("core").forGetter(Unbaked::core),
                BY_DIRECTION.fieldOf("arms").forGetter(Unbaked::arms),
                BY_DIRECTION.fieldOf("short_arms").forGetter(Unbaked::shortArms),
                Codec.unboundedMap(Codec.STRING, BY_DIRECTION).fieldOf("parts").forGetter(Unbaked::parts)
        ).apply(i, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            Map<Direction, BlockStateModel> bakedArms = new EnumMap<>(Direction.class);
            arms.forEach((d, m) -> bakedArms.put(d, m.bake(baker)));
            Map<Direction, BlockStateModel> bakedShort = new EnumMap<>(Direction.class);
            shortArms.forEach((d, m) -> bakedShort.put(d, m.bake(baker)));
            Map<String, Map<Direction, BlockStateModel>> bakedParts = new HashMap<>();
            parts.forEach((name, byDir) -> {
                Map<Direction, BlockStateModel> map = new EnumMap<>(Direction.class);
                byDir.forEach((d, m) -> map.put(d, m.bake(baker)));
                bakedParts.put(name, map);
            });
            return new CableBusModel(core.bake(baker), bakedArms, bakedShort, bakedParts);
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            core.resolveDependencies(resolver);
            arms.values().forEach(m -> m.resolveDependencies(resolver));
            shortArms.values().forEach(m -> m.resolveDependencies(resolver));
            parts.values().forEach(byDir -> byDir.values().forEach(m -> m.resolveDependencies(resolver)));
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
