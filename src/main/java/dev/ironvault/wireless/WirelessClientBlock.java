package dev.ironvault.wireless;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.NetworkEntityBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Sits on a remote network and joins it to the Wireless Hub it was linked to. Use it to see the link's
 * state; sneak-use it with an empty hand to unlink it.
 */
public class WirelessClientBlock extends NetworkEntityBlock {
    public static final MapCodec<WirelessClientBlock> CODEC = simpleCodec(WirelessClientBlock::new);

    public WirelessClientBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WirelessClientBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof WirelessClientBlockEntity client) client.serverTick();
        });
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WirelessClientBlockEntity client) {
            client.register();
            if (placer instanceof Player player && client.hub() != null) player.sendOverlayMessage(client.describe());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WirelessClientBlockEntity client) {
            if (player.isSecondaryUseActive() && client.hub() != null) {
                client.setHub(null);
                player.sendOverlayMessage(Component.translatable("message.ironvault.wireless_client.unlinked").withStyle(ChatFormatting.YELLOW));
            } else {
                player.sendOverlayMessage(client.describe());
            }
        }
        return InteractionResult.SUCCESS;
    }
}
