package dev.ironvault.compat.jei;

import dev.ironvault.client.LevelEmitterScreen;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.menu.LevelEmitterMenu;
import dev.ironvault.packet.SetFilterPayload;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** Drag an item or a fluid from JEI onto a Level Emitter's slot to watch it. */
public class LevelEmitterGhostHandler implements IGhostIngredientHandler<LevelEmitterScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(LevelEmitterScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1));
        if (stack.isEmpty()) {
            stack = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK)
                    .map(f -> GhostFluid.stack(FluidResource.of(f), FluidType.BUCKET_VOLUME))
                    .filter(s -> !s.isEmpty());
        }
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        LevelEmitterMenu menu = screen.getMenu();
        Rect2i area = new Rect2i(screen.getGuiLeft() + LevelEmitterMenu.SLOT_X, screen.getGuiTop() + LevelEmitterMenu.SLOT_Y, 16, 16);
        return List.of(new Target<>() {
            @Override
            public Rect2i getArea() {
                return area;
            }

            @Override
            public void accept(I ignored) {
                menu.setWatched(value);
                ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, 0, value));
            }
        });
    }

    @Override
    public void onComplete() {
    }
}
