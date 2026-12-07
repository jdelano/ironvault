package dev.ironvault.bus;

import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Terminal, Crafting Terminal and Pattern Encoding Terminal items. Used on a cable they mount on the clicked side as a thin
 * screen panel (a cable bus part); anywhere else they place the full block.
 */
public class TerminalItem extends BlockItem {
    private final PartType part;

    public TerminalItem(Block block, Properties properties, PartType part) {
        super(block, properties);
        this.part = part;
        PartItem.register(part, this);
    }

    public PartType part() {
        return part;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Direction side = context.getClickedFace();
        if (level.getBlockEntity(context.getClickedPos()) instanceof CableBusBlockEntity bus && bus.hasCore() && bus.canAddPart(side)) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            bus.addPart(side, part);
            level.playSound(null, bus.getBlockPos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
            if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }
}
