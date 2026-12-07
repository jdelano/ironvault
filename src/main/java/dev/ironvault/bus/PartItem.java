package dev.ironvault.bus;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Item form of a cable bus part. Use it on a cable, or sneak-use it on the face of a chest or machine. */
public class PartItem extends Item {
    private static final Map<PartType, PartItem> BY_TYPE = new EnumMap<>(PartType.class);

    private final PartType type;

    public PartItem(Properties properties, PartType type) {
        super(properties);
        this.type = type;
        BY_TYPE.put(type, this);
    }

    public PartType type() {
        return type;
    }

    public static Item itemFor(PartType type) {
        return BY_TYPE.get(type);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        BusPlacement.Target target = BusPlacement.find(context, CableBusBlockEntity::canAddPart);
        if (target == null) return InteractionResult.FAIL;
        target.bus().addPart(target.side(), type);
        context.getLevel().playSound(null, target.bus().getBlockPos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
