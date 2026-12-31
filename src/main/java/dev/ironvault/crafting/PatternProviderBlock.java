package dev.ironvault.crafting;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.NetworkEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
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

/** Holds processing patterns and feeds their inputs to the machines next to it. */
public class PatternProviderBlock extends NetworkEntityBlock {
    public static final MapCodec<PatternProviderBlock> CODEC = simpleCodec(PatternProviderBlock::new);

    public PatternProviderBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** In creative, breaking one that holds something still drops it with its contents, as a shulker box does. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof PatternProviderBlockEntity be && be.hasContents()) {
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(state.getBlock());
            stack.applyComponents(be.collectComponents());
            net.minecraft.world.entity.item.ItemEntity entity = new net.minecraft.world.entity.item.ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PatternProviderBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PatternProviderBlockEntity be) {
            player.openMenu(be, buf -> buf.writeVarInt(be.logic().patterns().getContainerSize()));
        }
        return InteractionResult.SUCCESS;
    }

    // Redstone: with its pulse option on, a provider pulses the machine it has just fed (weak power, that side only).

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** {@code direction} points from the block asking toward this one, so the side facing it is the opposite one. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PatternProviderBlockEntity be ? be.logic().signal(direction.getOpposite()) : 0;
    }

    /** Redstone dust doesn't connect to it: the pulse is for the machine it feeds. */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return false;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof PatternProviderBlockEntity provider) provider.serverTick();
        });
    }
}
