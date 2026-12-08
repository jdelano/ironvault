package dev.ironvault.compat.jei;

import dev.ironvault.compat.RecipeTransfer;
import dev.ironvault.compat.RecipeTransfer.SlotOptions;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.setup.ModMenus;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

/**
 * JEI's "+" button on the Pattern Encoding Terminal. Crafting recipes fill the 3x3 grid in crafting mode;
 * any other recipe (smelting, or another mod's machine) becomes a processing pattern with its amounts.
 * Nothing is needed in storage: the grid only records the items.
 */
public final class PatternTransferHandlers {
    private PatternTransferHandlers() {
    }

    /** Crafting recipes: the exact grid, one item per slot. */
    public static class Crafting implements IRecipeTransferHandler<PatternTerminalMenu, RecipeHolder<CraftingRecipe>> {
        private final IRecipeTransferHandlerHelper helper;

        public Crafting(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
        }

        @Override
        public Class<? extends PatternTerminalMenu> getContainerClass() {
            return PatternTerminalMenu.class;
        }

        @Override
        public Optional<MenuType<PatternTerminalMenu>> getMenuType() {
            return Optional.of(ModMenus.PATTERN_TERMINAL.get());
        }

        @Override
        public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
            return RecipeTypes.CRAFTING;
        }

        @Override
        public @Nullable IRecipeTransferError transferRecipe(PatternTerminalMenu menu, RecipeHolder<CraftingRecipe> recipe,
                                                             IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
            List<SlotOptions> grid = JeiSlots.options(slots.getSlotViews(RecipeIngredientRole.INPUT));
            return RecipeTransfer.patternCrafting(menu, grid, doTransfer) ? null : helper.createInternalError();
        }
    }

    /** Any other recipe: item and fluid inputs and outputs, with amounts, as a processing pattern. */
    public static class Processing implements IUniversalRecipeTransferHandler<PatternTerminalMenu> {
        private final IRecipeTransferHandlerHelper helper;

        public Processing(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
        }

        @Override
        public Class<? extends PatternTerminalMenu> getContainerClass() {
            return PatternTerminalMenu.class;
        }

        @Override
        public Optional<MenuType<PatternTerminalMenu>> getMenuType() {
            return Optional.of(ModMenus.PATTERN_TERMINAL.get());
        }

        @Override
        public @Nullable IRecipeTransferError transferRecipe(PatternTerminalMenu menu, Object recipe, IRecipeSlotsView slots,
                                                             Player player, boolean maxTransfer, boolean doTransfer) {
            Component problem = RecipeTransfer.patternProcessing(menu,
                    JeiSlots.options(slots.getSlotViews(RecipeIngredientRole.INPUT)),
                    JeiSlots.options(slots.getSlotViews(RecipeIngredientRole.OUTPUT)), doTransfer);
            return problem == null ? null : helper.createUserErrorWithTooltip(problem);
        }
    }
}
