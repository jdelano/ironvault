package dev.ironvault.menu;

import dev.ironvault.network.StorageNetwork;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Whatever a grid screen is opened from: a Terminal block or a Wireless Terminal. */
public interface GridHost {
    @Nullable StorageNetwork getNetwork();

    boolean isStillValid(Player player);

    /** The hand holding the wireless terminal this was opened from, or null for blocks and parts. */
    default @Nullable InteractionHand heldIn() {
        return null;
    }
}
