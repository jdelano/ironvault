package dev.ironvault.compat.jei;

import dev.ironvault.Ironvault;
import dev.ironvault.client.DiskDriveScreen;
import dev.ironvault.client.GridScreen;
import dev.ironvault.client.InterfaceScreen;
import dev.ironvault.client.IronvaultScreen;
import dev.ironvault.client.JobRequesterScreen;
import dev.ironvault.client.LevelEmitterScreen;
import dev.ironvault.client.PatternTerminalScreen;
import dev.ironvault.client.StorageBusScreen;
import dev.ironvault.client.TransferScreen;
import dev.ironvault.client.WorldPartScreen;
import dev.ironvault.setup.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import java.util.List;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;

/**
 * Optional JEI support, loaded only when JEI is installed:
 * <ul>
 *     <li>JEI's "+" button fills the Crafting Terminal grid from the network.</li>
 *     <li>JEI's "+" button and drags fill the Pattern Encoding Terminal's grid, from any recipe category.</li>
 *     <li>R/U recipe lookup works on items in a Terminal's grid.</li>
 *     <li>Items and fluids can be dragged from JEI into filter and target slots.</li>
 *     <li>JEI's item list keeps clear of tabs and side panels.</li>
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
        registration.addRecipeTransferHandler(new CraftingTerminalTransferHandler(registration.getTransferHelper(),
                registration.getJeiHelpers().getStackHelper()), RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new PatternTransferHandlers.Crafting(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new PatternTransferHandlers.Single<>(registration.getTransferHelper(), RecipeTypes.STONECUTTING,
                dev.ironvault.crafting.PatternEncoder.Mode.STONECUTTING), RecipeTypes.STONECUTTING);
        registration.addRecipeTransferHandler(new PatternTransferHandlers.Single<>(registration.getTransferHelper(), RecipeTypes.SMITHING,
                dev.ironvault.crafting.PatternEncoder.Mode.SMITHING), RecipeTypes.SMITHING);
        registration.addUniversalRecipeTransferHandler(new PatternTransferHandlers.Processing(registration.getTransferHelper()));
    }

    /** JEI once it is running (for looking up a recipe's machines), or null. */
    static mezz.jei.api.runtime.@org.jspecify.annotations.Nullable IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        IronvaultJeiPlugin.runtime = runtime;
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
        IronvaultJeiPlugin.runtime = null;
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
        // Tabs and side panels outside the window, on every Ironvault screen
        registration.addGenericGuiContainerHandler(IronvaultScreen.class, new IGuiContainerHandler<IronvaultScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(IronvaultScreen<?> screen) {
                return screen.getExtraAreas();
            }
        });
        ghost(registration, TransferScreen.class);
        ghost(registration, StorageBusScreen.class);
        ghost(registration, LevelEmitterScreen.class);
        ghost(registration, PatternTerminalScreen.class);
        ghost(registration, JobRequesterScreen.class);
        ghost(registration, InterfaceScreen.class);
        ghost(registration, DiskDriveScreen.class);
        ghost(registration, WorldPartScreen.class);
    }

    private static <S extends Screen> void ghost(IGuiHandlerRegistration registration, Class<S> screen) {
        registration.addGhostIngredientHandler(screen, new GhostHandler<>());
    }
}
