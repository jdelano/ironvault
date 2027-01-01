package dev.ironvault.item;

import dev.ironvault.menu.ItemUpgradeContainer;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * What a wireless terminal's expansion cards do while the terminal is anywhere in the player's inventory:
 * <ul>
 *   <li>Magnet Card: pulls dropped items within {@link #MAGNET_RANGE} blocks into the inventory or the network.</li>
 *   <li>Restock Card: keeps stackable hotbar stacks full from the network.</li>
 *   <li>Pick Block Card: pick block takes the block from the network when it isn't in the inventory.</li>
 * </ul>
 * The Universal Card is handled by {@link WirelessTerminalItem} when the terminal opens.
 */
public final class WirelessCards {
    public static final int MAGNET_OFF = 0;
    public static final int MAGNET_INVENTORY = 1;
    public static final int MAGNET_NETWORK = 2;
    public static final int MAGNET_MODES = 3;
    public static final double MAGNET_RANGE = 8;
    private static final int MAGNET_INTERVAL = 5;
    private static final int RESTOCK_INTERVAL = 10;
    private static final int CHARGE_INTERVAL = 10;
    /** Game tests only: an FE handler for items that have none (no vanilla item stores FE). */
    public static java.util.function.@Nullable Function<ItemStack, net.neoforged.neoforge.transfer.energy.@Nullable EnergyHandler> testItemEnergy;

    private WirelessCards() {
    }

    /** A terminal's Magnet Card mode; a new card starts pulling into the inventory. */
    public static int magnetMode(ItemStack terminal) {
        int mode = terminal.getOrDefault(ModComponents.MAGNET_MODE.get(), MAGNET_INVENTORY);
        return mode >= 0 && mode < MAGNET_MODES ? mode : MAGNET_INVENTORY;
    }

    public static boolean hasCard(ItemStack terminal, UpgradeItem.Type type) {
        return terminal.getItem() instanceof WirelessTerminalItem
                && UpgradeItem.count(ItemUpgradeContainer.read(terminal), type) > 0;
    }

    /** The first wireless terminal with a card in the player's inventory (hotbar, main inventory, offhand), or in a Curios slot. */
    public static ItemStack find(Player player, UpgradeItem.Type type) {
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.getNonEquipmentItems()) {
            if (hasCard(stack, type)) return stack;
        }
        ItemStack offhand = player.getOffhandItem();
        if (hasCard(offhand, type)) return offhand;
        if (dev.ironvault.compat.curios.CuriosTerminals.loaded()) {
            TerminalSlot curio = dev.ironvault.compat.curios.CuriosTerminals.find(player, s -> hasCard(s, type));
            if (curio != null) return curio.stack(player);
        }
        return ItemStack.EMPTY;
    }

    /** The powered network a terminal is linked to, if the player is in range of one of its antennas. */
    public static @Nullable StorageNetwork network(ServerPlayer player, ItemStack terminal) {
        GlobalPos link = terminal.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) return null;
        ServerLevel level = player.level().getServer().getLevel(link.dimension());
        if (level == null || !level.isLoaded(link.pos())) return null;
        StorageNetwork network = NetworkManager.get(level, link.pos());
        if (network == null || !network.isPowered()) return null;
        SimpleContainer upgrades = ItemUpgradeContainer.read(terminal);
        return WirelessTerminalItem.canReach(player, network, upgrades) && dev.ironvault.security.NetworkAccess.canUseTerminals(player, network) ? network : null;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()) return;
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            cards(player);
        } finally {
            dev.ironvault.TickProfiler.end("wireless terminal cards (per player)", profile);
        }
    }

    private static void cards(ServerPlayer player) {
        long time = player.level().getGameTime();
        if (time % MAGNET_INTERVAL == 0) {
            ItemStack terminal = find(player, UpgradeItem.Type.MAGNET);
            if (!terminal.isEmpty()) magnet(player, terminal);
        }
        if (time % CHARGE_INTERVAL == 5) {
            ItemStack terminal = find(player, UpgradeItem.Type.CHARGING);
            if (!terminal.isEmpty()) charge(player, terminal);
        }
        if (time % RESTOCK_INTERVAL == 0 && !player.hasInfiniteMaterials() && player.containerMenu == player.inventoryMenu) {
            ItemStack terminal = find(player, UpgradeItem.Type.RESTOCK);
            if (!terminal.isEmpty()) restock(player, terminal);
        }
    }

    /** Pulls nearby items: into the inventory, or (network mode, when in range) straight into storage. */
    public static void magnet(ServerPlayer player, ItemStack terminal) {
        int mode = magnetMode(terminal);
        if (mode == MAGNET_OFF) return;
        StorageNetwork network = mode == MAGNET_NETWORK ? network(player, terminal) : null;
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(MAGNET_RANGE),
                e -> e.isAlive() && !e.hasPickUpDelay() && (e.getTarget() == null || e.getTarget().equals(player.getUUID()))
                        && !e.getPersistentData().contains("PreventRemoteMovement"))) {
            if (network != null) {
                ItemStack stack = item.getItem();
                int count = stack.getCount();
                ItemStack rest = network.insertStack(stack);
                if (rest.getCount() < count) {
                    player.take(item, count - rest.getCount());
                    if (rest.isEmpty()) item.discard();
                    else item.setItem(rest);
                }
                if (!rest.isEmpty()) item.playerTouch(player);
            } else {
                item.playerTouch(player);
            }
        }
    }

    /**
     * Charges everything in the player's inventory that stores FE (armor, hotbar, main inventory, offhand) from the
     * network's FE disks, as fast as each item takes it, while the player is in range.
     */
    public static void charge(ServerPlayer player, ItemStack terminal) {
        StorageNetwork network = null;
        dev.ironvault.storage.EnergyPool pool = null;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || stack == terminal) continue;
            net.neoforged.neoforge.transfer.energy.EnergyHandler item = net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerSlot(player, i)
                    .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
            if (item == null && testItemEnergy != null) item = testItemEnergy.apply(stack);
            if (item == null || item.getAmountAsLong() >= item.getCapacityAsLong()) continue;
            if (pool == null) {
                network = network(player, terminal);
                if (network == null) return;
                pool = network.energyDisks();
            }
            long available = pool.getAmountAsLong();
            if (available <= 0) return;
            net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil.move(pool, item, (int) Math.min(Integer.MAX_VALUE, available), null);
        }
    }

    /** Tops up stackable hotbar stacks from the network. */
    public static void restock(ServerPlayer player, ItemStack terminal) {
        StorageNetwork network = null;
        boolean changed = false;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || stack == terminal || !stack.isStackable()) continue;
            int missing = stack.getMaxStackSize() - stack.getCount();
            if (missing <= 0) continue;
            if (network == null) {
                network = network(player, terminal);
                if (network == null) return;
            }
            long got = network.extract(ItemResource.of(stack), missing, false);
            if (got > 0) {
                stack.grow((int) got);
                changed = true;
            }
        }
        if (changed) player.inventoryMenu.broadcastChanges();
    }

    /**
     * Pick block with a Pick Block Card: when the block's item isn't in the inventory, a stack of it comes out of
     * the network into the hotbar. Survival only (creative pick block already makes items).
     */
    public static void pickFromNetwork(ServerPlayer player, BlockPos pos) {
        if (player.hasInfiniteMaterials() || !player.isWithinBlockInteractionRange(pos, 1.0)) return;
        ServerLevel level = player.level();
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        ItemStack wanted = state.getCloneItemStack(pos, level, false, player);
        Inventory inventory = player.getInventory();
        if (wanted.isEmpty() || inventory.findSlotMatchingItem(wanted) != -1) return;
        ItemStack terminal = find(player, UpgradeItem.Type.PICK_BLOCK);
        if (terminal.isEmpty()) return;
        StorageNetwork network = network(player, terminal);
        if (network == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.out_of_range").withStyle(ChatFormatting.RED));
            return;
        }
        if (inventory.getFreeSlot() == -1) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.pick_block.full").withStyle(ChatFormatting.YELLOW));
            return;
        }
        ItemStack got = network.extractStack(ItemResource.of(wanted), wanted.getMaxStackSize());
        if (got.isEmpty()) return;
        inventory.addAndPickItem(got);
        player.connection.send(new ClientboundSetHeldSlotPacket(inventory.getSelectedSlot()));
        player.inventoryMenu.broadcastChanges();
    }
}
