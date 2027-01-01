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
 * A pocket terminal of any kind: Terminal, Crafting, Pattern Encoding, Pattern Access, Crafting Status or Universal.
 * Sneak-use it on any network block to bind it, then use it anywhere in range. Range Upgrades extend the range; a
 * Dimensional Upgrade removes the limit entirely. Sneak-use it anywhere else to see its card slots.
 */
public class WirelessTerminalItem extends Item {
    /** Extra range each Range Upgrade in the terminal itself adds on top of the antenna's range. */
    public static final int RANGE_PER_UPGRADE = 64;
    /** Card slots: range cards and expansion cards (Magnet, Restock, Pick Block, Universal). */
    public static final int SLOTS = 6;

    private final TerminalKind kind;

    public WirelessTerminalItem(Properties properties, TerminalKind kind) {
        super(properties);
        this.kind = kind;
    }

    /** Which terminal this is in your pocket. */
    public TerminalKind kind() {
        return kind;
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
        TerminalSlot slot = TerminalSlot.inventory(slotOf(player, hand));
        if (player.isSecondaryUseActive()) {
            openCards(serverPlayer, slot);
            return InteractionResult.SUCCESS;
        }
        return open(serverPlayer, slot) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** Opens the terminal's card slots on their own, over the player's inventory (sneak-use in the air). */
    public void openCards(ServerPlayer player, TerminalSlot slot) {
        ItemStack stack = slot.stack(player);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new dev.ironvault.menu.WirelessCardsMenu(id, inv, slot, this),
                Component.translatable("gui.ironvault.wireless_cards")), buf -> buf.writeVarInt(slot.inventorySlot()));
    }

    /** Opens the terminal's Auto-stock list (from the button under its cards). */
    public static void openAutoStock(ServerPlayer player, TerminalSlot slot) {
        if (!(slot.stack(player).getItem() instanceof WirelessTerminalItem item)) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new dev.ironvault.menu.AutoStockMenu(id, inv, slot, item),
                Component.translatable("gui.ironvault.auto_stock")), buf -> buf.writeVarInt(slot.inventorySlot()));
    }

    /** The inventory slot of what the player holds in that hand. */
    public static int slotOf(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
    }

    /**
     * Opens the terminal in {@code slot} (held or not, or in a Curios slot, as the Open Wireless Terminal key does), or
     * tells the player why it can't. Returns whether it opened.
     */
    public boolean open(ServerPlayer player, TerminalSlot slot) {
        ItemStack stack = slot.stack(player);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.unlinked").withStyle(ChatFormatting.YELLOW));
            return false;
        }
        Host host = new Host(player, link, slot, this);
        StorageNetwork network = host.getNetwork();
        if (network == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_network").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!host.hasAntenna(network)) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_antenna").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!dev.ironvault.security.NetworkAccess.canUseTerminals(player, network)) {
            player.sendOverlayMessage(dev.ironvault.security.NetworkAccess.lockedMessage(player.level().getServer(),
                    dev.ironvault.security.NetworkAccess.lockOwners(network)));
            return false;
        }
        if (!host.inRange(ItemUpgradeContainer.read(stack))) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.out_of_range").withStyle(ChatFormatting.RED));
            return false;
        }
        // Patterns and jobs (the Universal Terminal's other tabs, and the terminals for them) are for the network's admins
        boolean admin = dev.ironvault.security.NetworkAccess.canUse(player, network);
        if (!kind.forUsers() && kind != TerminalKind.UNIVERSAL) {
            if (!admin) {
                player.sendOverlayMessage(dev.ironvault.security.NetworkAccess.lockedMessage(player.level().getServer(),
                        dev.ironvault.security.NetworkAccess.lockOwners(network)));
                return false;
            }
            TerminalHost own = host(player, slot);
            if (own != null) own.openFor(player);
            return own != null;
        }
        TerminalHost universal = admin ? universalHost(player, slot) : null;
        if (universal != null) {
            universal.openFor(player);
        } else {
            openPlain(player, host);
        }
        return true;
    }

    /**
     * The terminal the Open Wireless Terminal key opens: the first linked one in the main hand, the off hand, the
     * hotbar, the rest of the inventory, then a Curios slot; failing that, the first unlinked one (so the key can say
     * it isn't linked). Null if there is none.
     */
    public static @Nullable TerminalSlot findTerminal(Player player) {
        Inventory inv = player.getInventory();
        int[] order = new int[2 + Inventory.INVENTORY_SIZE];
        order[0] = inv.getSelectedSlot();
        order[1] = Inventory.SLOT_OFFHAND;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) order[2 + i] = i;
        TerminalSlot unlinked = null;
        for (int slot : order) {
            ItemStack stack = inv.getItem(slot);
            if (!(stack.getItem() instanceof WirelessTerminalItem)) continue;
            if (stack.has(ModComponents.WIRELESS_LINK.get())) return TerminalSlot.inventory(slot);
            if (unlinked == null) unlinked = TerminalSlot.inventory(slot);
        }
        if (dev.ironvault.compat.curios.CuriosTerminals.loaded()) {
            TerminalSlot curio = dev.ironvault.compat.curios.CuriosTerminals.find(player,
                    s -> s.getItem() instanceof WirelessTerminalItem && s.has(ModComponents.WIRELESS_LINK.get()));
            if (curio != null) return curio;
            if (unlinked == null) unlinked = dev.ironvault.compat.curios.CuriosTerminals.find(player, s -> s.getItem() instanceof WirelessTerminalItem);
        }
        return unlinked;
    }

    /** The Universal Terminal a linked wireless terminal with a Universal Card opens as, or null. */
    public static @Nullable TerminalHost universalHost(ServerPlayer player, InteractionHand hand) {
        return universalHost(player, TerminalSlot.inventory(slotOf(player, hand)));
    }

    /**
     * The terminal screen a linked wireless terminal opens other than the plain grid: the Pattern Encoding, Pattern
     * Access or Crafting Status screen, or a Universal Terminal's tabs (a Wireless Universal Terminal, or another with a
     * Universal Card). Null for a plain Terminal or Crafting Terminal, or an unlinked one. (Whether the player may open
     * it is checked by {@link #open}.)
     */
    public static @Nullable TerminalHost host(ServerPlayer player, TerminalSlot slot) {
        ItemStack stack = slot.stack(player);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (!(stack.getItem() instanceof WirelessTerminalItem item) || link == null) return null;
        if (!item.kind.forUsers() && item.kind != TerminalKind.UNIVERSAL) return new KindHost(player, link, slot, item, item.kind);
        return universalHost(player, slot);
    }

    /**
     * The same for a terminal anywhere in the inventory, or in a Curios slot: a Wireless Universal Terminal, or another
     * wireless terminal with a Universal Card.
     */
    public static @Nullable TerminalHost universalHost(ServerPlayer player, TerminalSlot slot) {
        ItemStack stack = slot.stack(player);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (!(stack.getItem() instanceof WirelessTerminalItem item) || link == null) return null;
        if (item.kind != TerminalKind.UNIVERSAL && !hasUniversalCard(stack)) return null;
        return new KindHost(player, link, slot, item, TerminalKind.UNIVERSAL);
    }

    private static boolean hasUniversalCard(ItemStack stack) {
        return UpgradeItem.count(ItemUpgradeContainer.read(stack), UpgradeItem.Type.UNIVERSAL) > 0;
    }

    /**
     * Opens the terminal's own grid screen with its card slots: a Terminal, or a Crafting Terminal (for a Wireless
     * Crafting Terminal, and for a Wireless Universal Terminal in the hands of a player who may only use the network).
     */
    private void openPlain(ServerPlayer player, Host host) {
        ItemUpgradeContainer upgrades = new ItemUpgradeContainer(player, host.slot);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> kind != TerminalKind.BASIC
                ? new CraftingTerminalMenu(id, inv, host, upgrades)
                : new GridMenu(id, inv, host, upgrades), host.stack().getHoverName()), buf -> {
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

    /** Keeps the wireless menu open only while the terminal stays in its slot and the player is in range. */
    private static class Host implements GridHost {
        final ServerPlayer player;
        final GlobalPos link;
        /** Where the terminal is: an inventory slot or a Curios slot. */
        final TerminalSlot slot;
        final WirelessTerminalItem item;

        Host(ServerPlayer player, GlobalPos link, TerminalSlot slot, WirelessTerminalItem item) {
            this.player = player;
            this.link = link;
            this.slot = slot;
            this.item = item;
        }

        ItemStack stack() {
            return slot.stack(player);
        }

        boolean hasAntenna(StorageNetwork network) {
            for (net.minecraft.world.level.block.entity.BlockEntity be : network.blockEntities()) {
                if (be instanceof dev.ironvault.block.entity.AntennaBlockEntity) return true;
            }
            return false;
        }

        boolean inRange(Container upgrades) {
            StorageNetwork network = getNetwork();
            return network != null && canReach(player, network, upgrades) && dev.ironvault.security.NetworkAccess.canUseTerminals(player, network);
        }

        @Override
        public @Nullable StorageNetwork getNetwork() {
            ServerLevel level = player.level().getServer().getLevel(link.dimension());
            return level == null ? null : NetworkManager.get(level, link.pos());
        }

        @Override
        public int terminalSlot() {
            return slot.inventorySlot();
        }

        @Override
        public boolean isStillValid(Player p) {
            ItemStack held = slot.stack(p);
            return held.getItem() == item && inRange(ItemUpgradeContainer.read(held));
        }
    }

    /**
     * A wireless terminal that opens a terminal screen other than the plain grid: the Universal Terminal's tabs (a
     * Wireless Universal Terminal, or another with a Universal Card), or the Pattern Encoding, Pattern Access or
     * Crafting Status screen. Its tab and its pattern encoder (grid and pattern slots) are kept on the item. The card
     * slots show in the Universal Terminal's Crafting tab and in the Pattern Encoding screen.
     */
    private static final class KindHost extends Host implements TerminalHost {
        private final PatternEncoder encoder = new PatternEncoder(this::saveEncoder);
        private final TerminalKind kind;

        KindHost(ServerPlayer player, GlobalPos link, TerminalSlot slot, WirelessTerminalItem item, TerminalKind kind) {
            super(player, link, slot, item);
            this.kind = kind;
            CustomData data = stack().get(ModComponents.ENCODER.get());
            if (data != null) {
                encoder.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), data.copyTag()));
            }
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
            return kind;
        }

        @Override
        public @Nullable PatternEncoder encoder() {
            return encoder;
        }

        @Override
        public TerminalKind tab() {
            if (kind != TerminalKind.UNIVERSAL) return kind;
            TerminalKind tab = stack().getOrDefault(ModComponents.TERMINAL_TAB.get(), TerminalKind.CRAFTING);
            return TerminalKind.TABS.contains(tab) ? tab : TerminalKind.CRAFTING;
        }

        @Override
        public void setTab(TerminalKind tab) {
            ItemStack held = stack();
            if (kind == TerminalKind.UNIVERSAL && held.getItem() == item) held.set(ModComponents.TERMINAL_TAB.get(), tab);
        }

        @Override
        public Component getDisplayName() {
            return stack().getHoverName();
        }

        @Override
        public AbstractContainerMenu createShownMenu(int id, Inventory inventory, List<PatternHolder> holders) {
            if (kind == TerminalKind.PATTERN) {
                return new dev.ironvault.menu.PatternTerminalMenu(id, inventory, this, encoder, new ItemUpgradeContainer(player, slot));
            }
            if (kind != TerminalKind.UNIVERSAL || shownKind() != TerminalKind.CRAFTING) {
                return TerminalHost.super.createShownMenu(id, inventory, holders);
            }
            CraftingTerminalMenu menu = new CraftingTerminalMenu(id, inventory, this, new ItemUpgradeContainer(player, slot));
            menu.setUniversalTab(TerminalKind.CRAFTING);
            return menu;
        }

        @Override
        public void openFor(ServerPlayer p) {
            // Taking the Universal Card out in the Crafting tab makes the next tab click open the plain terminal
            if (kind == TerminalKind.UNIVERSAL && item.kind != TerminalKind.UNIVERSAL && !hasUniversalCard(stack())) {
                item.openPlain(p, this);
                return;
            }
            TerminalKind shown = shownKind();
            TerminalKind tab = shownTab();
            List<PatternHolder> holders = shown == TerminalKind.ACCESS ? PatternHolder.collect(getNetwork()) : List.of();
            // Titled as the Universal Terminal's tabs are ("Pattern Encoding"): the items' own names don't fit the title bar
            Component title = Component.translatable("gui.ironvault.tab." + shown.getSerializedName());
            p.openMenu(new SimpleMenuProvider((id, inventory, pl) -> createShownMenu(id, inventory, holders), title), buf -> {
                // The Universal Terminal's tabs all leave room for the card slots (its Crafting tab has them), and the
                // Pattern Encoding screen has them; Pattern Access and Crafting Status take cards by sneak-use instead
                buf.writeBoolean(kind == TerminalKind.UNIVERSAL || kind == TerminalKind.PATTERN);
                TerminalKind.writeTab(buf, tab);
                if (shown == TerminalKind.ACCESS) PatternHolder.write(buf, holders);
            });
        }
    }
}
