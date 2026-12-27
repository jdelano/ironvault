package dev.ironvault.compat.jei;

import dev.ironvault.client.GhostTargets;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Drag an item or fluid from JEI onto a filter or target slot to set it; see {@link GhostTargets} for where. */
public class GhostHandler<S extends Screen> implements IGhostIngredientHandler<S> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean doStart) {
        // A Mekanism chemical arrives as its marker, set like an item
        ItemStack item = ingredient.getItemStack().orElseGet(() -> dev.ironvault.storage.Chemicals.markerFor(ingredient.getIngredient()));
        FluidStack fluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).orElse(FluidStack.EMPTY);
        List<Target<I>> targets = new ArrayList<>();
        for (GhostTargets.Target t : GhostTargets.of(screen, item, fluid)) {
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return t.area();
                }

                @Override
                public void accept(I ignored) {
                    t.accept().run();
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
