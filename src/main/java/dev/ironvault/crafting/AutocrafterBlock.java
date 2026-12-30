package dev.ironvault.crafting;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.NetworkEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Holds up to 9 encoded patterns and crafts them on request. More Autocrafters run more jobs at once. */
public class AutocrafterBlock extends NetworkEntityBlock {
    /**
     * Working on its own, an Autocrafter doesn't join the network through an Interface facing it (a block, or a Slim
     * Interface on a cable): its network ends there, and the Interface is where its results go out and power comes in.
     */
    @Override
    public boolean joinsOn(net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.core.Direction side) {
        return !(level.getBlockEntity(pos) instanceof AutocrafterBlockEntity crafter && crafter.isStandalone()
                && AutocrafterBlockEntity.interfaceFacing(level, pos, side) != null);
    }

    public static final MapCodec<AutocrafterBlock> CODEC = simpleCodec(AutocrafterBlock::new);

    public AutocrafterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** Upgrading an Autocrafter to an Advanced one (with an Upgrade Kit) keeps its block entity: patterns, disks, memory and jobs. */
    @Override
    protected boolean shouldChangedStateKeepBlockEntity(BlockState oldState) {
        return oldState.getBlock() instanceof AutocrafterBlock;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutocrafterBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AutocrafterBlockEntity be) player.openMenu(be, buf -> buf.writeBoolean(be.isAdvanced()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof AutocrafterBlockEntity crafter) crafter.serverTick();
        });
    }
}
