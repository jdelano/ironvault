package dev.ironvault.compat.jei;

import dev.ironvault.compat.RecipeTransfer.SlotOptions;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Turns JEI recipe slots into {@link SlotOptions}, with the item JEI shows first. */
final class JeiSlots {
    private JeiSlots() {
    }

    static List<SlotOptions> options(List<IRecipeSlotView> views) {
        return views.stream().map(JeiSlots::options).toList();
    }

    static SlotOptions options(IRecipeSlotView view) {
        List<ItemStack> items = new ArrayList<>();
        view.getDisplayedItemStack().filter(s -> !s.isEmpty()).ifPresent(items::add);
        view.getItemStacks().filter(s -> !s.isEmpty()).limit(64).forEach(items::add);
        FluidStack fluid = view.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK)
                .or(() -> view.getIngredients(NeoForgeTypes.FLUID_STACK).findFirst())
                .orElse(FluidStack.EMPTY);
        // A Mekanism chemical (JEI shows Mekanism's chemical stacks as their own ingredient type)
        ItemStack chemical = items.isEmpty() && fluid.isEmpty()
                ? view.getAllIngredients().map(t -> dev.ironvault.storage.Chemicals.markerFor(t.getIngredient()))
                        .filter(s -> !s.isEmpty()).findFirst().orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        return new SlotOptions(items, fluid, chemical);
    }
}
