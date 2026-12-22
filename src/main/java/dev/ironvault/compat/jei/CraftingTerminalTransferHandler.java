package dev.ironvault.compat.jei;

import dev.ironvault.compat.RecipeTransfer;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.setup.ModMenus;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.subtypes.UidContext;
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

/**
 * Lets JEI's "+" button fill the Crafting Terminal grid using items from the network and the player's inventory. Like a
 * crafting table's "+", it takes a used item (a charged jetpack, a worn or enchanted helmet) when no new one is around:
 * two items match when JEI gives them the same id for recipes (the item, and any subtype its mod registers with JEI).
 * <p>
 * When an ingredient is missing but the network has a pattern for it, the button still works (its slots are marked
 * blue): a click fills the rest of the grid, and Ctrl-click also opens Request Crafting for each missing ingredient, so
 * once the job is done the player drags it into the empty slot. Missing ingredients nothing can craft are marked red,
 * and when those are all that's missing, the button stays off as before.
 */
public class CraftingTerminalTransferHandler implements IRecipeTransferHandler<CraftingTerminalMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;
    private final RecipeTransfer.SameKind sameKind;

    public CraftingTerminalTransferHandler(IRecipeTransferHandlerHelper helper, mezz.jei.api.helpers.IStackHelper stacks) {
        this.helper = helper;
        UidContext recipe = UidContext.Recipe;
        this.sameKind = (shown, held) -> java.util.Objects.equals(stacks.getUidForStack(shown, recipe), stacks.getUidForStack(held, recipe));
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
        RecipeTransfer.GridFill fill = RecipeTransfer.planGrid(menu, player, JeiSlots.options(inputs), sameKind);
        if (fill.missing().isEmpty()) {
            if (doTransfer) RecipeTransfer.sendGrid(menu, fill);
            return null;
        }
        if (fill.craftable().isEmpty()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.ironvault.missing_items"),
                    fill.missing().stream().map(inputs::get).toList());
        }
        if (doTransfer) {
            RecipeTransfer.sendGrid(menu, fill);
            if (net.minecraft.client.Minecraft.getInstance().hasControlDown()) {
                // After JEI has closed its screen and the terminal is back
                var toCraft = fill.toCraft();
                dev.ironvault.client.IronvaultClient.soon(() -> dev.ironvault.client.CraftAmountScreen.requestAll(menu, toCraft));
            }
        }
        return new CraftMissing(fill.uncraftable().stream().map(inputs::get).toList(),
                fill.craftable().keySet().stream().map(inputs::get).toList());
    }

    /** Some ingredients are missing, and the network can craft at least one of them: the button works, and says how. */
    private record CraftMissing(List<IRecipeSlotView> missing, List<IRecipeSlotView> craftable) implements IRecipeTransferError {
        private static final int RED = 0x66FF0000;
        private static final int BLUE = 0x663F6FFF;

        @Override
        public Type getType() {
            return Type.COSMETIC;
        }

        @Override
        public int getButtonHighlightColor() {
            return 0x803F6FFF;
        }

        @Override
        public void showError(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, IRecipeSlotsView slots,
                              int recipeX, int recipeY) {
            g.pose().pushMatrix();
            g.pose().translate(recipeX, recipeY);
            for (IRecipeSlotView slot : missing) slot.drawHighlight(g, RED);
            for (IRecipeSlotView slot : craftable) slot.drawHighlight(g, BLUE);
            g.pose().popMatrix();
        }

        @Override
        public void getTooltip(mezz.jei.api.gui.builder.ITooltipBuilder tooltip) {
            tooltip.add(Component.translatable("jei.tooltip.transfer"));
            if (!missing.isEmpty()) tooltip.add(Component.translatable("jei.ironvault.missing_items").withStyle(net.minecraft.ChatFormatting.RED));
            tooltip.add(Component.translatable("jei.ironvault.craftable_items").withStyle(net.minecraft.ChatFormatting.BLUE));
            tooltip.add(Component.translatable("jei.ironvault.fill_rest").withStyle(net.minecraft.ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jei.ironvault.craft_missing").withStyle(net.minecraft.ChatFormatting.GRAY));
        }

        @Override
        public int getMissingCountHint() {
            return missing.size() + craftable.size();
        }
    }
}
