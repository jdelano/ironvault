package dev.ironvault;

import com.mojang.logging.LogUtils;
import dev.ironvault.gametest.IronvaultGameTests;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.packet.ModPayloads;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModCreativeTab;
import dev.ironvault.setup.ModItems;
import dev.ironvault.setup.ModMenus;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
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
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModCreativeTab.TABS.register(modBus);
        IronvaultGameTests.TEST_FUNCTIONS.register(modBus);

        modBus.addListener(ModPayloads::register);
        modBus.addListener(IronvaultGameTests::registerTests);

        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> NetworkManager.clearAll());
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
