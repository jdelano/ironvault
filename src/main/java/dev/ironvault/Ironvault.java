package dev.ironvault;

import com.mojang.logging.LogUtils;
import dev.ironvault.gametest.IronvaultGameTests;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.packet.ModPayloads;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModCapabilities;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModCreativeTab;
import dev.ironvault.setup.ModItems;
import dev.ironvault.setup.ModMenus;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * Ironvault: channel-free item storage and retrieval built from early-game materials.
 */
@Mod(Ironvault.MODID)
public class Ironvault {
    public static final String MODID = "ironvault";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Ironvault(IEventBus modBus, ModContainer container) {
        // Mekanism chemicals: tanks, pipes and names come from Mekanism when it's there (first, so everything after sees it)
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) dev.ironvault.compat.mekanism.MekanismChemicals.install();
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.RECIPE_SERIALIZERS.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        dev.ironvault.security.NetworkAccess.ATTACHMENTS.register(modBus);
        ModCreativeTab.TABS.register(modBus);
        IronvaultGameTests.TEST_FUNCTIONS.register(modBus);

        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modBus.addListener(ModPayloads::register);
        modBus.addListener(ModCapabilities::register);
        if (dev.ironvault.storage.Chemicals.available()) modBus.addListener(dev.ironvault.compat.mekanism.MekanismChemicals::registerCapabilities);
        modBus.addListener(dev.ironvault.wireless.WirelessChunkLoader::register);
        modBus.addListener(IronvaultGameTests::registerTests);

        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> NetworkManager.clearAll());
        NeoForge.EVENT_BUS.addListener(dev.ironvault.item.WirelessCards::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.NetworkAccess::onLogin);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.NetworkAccess::onRightClick);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.compat.ForeignCells::onRightClick);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.NetworkAccess::onBreak);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.NetworkAccess::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.NetworkAccess::onPlace);
        NeoForge.EVENT_BUS.addListener(dev.ironvault.security.TrustCommands::register);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
