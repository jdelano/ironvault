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
    private static final Map<PartType, Item> BY_TYPE = new EnumMap<>(PartType.class);

    private final PartType type;

    public PartItem(Properties properties, PartType type) {
        super(properties);
        this.type = type;
        BY_TYPE.put(type, this);
    }

    public PartType type() {
        return type;
    }

    /**
     * A Ferrite Bead clicked onto one of a cable's arms goes at that arm's end, between the cable and what it reaches (the
     * face there is hidden by the block it joins), or null when the click wasn't on a free arm.
     */
    private static BusPlacement.@org.jspecify.annotations.Nullable Target armTarget(UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CableBusBlockEntity bus) || !bus.hasCore()) return null;
        net.minecraft.world.phys.Vec3 hit = context.getClickLocation().subtract(net.minecraft.world.phys.Vec3.atLowerCornerWithOffset(context.getClickedPos(), 0, 0, 0)).scale(16);
        double eps = 0.01;
        net.minecraft.core.Direction arm = null;
        if (hit.x < 5 - eps) arm = net.minecraft.core.Direction.WEST;
        else if (hit.x > 11 + eps) arm = net.minecraft.core.Direction.EAST;
        else if (hit.y < 5 - eps) arm = net.minecraft.core.Direction.DOWN;
        else if (hit.y > 11 + eps) arm = net.minecraft.core.Direction.UP;
        else if (hit.z < 5 - eps) arm = net.minecraft.core.Direction.NORTH;
        else if (hit.z > 11 + eps) arm = net.minecraft.core.Direction.SOUTH;
        if (arm == null || !CableBusBlock.isConnected(bus.getBlockState(), arm) || !bus.canAddPart(arm)) return null;
        return new BusPlacement.Target(bus, arm);
    }

    public static Item itemFor(PartType type) {
        return BY_TYPE.get(type);
    }

    /** Records the item a part drops when it is removed (for parts whose item is not a PartItem, such as terminals). */
    static void register(PartType type, Item item) {
        BY_TYPE.put(type, item);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        BusPlacement.Target target = type == PartType.FERRITE_BEAD ? armTarget(context) : null;
        if (target == null) target = BusPlacement.find(context, CableBusBlockEntity::canAddPart);
        if (target == null) return InteractionResult.FAIL;
        Part placed = target.bus().addPart(target.side(), type);
        if (placed != null) placed.applyItem(context.getItemInHand());
        context.getLevel().playSound(null, target.bus().getBlockPos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
