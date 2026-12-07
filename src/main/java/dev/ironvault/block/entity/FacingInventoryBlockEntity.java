package dev.ironvault.block.entity;

import dev.ironvault.block.FacingNetworkBlock;
import dev.ironvault.network.NetworkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** A block entity that works with the item handler of the block it faces. */
public abstract class FacingInventoryBlockEntity extends BlockEntity {
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache;
    private @Nullable Direction cachedFacing;

    protected FacingInventoryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public @Nullable ResourceHandler<ItemResource> getTargetHandler() {
        if (!(level instanceof ServerLevel serverLevel) || isRemoved()) return null;
        Direction facing = getBlockState().getValue(FacingNetworkBlock.FACING);
        BlockPos target = worldPosition.relative(facing);
        // Never treat another network block as storage, so networks can't loop into themselves.
        if (serverLevel.getBlockState(target).getBlock() instanceof NetworkBlock) return null;
        if (cache == null || cachedFacing != facing) {
            cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, serverLevel, target, facing.getOpposite());
            cachedFacing = facing;
        }
        return cache.getCapability();
    }
}
