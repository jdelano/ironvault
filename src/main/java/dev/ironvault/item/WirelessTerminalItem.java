package dev.ironvault.item;

import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.ItemUpgradeContainer;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A pocket Terminal (or Crafting Terminal). Sneak-use it on any network block to bind it, then use it
 * anywhere in range. Range Upgrades extend the range; a Dimensional Upgrade removes the limit entirely.
 */
public class WirelessTerminalItem extends Item {
    public static final int BASE_RANGE = 64;
    public static final int RANGE_PER_UPGRADE = 64;

    private final boolean crafting;

    public WirelessTerminalItem(Properties properties, boolean crafting) {
        super(properties);
        this.crafting = crafting;
    }

    public boolean isCrafting() {
        return crafting;
    }

    /** Range in blocks, or -1 for unlimited (any distance, any dimension). */
    public static int range(Container upgrades) {
        if (UpgradeItem.count(upgrades, UpgradeItem.Type.DIMENSIONAL) > 0) return -1;
        return BASE_RANGE + RANGE_PER_UPGRADE * UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof NetworkBlock)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            context.getItemInHand().set(ModComponents.WIRELESS_LINK.get(), GlobalPos.of(level.dimension(), context.getClickedPos().immutable()));
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.linked").withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.unlinked").withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }
        Host host = new Host(serverPlayer, link, hand, this);
        if (!host.inRange(ItemUpgradeContainer.read(stack))) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.out_of_range").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (host.getNetwork() == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_network").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        ItemUpgradeContainer upgrades = new ItemUpgradeContainer(serverPlayer, hand);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> crafting
                ? new CraftingTerminalMenu(id, inv, host, upgrades)
                : new GridMenu(id, inv, host, upgrades), stack.getHoverName()), buf -> buf.writeBoolean(true));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) {
            builder.accept(Component.translatable("tooltip.ironvault.wireless.unlinked").withStyle(ChatFormatting.YELLOW));
        } else {
            builder.accept(Component.translatable("tooltip.ironvault.wireless.linked",
                    link.pos().getX(), link.pos().getY(), link.pos().getZ()).withStyle(ChatFormatting.GRAY));
        }
        int range = range(ItemUpgradeContainer.read(stack));
        builder.accept((range < 0 ? Component.translatable("tooltip.ironvault.wireless.range_unlimited")
                : Component.translatable("tooltip.ironvault.wireless.range", range)).withStyle(ChatFormatting.GRAY));
    }

    /** Keeps the wireless menu open only while the item is held and the player is in range. */
    private record Host(ServerPlayer player, GlobalPos link, InteractionHand hand, WirelessTerminalItem item) implements GridHost {
        boolean inRange(Container upgrades) {
            int range = range(upgrades);
            if (range < 0) return true;
            return player.level().dimension() == link.dimension()
                    && player.distanceToSqr(link.pos().getCenter()) <= (double) range * range;
        }

        @Override
        public @Nullable StorageNetwork getNetwork() {
            ServerLevel level = player.level().getServer().getLevel(link.dimension());
            return level == null ? null : NetworkManager.get(level, link.pos());
        }

        @Override
        public boolean isStillValid(Player p) {
            ItemStack held = p.getItemInHand(hand);
            return held.getItem() == item && inRange(ItemUpgradeContainer.read(held));
        }
    }
}
