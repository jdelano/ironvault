package dev.ironvault.bus;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Places cable, or adds a cable core to a bus that only holds parts. */
public class CableItem extends BlockItem {
    public CableItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        CableBusBlockEntity bus = null;
        if (level.getBlockEntity(clicked) instanceof CableBusBlockEntity b && !b.hasCore()) bus = b;
        else if (level.getBlockEntity(clicked.relative(context.getClickedFace())) instanceof CableBusBlockEntity b && !b.hasCore()) bus = b;
        if (bus == null) return super.useOn(context);
        if (!level.isClientSide()) {
            bus.setCore(true);
            level.playSound(null, bus.getBlockPos(), SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 1f, 1f);
            if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
