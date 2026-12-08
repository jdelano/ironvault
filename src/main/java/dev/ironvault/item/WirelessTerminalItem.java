package dev.ironvault.item;

import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.ItemUpgradeContainer;
import dev.ironvault.menu.PatternHolder;
import dev.ironvault.menu.TerminalHost;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModComponents;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A pocket Terminal (or Crafting Terminal). Sneak-use it on any network block to bind it, then use it
 * anywhere in range. Range Upgrades extend the range; a Dimensional Upgrade removes the limit entirely.
 */
public class WirelessTerminalItem extends Item {
    /** Extra range each Range Upgrade in the terminal itself adds on top of the antenna's range. */
    public static final int RANGE_PER_UPGRADE = 64;
    /** Card slots: range cards and expansion cards (Magnet, Restock, Pick Block, Universal). */
    public static final int SLOTS = 6;

    private final boolean crafting;

    public WirelessTerminalItem(Properties properties, boolean crafting) {
        super(properties);
        this.crafting = crafting;
    }

    public boolean isCrafting() {
        return crafting;
    }

    /** Bonus range from the terminal's own cards, or -1 for unlimited. */
    public static int bonusRange(Container upgrades) {
        if (UpgradeItem.count(upgrades, UpgradeItem.Type.DIMENSIONAL) > 0) return -1;
        return RANGE_PER_UPGRADE * UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE);
    }

    /** Whether a player is in range of any Wireless Antenna on the network (antenna range plus the terminal's bonus). */
    public static boolean canReach(Player player, StorageNetwork network, Container upgrades) {
        int bonus = bonusRange(upgrades);
        for (net.minecraft.world.level.block.entity.BlockEntity be : network.blockEntities()) {
            if (!(be instanceof dev.ironvault.block.entity.AntennaBlockEntity antenna)) continue;
            int range = antenna.range();
            if (range < 0 || bonus < 0) return true;
            double r = range + bonus;
            boolean sameDimension = player.level() == antenna.getLevel();
            if (sameDimension && player.distanceToSqr(antenna.getBlockPos().getCenter()) <= r * r) return true;
        }
        return false;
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
        StorageNetwork network = host.getNetwork();
        if (network == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_network").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (!host.hasAntenna(network)) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_antenna").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (!dev.ironvault.security.NetworkAccess.canUse(serverPlayer, network)) {
            player.sendOverlayMessage(dev.ironvault.security.NetworkAccess.lockedMessage(serverPlayer.level().getServer(),
                    dev.ironvault.security.NetworkAccess.lockOwners(network)));
            return InteractionResult.FAIL;
        }
        if (!host.inRange(ItemUpgradeContainer.read(stack))) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.out_of_range").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        TerminalHost universal = universalHost(serverPlayer, hand);
        if (universal != null) {
            universal.openFor(serverPlayer);
        } else {
            openPlain(serverPlayer, host);
        }
        return InteractionResult.SUCCESS;
    }

    /** The Universal Terminal a linked wireless terminal with a Universal Card opens as, or null. */
    public static @Nullable TerminalHost universalHost(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (!(stack.getItem() instanceof WirelessTerminalItem item) || link == null
                || UpgradeItem.count(ItemUpgradeContainer.read(stack), UpgradeItem.Type.UNIVERSAL) == 0) return null;
        return new UniversalHost(player, link, hand, item);
    }

    /** Opens the terminal's own screen (Terminal or Crafting Terminal) with its card slots. */
    private void openPlain(ServerPlayer player, Host host) {
        ItemUpgradeContainer upgrades = new ItemUpgradeContainer(player, host.hand);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> crafting
                ? new CraftingTerminalMenu(id, inv, host, upgrades)
                : new GridMenu(id, inv, host, upgrades), player.getItemInHand(host.hand).getHoverName()), buf -> {
                    buf.writeBoolean(true);
                    TerminalKind.writeTab(buf, null);
                });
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
        int bonus = bonusRange(ItemUpgradeContainer.read(stack));
        if (bonus != 0) {
            builder.accept((bonus < 0 ? Component.translatable("tooltip.ironvault.wireless.range_unlimited")
                    : Component.translatable("tooltip.ironvault.wireless.range_bonus", bonus)).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Keeps the wireless menu open only while the item is held and the player is in range. */
    private static class Host implements GridHost {
        final ServerPlayer player;
        final GlobalPos link;
        final InteractionHand hand;
        final WirelessTerminalItem item;

        Host(ServerPlayer player, GlobalPos link, InteractionHand hand, WirelessTerminalItem item) {
            this.player = player;
            this.link = link;
            this.hand = hand;
            this.item = item;
        }

        boolean hasAntenna(StorageNetwork network) {
            for (net.minecraft.world.level.block.entity.BlockEntity be : network.blockEntities()) {
                if (be instanceof dev.ironvault.block.entity.AntennaBlockEntity) return true;
            }
            return false;
        }

        boolean inRange(Container upgrades) {
            StorageNetwork network = getNetwork();
            return network != null && canReach(player, network, upgrades) && dev.ironvault.security.NetworkAccess.canUse(player, network);
        }

        @Override
        public @Nullable StorageNetwork getNetwork() {
            ServerLevel level = player.level().getServer().getLevel(link.dimension());
            return level == null ? null : NetworkManager.get(level, link.pos());
        }

        @Override
        public @Nullable InteractionHand heldIn() {
            return hand;
        }

        @Override
        public boolean isStillValid(Player p) {
            ItemStack held = p.getItemInHand(hand);
            return held.getItem() == item && inRange(ItemUpgradeContainer.read(held));
        }
    }

    /**
     * A terminal with a Universal Card: the Universal Terminal's tabs. Its tab and its pattern encoder (grid and
     * pattern slots) are kept on the item. The Crafting tab also shows the card slots.
     */
    private static final class UniversalHost extends Host implements TerminalHost {
        private final PatternEncoder encoder = new PatternEncoder(this::saveEncoder);

        UniversalHost(ServerPlayer player, GlobalPos link, InteractionHand hand, WirelessTerminalItem item) {
            super(player, link, hand, item);
            CustomData data = stack().get(ModComponents.ENCODER.get());
            if (data != null) {
                encoder.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), data.copyTag()));
            }
        }

        private ItemStack stack() {
            return player.getItemInHand(hand);
        }

        private void saveEncoder() {
            ItemStack held = stack();
            if (held.getItem() != item) return;
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
            encoder.save(output);
            held.set(ModComponents.ENCODER.get(), CustomData.of(output.buildResult()));
        }

        @Override
        public TerminalKind kind() {
            return TerminalKind.UNIVERSAL;
        }

        @Override
        public @Nullable PatternEncoder encoder() {
            return encoder;
        }

        @Override
        public TerminalKind tab() {
            TerminalKind tab = stack().getOrDefault(ModComponents.TERMINAL_TAB.get(), TerminalKind.CRAFTING);
            return TerminalKind.TABS.contains(tab) ? tab : TerminalKind.CRAFTING;
        }

        @Override
        public void setTab(TerminalKind tab) {
            ItemStack held = stack();
            if (held.getItem() == item) held.set(ModComponents.TERMINAL_TAB.get(), tab);
        }

        @Override
        public Component getDisplayName() {
            return stack().getHoverName();
        }

        @Override
        public AbstractContainerMenu createShownMenu(int id, Inventory inventory, List<PatternHolder> holders) {
            if (shownKind() != TerminalKind.CRAFTING) return TerminalHost.super.createShownMenu(id, inventory, holders);
            CraftingTerminalMenu menu = new CraftingTerminalMenu(id, inventory, this, new ItemUpgradeContainer(player, hand));
            menu.setUniversalTab(TerminalKind.CRAFTING);
            return menu;
        }

        @Override
        public void openFor(ServerPlayer p) {
            // Taking the card out in the Crafting tab makes the next tab click open the plain terminal
            if (UpgradeItem.count(ItemUpgradeContainer.read(stack()), UpgradeItem.Type.UNIVERSAL) == 0) {
                item.openPlain(p, this);
                return;
            }
            TerminalKind shown = shownKind();
            List<PatternHolder> holders = shown == TerminalKind.ACCESS ? PatternHolder.collect(getNetwork()) : List.of();
            p.openMenu(new SimpleMenuProvider((id, inventory, pl) -> createShownMenu(id, inventory, holders),
                    Component.translatable("gui.ironvault.tab." + shown.getSerializedName())), buf -> {
                        // Wireless: the Crafting tab has the card slots, and every tab leaves room for them
                        buf.writeBoolean(true);
                        TerminalKind.writeTab(buf, shown);
                        if (shown == TerminalKind.ACCESS) PatternHolder.write(buf, holders);
                    });
        }
    }
}
