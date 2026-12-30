package dev.ironvault.wireless;

import com.mojang.serialization.MapCodec;
import dev.ironvault.block.NetworkEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Sits on the main network; Wireless Clients link to it to join that network from elsewhere. */
public class WirelessHubBlock extends NetworkEntityBlock {
    public static final MapCodec<WirelessHubBlock> CODEC = simpleCodec(WirelessHubBlock::new);

    public WirelessHubBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WirelessHubBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return dev.ironvault.TickProfiler.wrap((lvl, pos, st, be) -> {
            if (be instanceof WirelessHubBlockEntity hub) hub.serverTick();
        });
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WirelessHubBlockEntity hub) {
            var entries = WirelessHubMenu.entries(hub);
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new WirelessHubMenu(id, inv, hub.getUpgrades(), hub, hub.globalPos(),
                    hub.isAdvanced(), hub.chunkLoader().count(), entries), hub.getDisplayName()), buf -> WirelessHubMenu.write(buf, hub, entries));
        }
        return InteractionResult.SUCCESS;
    }
}
