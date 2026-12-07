package dev.ironvault.compat.jei;

import dev.ironvault.client.GridScreen;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** R/U lookup for items and fluids in a Terminal grid, and keeps JEI's overlay off the sort buttons. */
public class GridScreenHandler implements IGuiContainerHandler<GridScreen<?>> {
    @Override
    public List<Rect2i> getGuiExtraAreas(GridScreen<?> screen) {
        return screen.getExtraAreas();
    }

    @Override
    public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory,
                                                                                      GridScreen<?> screen, double mouseX, double mouseY) {
        int[] origin = screen.getCellOrigin(mouseX, mouseY);
        FluidStack fluid = screen.getFluidUnderMouse(mouseX, mouseY);
        if (fluid != null) return factory.createBuilder(NeoForgeTypes.FLUID_STACK, fluid).buildWithArea(origin[0], origin[1], 16, 16);
        ItemStack stack = screen.getStackUnderMouse(mouseX, mouseY);
        if (stack == null) return Optional.empty();
        return factory.createBuilder(stack).buildWithArea(origin[0], origin[1], 16, 16);
    }
}
