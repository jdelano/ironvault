package dev.ironvault.client;

import dev.ironvault.Ironvault;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternItem;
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
        dev.ironvault.packet.UploadChoicesPayload.clientHandler = UploadTargetScreen::open;
        NeoForge.EVENT_BUS.addListener(BlockHighlight::onExtract);
        dev.ironvault.packet.NetworkViewPayload.clientHandler = NetworkOverlay::accept;
        NeoForge.EVENT_BUS.addListener(NetworkOverlay::onExtract);
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) dev.ironvault.compat.mekanism.MekanismChemicalsClient.install();
        // "Config" button in the Mods list: theme, terminal size, JEI sync.
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modBus.addListener(IronvaultClient::registerScreens);
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(dev.ironvault.setup.ModBlockEntities.CABLE_BUS.get(), MonitorRenderer::new));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) ->
                e.registerModel(Ironvault.id("cable_bus"), CableBusModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) ->
                e.registerModel(Ironvault.id("disk_drive"), DiskDriveModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterItemModelsEvent e) ->
                e.register(Ironvault.id("facade"), FacadeItemModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterItemModelsEvent e) ->
                e.register(Ironvault.id("encoded_pattern"), EncodedPatternItemModel.Unbaked.MAP_CODEC));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent e) ->
                e.register(PatternTooltip.Data.class, PatternTooltip::new));
        NeoForge.EVENT_BUS.addListener(IronvaultClient::onTooltip);
        NeoForge.EVENT_BUS.addListener(IronvaultClient::onGatherTooltip);
        NeoForge.EVENT_BUS.addListener(IronvaultClient::onPickBlock);
        modBus.addListener(IronvaultClient::registerKeys);
        NeoForge.EVENT_BUS.addListener(IronvaultClient::onClientTick);
    }

    private static final net.minecraft.client.KeyMapping.Category KEY_CATEGORY = new net.minecraft.client.KeyMapping.Category(Ironvault.id("keys"));
    /** Opens a Wireless Terminal from anywhere in the inventory. Unbound until the player picks a key. */
    public static final net.minecraft.client.KeyMapping OPEN_TERMINAL = new net.minecraft.client.KeyMapping("key.ironvault.open_terminal",
            net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, com.mojang.blaze3d.platform.InputConstants.UNKNOWN, KEY_CATEGORY);

    private static void registerKeys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY_CATEGORY);
        event.register(OPEN_TERMINAL);
    }

    /** Tasks run on coming client ticks until each says it's done (true), or gives up after a second. */
    private static final java.util.List<Object[]> LATER = new java.util.ArrayList<>();

    /** Runs {@code task} on the next client tick, and again each tick until it returns true (for at most 20 ticks). */
    public static void soon(java.util.function.BooleanSupplier task) {
        LATER.add(new Object[]{task, 20});
    }

    private static void runLater() {
        for (var it = LATER.iterator(); it.hasNext(); ) {
            Object[] entry = it.next();
            int left = (int) entry[1] - 1;
            entry[1] = left;
            if (((java.util.function.BooleanSupplier) entry[0]).getAsBoolean() || left <= 0) it.remove();
        }
    }

    private static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!LATER.isEmpty()) runLater();
        while (OPEN_TERMINAL.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(dev.ironvault.packet.OpenTerminalPayload.INSTANCE);
            }
        }
    }

    /**
     * Pick block in survival with a Pick Block Card: when the block's item isn't in the inventory, ask the server to
     * take it from the network. Vanilla pick block still runs and selects the stack once it arrives.
     */
    private static void onPickBlock(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isPickBlock() || mc.player == null || mc.level == null || mc.player.hasInfiniteMaterials()) return;
        if (!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        if (dev.ironvault.item.WirelessCards.find(mc.player, dev.ironvault.item.UpgradeItem.Type.PICK_BLOCK).isEmpty()) return;
        var pos = hit.getBlockPos();
        var state = mc.level.getBlockState(pos);
        if (state.isAir()) return;
        net.minecraft.world.item.ItemStack wanted = state.getCloneItemStack(pos, mc.level, false, mc.player);
        if (wanted.isEmpty() || mc.player.getInventory().findSlotMatchingItem(wanted) != -1) return;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new dev.ironvault.packet.PickFromNetworkPayload(pos));
    }

    /** Holding Shift over an encoded pattern adds a picture of it: inputs, an arrow, outputs. */
    private static void onGatherTooltip(net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents event) {
        if (!Minecraft.getInstance().hasShiftDown()) return;
        PatternData data = PatternItem.data(event.getItemStack());
        if (data != null) event.getTooltipElements().add(com.mojang.datafixers.util.Either.right(new PatternTooltip.Data(data)));
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TERMINAL.get(), (GridMenu m, Inventory inv, Component title) -> new GridScreen<>(m, inv, title));
        event.register(ModMenus.CRAFTING_TERMINAL.get(), CraftingTerminalScreen::new);
        event.register(ModMenus.PATTERN_EDITOR.get(), PatternEditorScreen::new);
        event.register(ModMenus.PATTERN_TERMINAL.get(), PatternTerminalScreen::new);
        event.register(ModMenus.PATTERN_PROVIDER.get(), PatternProviderScreen::new);
        event.register(ModMenus.DISK_DRIVE.get(), DiskDriveScreen::new);
        event.register(ModMenus.TRANSFER.get(), TransferScreen::new);
        event.register(ModMenus.COAL_GENERATOR.get(), CoalGeneratorScreen::new);
        event.register(ModMenus.STORAGE_BUS.get(), StorageBusScreen::new);
        event.register(ModMenus.LEVEL_EMITTER.get(), LevelEmitterScreen::new);
        event.register(ModMenus.WORLD_PART.get(), WorldPartScreen::new);
        event.register(ModMenus.ANTENNA.get(), AntennaScreen::new);
        event.register(ModMenus.WIRELESS_CARDS.get(), WirelessCardsScreen::new);
        event.register(ModMenus.AUTO_STOCK.get(), AutoStockScreen::new);
        event.register(ModMenus.WIRELESS_HUB.get(), WirelessHubScreen::new);
        event.register(ModMenus.AUTOCRAFTER.get(), AutocrafterScreen::new);
        event.register(ModMenus.JOB_REQUESTER.get(), JobRequesterScreen::new);
        event.register(ModMenus.INTERFACE.get(), InterfaceScreen::new);
        event.register(ModMenus.NETWORK_LOCK.get(), NetworkLockScreen::new);
        event.register(ModMenus.DISK_WORKBENCH.get(), DiskWorkbenchScreen::new);
        event.register(ModMenus.CRAFTING_STATUS.get(), CraftingStatusScreen::new);
        event.register(ModMenus.PATTERN_ACCESS.get(), PatternAccessScreen::new);
        event.register(ModMenus.VAULT_CHEST.get(), (dev.ironvault.menu.VaultChestMenu m, Inventory inv, Component title) -> new GridScreen<>(m, inv, title));
        event.register(ModMenus.PORTABLE_VAULT.get(), (dev.ironvault.menu.PortableVaultMenu m, Inventory inv, Component title) -> new GridScreen<>(m, inv, title));
    }

    /**
     * Every Ironvault item explains itself: hold Shift for a short how-to.
     * Lines come from lang keys {@code tooltip.ironvault.<item>.0}, {@code .1}, ...
     */
    private static void onTooltip(ItemTooltipEvent event) {
        Identifier id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!Ironvault.MODID.equals(id.getNamespace())) return;
        if (!Minecraft.getInstance().hasShiftDown() && PatternItem.data(event.getItemStack()) != null) {
            event.getToolTip().add(Component.translatable("tooltip.ironvault.pattern_picture").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (event.getItemStack().has(dev.ironvault.setup.ModComponents.DEVICE_SETTINGS.get())) {
            event.getToolTip().add(1, Component.translatable("tooltip.ironvault.device_settings").withStyle(ChatFormatting.GRAY));
        }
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
