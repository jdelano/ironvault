package dev.ironvault.power;

import com.mojang.serialization.MapCodec;
import dev.ironvault.Config;
import dev.ironvault.block.NetworkEntityBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import org.jspecify.annotations.Nullable;

/** Network block that stores energy. Right-click it to see the network's power status. */
public class PowerCellBlock extends NetworkEntityBlock {
    public static final MapCodec<PowerCellBlock> CODEC = simpleCodec(PowerCellBlock::new);

    /** Battery gauge shown on the sides: 0 = empty, 4 = full. */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty CHARGE =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("charge", 0, 4);

    public PowerCellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerCellBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof PowerCellBlockEntity cell) cell.serverTick();
        });
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            StorageNetwork network = NetworkManager.get(level, pos);
            if (network == null) return InteractionResult.SUCCESS;
            if (!Config.requirePower()) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.power.disabled").withStyle(ChatFormatting.GREEN));
                return InteractionResult.SUCCESS;
            }
            if (network.hasCreativePower()) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.power.creative", network.upkeep())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                return InteractionResult.SUCCESS;
            }
            boolean powered = network.isPowered();
            player.sendOverlayMessage(Component.translatable("message.ironvault.power.status",
                    String.format("%,d", network.storedEnergy()), String.format("%,d", network.energyCapacity()), network.upkeep())
                    .withStyle(powered ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PowerCellBlockEntity cell
                ? EnergyHandlerUtil.getRedstoneSignalFromEnergyHandler(cell.getEnergyHandler()) : 0;
    }
}
