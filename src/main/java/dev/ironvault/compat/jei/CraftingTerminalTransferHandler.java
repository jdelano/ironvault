package dev.ironvault.compat.jei;

import dev.ironvault.compat.RecipeTransfer;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.setup.ModMenus;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

/** Lets JEI's "+" button fill the Crafting Terminal grid using items from the network and the player's inventory. */
public class CraftingTerminalTransferHandler implements IRecipeTransferHandler<CraftingTerminalMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    public CraftingTerminalTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends CraftingTerminalMenu> getContainerClass() {
        return CraftingTerminalMenu.class;
    }

    @Override
    public Optional<MenuType<CraftingTerminalMenu>> getMenuType() {
        return Optional.of(ModMenus.CRAFTING_TERMINAL.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(CraftingTerminalMenu menu, RecipeHolder<CraftingRecipe> recipe,
                                                         IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        Component problem = RecipeTransfer.networkProblem(menu);
        if (problem != null) return helper.createUserErrorWithTooltip(problem);
        List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
        if (inputs.size() > 9) return helper.createInternalError();
        List<Integer> missing = RecipeTransfer.craftingTerminal(menu, player, JeiSlots.options(inputs), doTransfer);
        if (!missing.isEmpty()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.ironvault.missing_items"),
                    missing.stream().map(inputs::get).toList());
        }
        return null;
    }
}
