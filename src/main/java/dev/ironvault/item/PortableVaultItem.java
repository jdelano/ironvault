package dev.ironvault.item;

import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.PortableVaultMenu;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.network.StorageProvider;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskFilter;
import dev.ironvault.storage.DiskKind;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.DiskStorage;
import dev.ironvault.storage.FluidDiskSavedData;
import dev.ironvault.storage.FluidDiskStorage;
import dev.ironvault.storage.ResourceInventory;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A Portable Vault: a Vault Chest to carry. It holds one disk (items, fluids or chemicals), kept on the item; using it
 * opens a terminal over that disk anywhere, with no network and no power. The disk goes in and out through the slot in
 * the window's side panel, as in a Vault Chest.
 */
public class PortableVaultItem extends Item {
    public PortableVaultItem(Properties properties) {
        super(properties);
    }

    /** The disk in a Portable Vault (a copy), or an empty stack. */
    public static ItemStack disk(ItemStack vault) {
        NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
        vault.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        return items.get(0);
    }

    public static void setDisk(ItemStack vault, ItemStack disk) {
        vault.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(disk.copy())));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        open(serverPlayer, WirelessTerminalItem.slotOf(player, hand));
        return InteractionResult.SUCCESS;
    }

    /** Opens the terminal of the Portable Vault in inventory slot {@code slot}. */
    public void open(ServerPlayer player, int slot) {
        ItemStack vault = player.getInventory().getItem(slot);
        if (vault.getItem() != this) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> createMenu(id, player, slot), vault.getHoverName()), buf -> { });
    }

    /** The terminal window over the vault in inventory slot {@code slot}, its disk in the side slot. */
    public PortableVaultMenu createMenu(int id, ServerPlayer player, int slot) {
        Host host = new Host(player, slot, this);
        return new PortableVaultMenu(id, player.getInventory(), host, host.disk, host::close);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        ItemStack disk = disk(stack);
        if (!(disk.getItem() instanceof StorageDiskItem item)) {
            builder.accept(Component.translatable("tooltip.ironvault.portable_vault.empty").withStyle(ChatFormatting.YELLOW));
            return;
        }
        builder.accept(Component.translatable("tooltip.ironvault.portable_vault.disk", disk.getHoverName()).withStyle(ChatFormatting.GRAY));
        item.usageLines(disk, builder);
    }

    /**
     * What the window works on while it's open: the vault's disk, in a network of its own. The disk is written back onto
     * the item whenever it changes (in or out, or given its id), and its usage when the window closes.
     */
    private static final class Host implements GridHost, StorageProvider {
        private final ServerPlayer player;
        private final int slot;
        private final PortableVaultItem item;
        private final StorageNetwork network;
        final SimpleContainer disk = new SimpleContainer(1) {
            @Override
            public boolean canPlaceItem(int index, ItemStack stack) {
                return stack.getItem() instanceof StorageDiskItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                save();
                network.storagesChanged();
            }
        };

        Host(ServerPlayer player, int slot, PortableVaultItem item) {
            this.player = player;
            this.slot = slot;
            this.item = item;
            this.network = StorageNetwork.portable((ServerLevel) player.level(), this);
            disk.getItems().set(0, disk(vault()));
        }

        private ItemStack vault() {
            return player.getInventory().getItem(slot);
        }

        private void save() {
            ItemStack vault = vault();
            if (vault.getItem() == item) setDisk(vault, disk.getItem(0));
        }

        /** The window closed: the disk's usage goes on it, for its tooltip, and the network stops following it. */
        void close() {
            ItemStack stack = disk.getItem(0);
            UUID id = stack.get(ModComponents.DISK_ID.get());
            if (stack.getItem() instanceof StorageDiskItem disk && id != null) {
                ResourceInventory<?> inv = disk.kind().files(player.level().getServer()).getOrCreate(id);
                stack.set(ModComponents.DISK_USAGE.get(), new ModComponents.DiskUsage(inv.total(), inv.types()));
                save();
            }
            network.release();
        }

        private @Nullable StorageDiskItem diskOf(DiskKind kind) {
            return disk.getItem(0).getItem() instanceof StorageDiskItem d && d.kind() == kind ? d : null;
        }

        private UUID ensureId() {
            ItemStack stack = disk.getItem(0);
            UUID id = stack.get(ModComponents.DISK_ID.get());
            if (id == null) {
                id = UUID.randomUUID();
                stack.set(ModComponents.DISK_ID.get(), id);
                save();
            }
            return id;
        }

        @Override
        public void provideStorages(Consumer<ItemStorage> consumer) {
            StorageDiskItem d = diskOf(DiskKind.ITEM);
            if (d == null) return;
            DiskStorage storage = new DiskStorage(DiskSavedData.get(player.level().getServer()).getOrCreate(ensureId()), d.tier(), () -> { });
            storage.withDiskFilter(DiskFilter.of(disk.getItem(0)));
            consumer.accept(storage);
        }

        @Override
        public void provideFluidStorages(Consumer<FluidStorage> consumer) {
            StorageDiskItem d = diskOf(DiskKind.FLUID);
            if (d == null) return;
            FluidDiskStorage storage = new FluidDiskStorage(FluidDiskSavedData.get(player.level().getServer()).getOrCreate(ensureId()), d.tier(),
                    () -> { });
            storage.withDiskFilter(DiskFilter.of(disk.getItem(0)));
            consumer.accept(storage);
        }

        @Override
        public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
            StorageDiskItem d = diskOf(DiskKind.CHEMICAL);
            if (d == null) return;
            var storage = new dev.ironvault.storage.ChemicalDiskStorage(dev.ironvault.storage.ChemicalDiskSavedData.get(player.level().getServer())
                    .getOrCreate(ensureId()), d.tier(), () -> { });
            storage.withDiskFilter(DiskFilter.of(disk.getItem(0)));
            consumer.accept(storage);
        }

        @Override
        public StorageNetwork getNetwork() {
            return network;
        }

        @Override
        public int terminalSlot() {
            return slot;
        }

        @Override
        public boolean isStillValid(Player p) {
            return vault().getItem() == item;
        }
    }
}
