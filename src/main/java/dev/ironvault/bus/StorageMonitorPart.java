package dev.ironvault.bus;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.security.NetworkAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * A Storage Monitor: a screen on a cable showing one item or fluid and how much of it the network holds, kept up to
 * date. Use it with an item to show that item (a bucket shows its fluid); use it empty-handed to clear it; sneak-use it
 * empty-handed to lock it, so it can't be changed by accident.
 *
 * <p>The Conversion Monitor shows the same, and is a quick way in and out of storage for that item: use it with the
 * item to put the stack in (twice quickly: every one you carry), and empty-handed to take a stack out.
 */
public class StorageMonitorPart extends Part {
    /** How often the amount is looked at again, in ticks. */
    private static final int REFRESH_TICKS = 10;
    /** A second use within this many ticks of putting a stack in puts in every one of the item the player carries. */
    private static final int DOUBLE_USE_TICKS = 10;
    /** The amount when there's no running network to ask. */
    public static final long OFFLINE = -1;

    private final boolean conversion;
    /** What it shows: an item, or a fluid marker. */
    private ItemStack watched = ItemStack.EMPTY;
    private boolean locked;
    /** On a floor or ceiling, which way the top of the screen points: away from whoever set it. */
    private Direction facing = Direction.NORTH;
    /** The network's amount as last looked at (what clients draw). */
    private long amount = OFFLINE;
    private int timer;
    /** When it last put a held stack in, for a quick second use to put in the rest. */
    private long lastPutTick = Long.MIN_VALUE / 2;

    public StorageMonitorPart(CableBusBlockEntity host, Direction side, boolean conversion) {
        super(host, side);
        this.conversion = conversion;
    }

    @Override
    public PartType type() {
        return conversion ? PartType.CONVERSION_MONITOR : PartType.STORAGE_MONITOR;
    }

    public boolean conversion() {
        return conversion;
    }

    /** The item or fluid marker shown, or empty. */
    public ItemStack watched() {
        return watched;
    }

    public boolean locked() {
        return locked;
    }

    public Direction facing() {
        return facing;
    }

    public long amount() {
        return amount;
    }

    /** What it shows, as a resource: an item or a fluid (empty for nothing). */
    public Resource resource() {
        if (watched.isEmpty()) return ItemResource.EMPTY;
        FluidResource fluid = GhostFluid.resource(watched);
        return fluid.isEmpty() ? ItemResource.of(watched) : fluid;
    }

    public boolean showsFluid() {
        return resource() instanceof FluidResource;
    }

    public void setWatched(ItemStack stack) {
        watched = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        refresh(true);
        setChanged();
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
        setChanged();
    }

    @Override
    public void serverTick() {
        if (++timer < REFRESH_TICKS) return;
        timer = 0;
        refresh(false);
    }

    /** Looks at the amount again, and sends it to players nearby if it changed (or {@code always}). */
    private void refresh(boolean always) {
        if (level() == null || level().isClientSide()) return;
        Resource resource = resource();
        StorageNetwork network = network();
        long now = resource.isEmpty() || network == null || !network.isPowered() ? OFFLINE : network.countAny(resource);
        if (now == amount && !always) return;
        amount = now;
        host.partDisplayChanged();
    }

    @Override
    public boolean onUse(Player player) {
        if (level() == null || level().isClientSide()) return true;
        StorageNetwork network = network();
        if (!NetworkAccess.canUseTerminals(player, network)) return true;
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() && player.isSecondaryUseActive()) {
            setLocked(!locked);
            player.sendOverlayMessage(Component.translatable(locked ? "message.ironvault.monitor.locked" : "message.ironvault.monitor.unlocked")
                    .withStyle(ChatFormatting.GRAY));
            return true;
        }
        Resource resource = resource();
        if (conversion && network != null && network.isPowered() && resource instanceof ItemResource item && !item.isEmpty()) {
            long now = level().getGameTime();
            boolean again = now - lastPutTick <= DOUBLE_USE_TICKS;
            if (held.isEmpty() || item.matches(held)) {
                if (again) {
                    // A second use straight after putting some in: every one the player carries goes in
                    putAll(player.getInventory(), network, item);
                } else if (held.isEmpty()) {
                    ItemStack taken = network.extractStack(item, item.getMaxStackSize());
                    if (!taken.isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, taken);
                } else {
                    held.shrink((int) network.insert(item, held.getCount(), false));
                    lastPutTick = now;
                }
                refresh(false);
                return true;
            }
        }
        if (locked) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.monitor.is_locked").withStyle(ChatFormatting.GRAY));
            return true;
        }
        if (held.isEmpty()) {
            if (!conversion) setWatched(ItemStack.EMPTY);
            return true;
        }
        ItemStack ghost = GhostFluid.ghostFrom(held, true);
        if (dev.ironvault.crafting.GhostChemical.isChemical(ghost)) ghost = held.copyWithCount(1);
        facing = player.getDirection();
        setWatched(ghost);
        return true;
    }

    /** Puts every one of {@code item} the player carries into the network. */
    private static void putAll(Inventory inventory, StorageNetwork network, ItemResource item) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !item.matches(stack)) continue;
            int put = (int) network.insert(item, stack.getCount(), false);
            if (put <= 0) break;
            stack.shrink(put);
        }
        inventory.setChanged();
    }

    @Override
    public void save(ValueOutput output) {
        if (!watched.isEmpty()) output.store("watched", ItemStack.CODEC, watched);
        if (locked) output.putBoolean("locked", true);
        if (facing != Direction.NORTH) output.putInt("facing", facing.get2DDataValue());
        output.putLong("amount", amount);
    }

    @Override
    public void load(ValueInput input) {
        watched = input.read("watched", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        locked = input.getBooleanOr("locked", false);
        facing = Direction.from2DDataValue(input.getIntOr("facing", Direction.NORTH.get2DDataValue()));
        amount = input.getLongOr("amount", OFFLINE);
    }
}
