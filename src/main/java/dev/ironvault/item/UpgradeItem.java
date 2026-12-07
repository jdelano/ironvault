package dev.ironvault.item;

import dev.ironvault.block.QuickInsertTarget;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An upgrade card. Wireless terminals and Antennas take Range and Dimensional cards; Wireless Hubs take Range and Link
 * cards; Importers/Exporters take Speed and Stack cards.
 */
public class UpgradeItem extends Item {
    public enum Type {
        RANGE, DIMENSIONAL, SPEED, STACK, LINK;

        public boolean forWireless() {
            return this == RANGE || this == DIMENSIONAL;
        }

        /** Wireless Hubs take Range Upgrades (further reach) and Link Upgrades (more clients). */
        public boolean forHub() {
            return this == RANGE || this == LINK;
        }
    }

    public static final int SLOTS = 4;

    private final Type type;

    public UpgradeItem(Properties properties, Type type) {
        super(properties);
        this.type = type;
    }

    public Type type() {
        return type;
    }

    public static boolean is(ItemStack stack, Type type) {
        return stack.getItem() instanceof UpgradeItem u && u.type == type;
    }

    /** Sneak-use on a device that takes this card (or on an Importer/Exporter on a cable) to install it. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        InteractionResult result = QuickInsertTarget.use(context);
        return result != null ? result : InteractionResult.PASS;
    }

    public static int count(Container upgrades, Type type) {
        int n = 0;
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            if (is(upgrades.getItem(i), type)) n += upgrades.getItem(i).getCount();
        }
        return n;
    }
}
