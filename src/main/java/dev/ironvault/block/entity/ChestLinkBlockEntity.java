package dev.ironvault.block.entity;

import dev.ironvault.block.FacingNetworkBlock;
import dev.ironvault.network.HandlerStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageProvider;
import dev.ironvault.setup.ModBlockEntities;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class ChestLinkBlockEntity extends FacingInventoryBlockEntity implements StorageProvider, PowerConsumer {
    public ChestLinkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHEST_LINK.get(), pos, state);
    }

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (getTargetHandler() != null) consumer.accept(new HandlerStorage(this::getTargetHandler, 0));
    }

    @Override
    public int energyUpkeep() {
        return 1;
    }

    public BlockPos getTargetPos() {
        return worldPosition.relative(getBlockState().getValue(FacingNetworkBlock.FACING));
    }
}
