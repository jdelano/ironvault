package dev.ironvault.compat.jei;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.packet.GridEntry;
import dev.ironvault.packet.PatternTransferPayload;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * JEI's "+" button on the Pattern Encoding Terminal. Crafting recipes fill the 3x3 grid in crafting mode;
 * any other recipe (smelting, or another mod's machine) becomes a processing pattern with its amounts.
 * Nothing is needed in storage: the grid only records the items.
 */
public final class PatternTransferHandlers {
    private PatternTransferHandlers() {
    }

    /**
     * For each slot, the shown item, or an alternative the network has if there is one. A slot that only
     * holds fluid gives its fluid as a {@link GhostFluid} marker stack.
     */
    private static ItemStack choose(IRecipeSlotView view, Set<ItemResource> stored) {
        List<ItemStack> options = view.getItemStacks().filter(s -> !s.isEmpty()).limit(64).toList();
        if (options.isEmpty()) {
            FluidStack fluid = view.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK)
                    .or(() -> view.getIngredients(NeoForgeTypes.FLUID_STACK).findFirst())
                    .orElse(FluidStack.EMPTY);
            return GhostFluid.stack(fluid);
        }
        ItemStack shown = view.getDisplayedItemStack().filter(s -> !s.isEmpty()).orElse(options.getFirst());
        if (stored.contains(ItemResource.of(shown))) return shown.copy();
        for (ItemStack s : options) {
            if (stored.contains(ItemResource.of(s))) return s.copyWithCount(shown.getCount());
        }
        return shown.copy();
    }

    private static Set<ItemResource> stored(PatternTerminalMenu menu) {
        Set<ItemResource> set = new HashSet<>();
        for (GridEntry e : menu.getClientEntries()) set.add(e.resource());
        return set;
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
            List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
            if (views.size() > PatternData.INPUTS) return helper.createInternalError();
            if (!doTransfer) return null;
            Set<ItemResource> stored = stored(menu);
            List<ItemStack> inputs = new ArrayList<>();
            for (IRecipeSlotView view : views) {
                ItemStack s = choose(view, stored);
                inputs.add(GhostFluid.isFluid(s) ? ItemStack.EMPTY : s.copyWithCount(1));
            }
            while (inputs.size() < PatternData.INPUTS) inputs.add(ItemStack.EMPTY);
            ClientPacketDistributor.sendToServer(new PatternTransferPayload(menu.containerId, false, inputs, List.of()));
            return null;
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
            Set<ItemResource> stored = stored(menu);
            List<ItemStack> inputs = merge(slots.getSlotViews(RecipeIngredientRole.INPUT), stored);
            List<ItemStack> outputs = merge(slots.getSlotViews(RecipeIngredientRole.OUTPUT), stored);
            if (inputs.isEmpty() || outputs.isEmpty()) {
                return helper.createUserErrorWithTooltip(Component.translatable("jei.ironvault.pattern.no_items"));
            }
            if (inputs.size() > PatternData.INPUTS) {
                return helper.createUserErrorWithTooltip(Component.translatable("jei.ironvault.pattern.too_many_inputs", PatternData.INPUTS));
            }
            if (!doTransfer) return null;
            ClientPacketDistributor.sendToServer(new PatternTransferPayload(menu.containerId, true, inputs,
                    outputs.subList(0, Math.min(outputs.size(), PatternData.OUTPUTS))));
            return null;
        }

        /**
         * The items and fluids of some slots (fluids as {@link GhostFluid} marker stacks), with equal ones added
         * together. Other kinds of ingredient are left out.
         */
        private static List<ItemStack> merge(List<IRecipeSlotView> views, Set<ItemResource> stored) {
            List<ItemStack> list = new ArrayList<>();
            for (IRecipeSlotView view : views) {
                ItemStack s = choose(view, stored);
                if (s.isEmpty()) continue;
                FluidStack fluid = GhostFluid.fluid(s);
                boolean added = false;
                for (int i = 0; i < list.size() && !added; i++) {
                    ItemStack existing = list.get(i);
                    FluidStack had = GhostFluid.fluid(existing);
                    if (!fluid.isEmpty() && FluidStack.isSameFluidSameComponents(had, fluid)) {
                        list.set(i, GhostFluid.stack(FluidResource.of(had), had.getAmount() + fluid.getAmount()));
                        added = true;
                    } else if (fluid.isEmpty() && had.isEmpty() && ItemStack.isSameItemSameComponents(existing, s)) {
                        existing.grow(s.getCount());
                        added = true;
                    }
                }
                if (!added) list.add(s);
            }
            return list;
        }
    }
}
