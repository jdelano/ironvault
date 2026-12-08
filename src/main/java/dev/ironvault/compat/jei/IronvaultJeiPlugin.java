package dev.ironvault.compat.jei;

import dev.ironvault.Ironvault;
import dev.ironvault.client.GridScreen;
import dev.ironvault.client.TransferScreen;
import dev.ironvault.setup.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.Identifier;

/**
 * Optional JEI support, loaded only when JEI is installed:
 * <ul>
 *     <li>JEI's "+" button fills the Crafting Terminal grid from the network.</li>
 *     <li>JEI's "+" button and drags fill the Pattern Encoding Terminal's grid, from any recipe category.</li>
 *     <li>R/U recipe lookup works on items in a Terminal's grid.</li>
 *     <li>Items can be dragged from JEI into Importer/Exporter filters.</li>
 *     <li>JEI's item list keeps clear of the Terminal's sort buttons.</li>
 * </ul>
 */
@JeiPlugin
public class IronvaultJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Ironvault.id("jei_plugin");
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new CraftingTerminalTransferHandler(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new PatternTransferHandlers.Crafting(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addUniversalRecipeTransferHandler(new PatternTransferHandlers.Processing(registration.getTransferHelper()));
    }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        // The fluid marker only lives in the pattern encoder's grid
        runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                java.util.List.of(new net.minecraft.world.item.ItemStack(ModItems.FLUID_GHOST.get())));
        mezz.jei.api.runtime.IIngredientFilter filter = runtime.getIngredientFilter();
        dev.ironvault.client.SearchSync.setBridge(new dev.ironvault.client.SearchSync.Bridge() {
            @Override
            public String get() {
                return filter.getFilterText();
            }

            @Override
            public void set(String text) {
                filter.setFilterText(text);
            }
        });
    }

    @Override
    public void onRuntimeUnavailable() {
        dev.ironvault.client.SearchSync.setBridge(null);
    }

    @Override
    public void registerRecipeCatalysts(mezz.jei.api.registration.IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModItems.CRAFTING_TERMINAL.get(), ModItems.WIRELESS_CRAFTING_TERMINAL.get(),
                ModItems.PATTERN_TERMINAL.get(), ModItems.UNIVERSAL_TERMINAL.get());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(GridScreen.class, new GridScreenHandler());
        registration.addGhostIngredientHandler(TransferScreen.class, new FilterGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.LevelEmitterScreen.class, new LevelEmitterGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.PatternTerminalScreen.class, new PatternGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.StorageBusScreen.class, new StorageBusGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.JobRequesterScreen.class, new JobRequesterGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.InterfaceScreen.class, new InterfaceGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.DiskDriveScreen.class, new DiskDriveGhostHandler());
        registration.addGhostIngredientHandler(dev.ironvault.client.WorldPartScreen.class, new BlockPlacerGhostHandler());
        registration.addGuiContainerHandler(dev.ironvault.client.WorldPartScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<dev.ironvault.client.WorldPartScreen>() {
                    @Override
                    public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(dev.ironvault.client.WorldPartScreen screen) {
                        return screen.getExtraAreas();
                    }
                });
        registration.addGuiContainerHandler(TransferScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<TransferScreen>() {
            @Override
            public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(TransferScreen screen) {
                return screen.getExtraAreas();
            }
        });
        // A Universal Terminal's tabs sit left of the window
        registration.addGuiContainerHandler(dev.ironvault.client.CraftingStatusScreen.class, new TabAreas<>());
        registration.addGuiContainerHandler(dev.ironvault.client.PatternAccessScreen.class, new TabAreas<>());
    }

    private static final class TabAreas<S extends dev.ironvault.client.IronvaultScreen<?>> implements mezz.jei.api.gui.handlers.IGuiContainerHandler<S> {
        @Override
        public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(S screen) {
            return screen.tabAreas();
        }
    }
}
