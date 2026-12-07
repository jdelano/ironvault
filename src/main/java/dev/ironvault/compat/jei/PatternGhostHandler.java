package dev.ironvault.compat.jei;

import dev.ironvault.client.PatternTerminalScreen;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.menu.PatternTerminalMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Drag an item from JEI onto a slot of the Pattern Encoding Terminal's grid, or (in processing mode) a fluid,
 * which starts at one bucket.
 */
public class PatternGhostHandler implements IGhostIngredientHandler<PatternTerminalScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(PatternTerminalScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        PatternTerminalMenu menu = screen.getMenu();
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1));
        if (stack.isEmpty() && menu.isProcessing()) {
            stack = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK)
                    .map(f -> GhostFluid.stack(FluidResource.of(f), FluidType.BUCKET_VOLUME))
                    .filter(s -> !s.isEmpty());
        }
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = PatternTerminalMenu.INPUT_START; i < PatternTerminalMenu.BLANK_SLOT; i++) {
            if (!menu.isEditableGhost(i)) continue;
            Slot slot = menu.getSlot(i);
            int index = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    screen.setGhost(index, value.copy());
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
