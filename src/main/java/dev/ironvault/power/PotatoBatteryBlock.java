package dev.ironvault.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A potato with a copper and an iron nugget stuck in it: a trickle of FE that never runs out. Place it on or beside
 * a Power Cell, or on a cable on the network.
 */
public class PotatoBatteryBlock extends BaseEntityBlock implements Generator {
    public static final MapCodec<PotatoBatteryBlock> CODEC = simpleCodec(PotatoBatteryBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 4, 13, 6, 12),   // the potato
            Block.box(5, 6, 7, 7, 10, 9),    // copper electrode
            Block.box(9, 6, 7, 11, 10, 9));  // iron electrode

    public PotatoBatteryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** Like a Solar Panel, it sits low: a cable under it meets it, one beside it draws no arm (power still flows). */
    @Override
    public boolean cableReaches(Direction side) {
        return side == Direction.DOWN;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PotatoBatteryBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PotatoBatteryBlockEntity battery) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.potato_battery.generating", battery.output())
                    .withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof PotatoBatteryBlockEntity battery) battery.serverTick();
        });
    }
}
