package dev.ironvault.client;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.setup.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = Ironvault.MODID, dist = Dist.CLIENT)
public class IronvaultClient {
    public IronvaultClient(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // "Config" button in the Mods list: theme, terminal size, JEI sync.
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modBus.addListener(IronvaultClient::registerScreens);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) ->
                e.registerModel(Ironvault.id("cable_bus"), CableBusModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) ->
                e.registerModel(Ironvault.id("disk_drive"), DiskDriveModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterItemModelsEvent e) ->
                e.register(Ironvault.id("facade"), FacadeItemModel.Unbaked.MAP_CODEC));
        NeoForge.EVENT_BUS.addListener(IronvaultClient::onTooltip);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TERMINAL.get(), (GridMenu m, Inventory inv, Component title) -> new GridScreen<>(m, inv, title));
        event.register(ModMenus.CRAFTING_TERMINAL.get(), CraftingTerminalScreen::new);
        event.register(ModMenus.PATTERN_TERMINAL.get(), PatternTerminalScreen::new);
        event.register(ModMenus.PATTERN_PROVIDER.get(), PatternProviderScreen::new);
        event.register(ModMenus.DISK_DRIVE.get(), DiskDriveScreen::new);
        event.register(ModMenus.TRANSFER.get(), TransferScreen::new);
        event.register(ModMenus.COAL_GENERATOR.get(), CoalGeneratorScreen::new);
        event.register(ModMenus.STORAGE_BUS.get(), StorageBusScreen::new);
        event.register(ModMenus.ANTENNA.get(), AntennaScreen::new);
        event.register(ModMenus.WIRELESS_HUB.get(), WirelessHubScreen::new);
        event.register(ModMenus.AUTOCRAFTER.get(), AutocrafterScreen::new);
        event.register(ModMenus.CRAFTING_STATUS.get(), CraftingStatusScreen::new);
        event.register(ModMenus.PATTERN_ACCESS.get(), PatternAccessScreen::new);
        event.register(ModMenus.VAULT_CHEST.get(), (dev.ironvault.menu.VaultChestMenu m, Inventory inv, Component title) -> new GridScreen<>(m, inv, title));
    }

    /**
     * Every Ironvault item explains itself: hold Shift for a short how-to.
     * Lines come from lang keys {@code tooltip.ironvault.<item>.0}, {@code .1}, ...
     */
    private static void onTooltip(ItemTooltipEvent event) {
        Identifier id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!Ironvault.MODID.equals(id.getNamespace())) return;
        String base = "tooltip.ironvault." + id.getPath() + ".";
        if (!I18n.exists(base + "0")) return;
        List<Component> tooltip = event.getToolTip();
        if (Minecraft.getInstance().hasShiftDown()) {
            for (int i = 0; I18n.exists(base + i); i++) {
                tooltip.add(Component.translatable(base + i).withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.ironvault.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
