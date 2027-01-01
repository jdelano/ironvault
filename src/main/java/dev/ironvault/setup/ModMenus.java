package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.StorageBusMenu;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.power.CoalGeneratorMenu;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Ironvault.MODID);

    public static final Supplier<MenuType<GridMenu>> TERMINAL = MENUS.register("terminal",
            () -> IMenuTypeExtension.create(GridMenu::client));
    public static final Supplier<MenuType<CraftingTerminalMenu>> CRAFTING_TERMINAL = MENUS.register("crafting_terminal",
            () -> IMenuTypeExtension.create(CraftingTerminalMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.PatternTerminalMenu>> PATTERN_TERMINAL = MENUS.register("pattern_terminal",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.PatternTerminalMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.CraftingStatusMenu>> CRAFTING_STATUS = MENUS.register("crafting_status",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.CraftingStatusMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.PatternAccessMenu>> PATTERN_ACCESS = MENUS.register("pattern_access",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.PatternAccessMenu::client));
    public static final Supplier<MenuType<DiskDriveMenu>> DISK_DRIVE = MENUS.register("disk_drive",
            () -> IMenuTypeExtension.create(DiskDriveMenu::client));
    public static final Supplier<MenuType<TransferMenu>> TRANSFER = MENUS.register("transfer",
            () -> IMenuTypeExtension.create(TransferMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.WorldPartMenu>> WORLD_PART = MENUS.register("world_part",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.WorldPartMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.AutoStockMenu>> AUTO_STOCK = MENUS.register("auto_stock",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.AutoStockMenu::client));

    public static final Supplier<MenuType<dev.ironvault.wireless.WirelessHubMenu>> WIRELESS_HUB = MENUS.register("wireless_hub",
            () -> IMenuTypeExtension.create(dev.ironvault.wireless.WirelessHubMenu::client));

    public static final Supplier<MenuType<CoalGeneratorMenu>> COAL_GENERATOR = MENUS.register("coal_generator",
            () -> IMenuTypeExtension.create((id, inv, buf) -> CoalGeneratorMenu.client(id, inv)));

    public static final Supplier<MenuType<dev.ironvault.menu.LevelEmitterMenu>> LEVEL_EMITTER = MENUS.register("level_emitter",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.LevelEmitterMenu::client));

    public static final Supplier<MenuType<StorageBusMenu>> STORAGE_BUS = MENUS.register("storage_bus",
            () -> IMenuTypeExtension.create((id, inv, buf) -> StorageBusMenu.client(id, inv, buf)));

    public static final Supplier<MenuType<dev.ironvault.menu.VaultChestMenu>> VAULT_CHEST = MENUS.register("vault_chest",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.menu.VaultChestMenu.client(id, inv)));
    public static final Supplier<MenuType<dev.ironvault.menu.PortableVaultMenu>> PORTABLE_VAULT = MENUS.register("portable_vault",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.menu.PortableVaultMenu.client(id, inv)));

    public static final Supplier<MenuType<dev.ironvault.menu.WirelessCardsMenu>> WIRELESS_CARDS = MENUS.register("wireless_cards",
            () -> IMenuTypeExtension.create(dev.ironvault.menu.WirelessCardsMenu::client));
    public static final Supplier<MenuType<dev.ironvault.menu.PatternEditorMenu>> PATTERN_EDITOR = MENUS.register("pattern_editor",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new dev.ironvault.menu.PatternEditorMenu(id, inv)));
    public static final Supplier<MenuType<dev.ironvault.menu.AntennaMenu>> ANTENNA = MENUS.register("wireless_antenna",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.menu.AntennaMenu.client(id, inv)));

    public static final Supplier<MenuType<dev.ironvault.crafting.AutocrafterMenu>> AUTOCRAFTER = MENUS.register("autocrafter",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.crafting.AutocrafterMenu.client(id, inv, buf.readBoolean())));

    public static final Supplier<MenuType<dev.ironvault.crafting.PatternProviderMenu>> PATTERN_PROVIDER = MENUS.register("pattern_provider",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.crafting.PatternProviderMenu.client(id, inv, buf.readVarInt())));

    public static final Supplier<MenuType<dev.ironvault.crafting.JobRequesterMenu>> JOB_REQUESTER = MENUS.register("job_requester",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.crafting.JobRequesterMenu.client(id, inv)));

    public static final Supplier<MenuType<dev.ironvault.iface.InterfaceMenu>> INTERFACE = MENUS.register("interface",
            () -> IMenuTypeExtension.create(dev.ironvault.iface.InterfaceMenu::client));
    public static final Supplier<MenuType<dev.ironvault.security.NetworkLockMenu>> NETWORK_LOCK = MENUS.register("network_lock",
            () -> IMenuTypeExtension.create(dev.ironvault.security.NetworkLockMenu::client));

    public static final Supplier<MenuType<dev.ironvault.workbench.DiskWorkbenchMenu>> DISK_WORKBENCH = MENUS.register("disk_workbench",
            () -> IMenuTypeExtension.create((id, inv, buf) -> dev.ironvault.workbench.DiskWorkbenchMenu.client(id, inv)));

    private ModMenus() {
    }
}
