package dev.ironvault.bus;

import com.mojang.authlib.GameProfile;
import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.security.NetworkAccess;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * A part that works on the world in front of it rather than on an inventory: the Block Breaker, the Block Placer and
 * the Vacuum. They take Speed Upgrades (faster) and a Redstone Card (on with a signal, without one, or once per pulse).
 * The breaker and placer act as a stand-in player with the cable owner's identity, so claim and protection mods treat
 * them as that player.
 */
public abstract class WorldPart extends Part implements MenuProvider, QuickInsertTarget {
    /** Ticks between attempts for 0 to 4 Speed Upgrades. */
    private static final int[] INTERVALS = {16, 8, 4, 2, 1};
    /** Who the stand-in player is when the cable has no recorded owner. */
    private static final UUID ANONYMOUS = UUID.fromString("6f0d8a35-56a2-4c8f-9b4e-0e4f2b6a9d11");
    private static final String FAKE_NAME = "[Iron Vault]";

    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_NETWORK = 1;
    public static final int STATUS_NO_POWER = 2;
    public static final int STATUS_REDSTONE = 3;
    /** Nothing to do: no block in front (breaker), or the space is taken (placer). */
    public static final int STATUS_IDLE = 4;
    public static final int STATUS_NEEDS_TOOL = 5;
    public static final int STATUS_FULL = 6;
    /** Unbreakable, a container, part of a network, or refused by protection. */
    public static final int STATUS_REFUSED = 7;
    public static final int STATUS_NOTHING_LISTED = 8;
    public static final int STATUS_NONE_STORED = 9;
    /** Block Breaker: no tool in its slot. */
    public static final int STATUS_NO_TOOL = 10;
    /** Block Breaker: out of tools, and a job is crafting a new one. */
    public static final int STATUS_CRAFTING_TOOL = 11;
    /** Block Breaker: out of tools, and the network can't craft one now. */
    public static final int STATUS_CANT_CRAFT = 12;

