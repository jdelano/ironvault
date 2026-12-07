package dev.ironvault.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

/**
 * The Disk Drive: its casing plus, for each occupied bay, a disk in that disk's colours and a
 * fill light (green, amber or red), chosen from the block entity's render state.
 */
public class DiskDriveModel implements DynamicBlockStateModel {
    private final BlockStateModel base;
    /** Disk kind ("iron", "gold_fluid"...) to one model per bay. */
    private final Map<String, List<BlockStateModel>> disks;
    /** Light colour to one model per bay. */
    private final Map<String, List<BlockStateModel>> lights;

    public DiskDriveModel(BlockStateModel base, Map<String, List<BlockStateModel>> disks, Map<String, List<BlockStateModel>> lights) {
        this.base = base;
        this.disks = disks;
        this.lights = lights;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        base.collectParts(level, pos, state, random, out);
        DiskDriveBlockEntity.RenderState rs = level.getModelData(pos).get(DiskDriveBlockEntity.RENDER_STATE);
        if (rs == null) return;
        for (int slot = 0; slot < rs.disks().length; slot++) {
            add(disks, rs.disks()[slot], slot, level, pos, state, random, out);
            add(lights, rs.lights()[slot], slot, level, pos, state, random, out);
        }
    }

    private static void add(Map<String, List<BlockStateModel>> models, String key, int slot, BlockAndTintGetter level, BlockPos pos,
                            BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        if (key == null) return;
        List<BlockStateModel> bySlot = models.get(key);
        if (bySlot != null && slot < bySlot.size()) bySlot.get(slot).collectParts(level, pos, state, random, out);
    }

    @Override
    public Material.Baked particleMaterial() {
        return base.particleMaterial();
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags() {
        return base.materialFlags();
    }

    /** JSON: {"type": "ironvault:disk_drive", "base": ..., "disks": {kind: [8 bays]}, "lights": {colour: [8 bays]}} */
    public record Unbaked(BlockStateModel.Unbaked base, Map<String, List<BlockStateModel.Unbaked>> disks,
                          Map<String, List<BlockStateModel.Unbaked>> lights) implements CustomUnbakedBlockStateModel {
        private static final Codec<Map<String, List<BlockStateModel.Unbaked>>> BY_KEY =
                Codec.unboundedMap(Codec.STRING, BlockStateModel.Unbaked.CODEC.listOf());
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("base").forGetter(Unbaked::base),
                BY_KEY.fieldOf("disks").forGetter(Unbaked::disks),
                BY_KEY.fieldOf("lights").forGetter(Unbaked::lights)
        ).apply(i, Unbaked::new));

        private static Map<String, List<BlockStateModel>> bake(Map<String, List<BlockStateModel.Unbaked>> source, ModelBaker baker) {
            Map<String, List<BlockStateModel>> out = new HashMap<>();
            source.forEach((key, bays) -> out.put(key, bays.stream().map(m -> m.bake(baker)).toList()));
            return out;
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new DiskDriveModel(base.bake(baker), bake(disks, baker), bake(lights, baker));
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            base.resolveDependencies(resolver);
            disks.values().forEach(bays -> bays.forEach(m -> m.resolveDependencies(resolver)));
            lights.values().forEach(bays -> bays.forEach(m -> m.resolveDependencies(resolver)));
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
