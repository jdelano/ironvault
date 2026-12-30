package dev.ironvault.bus;

import dev.ironvault.network.HandlerStorage;
import dev.ironvault.network.ItemStorage;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The simplest storage part: adds the inventory it faces to the network, no settings. */
public class ChestLinkPart extends Part {
    public ChestLinkPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.CHEST_LINK;
    }

    @Override
    protected void targetChanged() {
        storagesChanged();
    }

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (target() != null) consumer.accept(new HandlerStorage(this::target, 0));
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) {
            player.sendOverlayMessage(target() != null
                    ? Component.translatable("message.ironvault.linked_to", level().getBlockState(targetPos()).getBlock().getName()).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("message.ironvault.facing_nothing").withStyle(ChatFormatting.YELLOW));
        }
        return true;
    }
}
