package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.menu.GridMenu;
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
            () -> IMenuTypeExtension.create((id, inv, buf) -> new GridMenu(id, inv, null)));
    public static final Supplier<MenuType<CraftingTerminalMenu>> CRAFTING_TERMINAL = MENUS.register("crafting_terminal",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new CraftingTerminalMenu(id, inv, null)));
    public static final Supplier<MenuType<DiskDriveMenu>> DISK_DRIVE = MENUS.register("disk_drive",
            () -> IMenuTypeExtension.create((id, inv, buf) -> DiskDriveMenu.client(id, inv)));
    public static final Supplier<MenuType<TransferMenu>> TRANSFER = MENUS.register("transfer",
            () -> IMenuTypeExtension.create(TransferMenu::client));

    public static final Supplier<MenuType<CoalGeneratorMenu>> COAL_GENERATOR = MENUS.register("coal_generator",
            () -> IMenuTypeExtension.create((id, inv, buf) -> CoalGeneratorMenu.client(id, inv)));

    private ModMenus() {
    }
}