    private final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && acceptsUpgrade(u.type()) && UpgradeItem.roomFor(this, slot, u.type());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            WorldPart.this.setChanged();
        }
    };
    private TransferPart.Redstone redstone = TransferPart.Redstone.IGNORE;
    private boolean wasPowered;
    private int cooldown;
    private boolean started;
    /** What the last attempt found, for the window. */
    private int lastStatus = STATUS_OK;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> redstone.ordinal();
                case 1 -> status();
                default -> extraData(id);
            };
        }


        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return WorldPartMenu.DATA_COUNT;
        }
    };

    protected WorldPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    /** Which cards go in the upgrade slots: Speed and Redstone; the Block Breaker adds the Autocrafting Card. */
    public boolean acceptsUpgrade(UpgradeItem.Type type) {
        return type.forWorld();
    }

    public SimpleContainer getUpgrades() {
        return upgrades;
    }

    protected ContainerData data() {
        return data;
    }

    /** Which window it opens: {@link WorldPartMenu#KIND_PLACER}, {@code KIND_BREAKER} or {@code KIND_VACUUM}. */
    public abstract int menuKind();

    /** What the window shows past the redstone mode and status (ids 2 and up): the Vacuum's range and list mode. */
    protected int extraData(int id) {
        return 0;
    }

    public TransferPart.Redstone redstone() {
        return redstone;
    }

    public void setRedstone(TransferPart.Redstone redstone) {
        this.redstone = redstone;
        setChanged();
    }

    public void cycleRedstone() {
        setRedstone(redstone.next());
    }

    public boolean hasRedstoneCard() {
        return UpgradeItem.count(upgrades, UpgradeItem.Type.REDSTONE) > 0;
    }

    private boolean powered() {
        return level() != null && level().hasNeighborSignal(host.getBlockPos());
    }

    private boolean redstoneAllows() {
        if (!hasRedstoneCard()) return true;
        return switch (redstone) {
            case IGNORE -> true;
            case HIGH -> powered();
            case LOW -> !powered();
            case PULSE -> false;
        };
    }

    public int interval() {
        return INTERVALS[Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED))];
    }

    /** 2 FE/t, plus 1 FE/t per Speed Upgrade. */
    @Override
    public int energyUpkeep() {
        return 2 + UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED);
    }

    public int status() {
        if (level() == null || level().isClientSide()) return STATUS_OK;
        StorageNetwork network = network();
        if (network == null) return STATUS_NO_NETWORK;
        if (!network.isPowered()) return STATUS_NO_POWER;
        if (hasRedstoneCard() && redstone != TransferPart.Redstone.PULSE && !redstoneAllows()) return STATUS_REDSTONE;
        return lastStatus;
    }

    /** The text for a status, shared by the window and Jade. */
    public static String statusKey(int status, int menuKind, boolean pulse) {
        boolean vacuum = menuKind == WorldPartMenu.KIND_VACUUM;
        String kind = "gui.ironvault." + switch (menuKind) {
            case WorldPartMenu.KIND_BREAKER -> "block_breaker.";
            case WorldPartMenu.KIND_VACUUM -> "vacuum.";
            default -> "block_placer.";
        };
        return switch (status) {
            case STATUS_NO_NETWORK -> "gui.ironvault.status.no_network";
            case STATUS_NO_POWER -> "gui.ironvault.status.no_power";
            case STATUS_REDSTONE -> "gui.ironvault.status.redstone";
            case STATUS_IDLE -> pulse ? "gui.ironvault.status.pulse" : kind + "idle";
            case STATUS_NEEDS_TOOL -> "gui.ironvault.block_breaker.needs_tool";
            case STATUS_NO_TOOL -> "gui.ironvault.block_breaker.no_tool";
            case STATUS_CRAFTING_TOOL -> "gui.ironvault.block_breaker.crafting_tool";
            case STATUS_CANT_CRAFT -> "gui.ironvault.block_breaker.cant_craft";
            case STATUS_FULL -> vacuum ? kind + "full" : "gui.ironvault.block_breaker.full";
            case STATUS_REFUSED -> kind + "refused";
            case STATUS_NOTHING_LISTED -> "gui.ironvault.block_placer.nothing_listed";
            case STATUS_NONE_STORED -> "gui.ironvault.block_placer.none_stored";
            default -> pulse ? "gui.ironvault.status.pulse" : kind + "working";
        };
    }

    /** Whether a status is a problem to fix (shown in the alert colour) rather than normal waiting. */
    public static boolean isAlert(int status) {
        return status != STATUS_OK && status != STATUS_IDLE && status != STATUS_REDSTONE && status != STATUS_CRAFTING_TOOL;
    }

    public String statusKey() {
        return statusKey(status(), menuKind(), hasRedstoneCard() && redstone == TransferPart.Redstone.PULSE);
    }

    @Override
    public void serverTick() {
        boolean pulse = false;
        if (hasRedstoneCard() && redstone == TransferPart.Redstone.PULSE) {
            boolean powered = powered();
            pulse = powered && !wasPowered;
            wasPowered = powered;
        }
        if (!started) {
            started = true;
            cooldown = firstCountdown(interval());
        }
        if (--cooldown > 0 && !pulse) return;
        cooldown = interval();
        if (!(level() instanceof ServerLevel level)) return;
        StorageNetwork network = network();
        if (network == null || !network.isPowered()) return;
        if (!pulse && !redstoneAllows()) return;
        lastStatus = work(network, level);
    }

    /** One attempt; returns what it found (a STATUS_ value). */
    public abstract int work(StorageNetwork network, ServerLevel level);

    /**
     * The stand-in player: the cable owner's identity, standing at the cable and looking out through this side,
     * holding {@code held} in its main hand.
     */
    protected FakePlayer standIn(ServerLevel level, ItemStack held) {
        UUID owner = NetworkAccess.owner(host);
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(owner != null ? owner : ANONYMOUS, FAKE_NAME));
        Vec3 at = host.getBlockPos().getCenter();
        float yRot = side.getAxis().isHorizontal() ? side.toYRot() : 0f;
        float xRot = side == Direction.UP ? -90f : side == Direction.DOWN ? 90f : 0f;
        player.snapTo(at.x, at.y - player.getEyeHeight(), at.z, yRot, xRot);
        player.setYHeadRot(yRot);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            if (!upgrades.getItem(i).isEmpty()) list.add(upgrades.getItem(i).copy());
        }
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        output.putString("redstone", redstone.name());
    }

    @Override
    public void load(ValueInput input) {
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        try {
            redstone = TransferPart.Redstone.valueOf(input.getStringOr("redstone", "IGNORE"));
        } catch (IllegalArgumentException e) {
            redstone = TransferPart.Redstone.IGNORE;
        }
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> buf.writeVarInt(menuKind()));
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("item.ironvault." + type().id());
    }

    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return QuickInsertTarget.insertOne(upgrades, stack);
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }
}
