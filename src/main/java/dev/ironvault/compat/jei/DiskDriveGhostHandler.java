package dev.ironvault.compat.jei;

import dev.ironvault.client.DiskDriveScreen;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.packet.SetFilterPayload;
import dev.ironvault.storage.StorageFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** Drag an item or a fluid from JEI onto a Disk Drive filter slot (settings view). */
public class DiskDriveGhostHandler implements IGhostIngredientHandler<DiskDriveScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(DiskDriveScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        DiskDriveMenu menu = screen.getMenu();
        if (!menu.showsSettings()) return List.of();
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1));
        if (stack.isEmpty()) {
            stack = ingredient.getIngredient(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK)
                    .map(f -> GhostFluid.stack(FluidResource.of(f), 1000))
                    .filter(s -> !s.isEmpty());
        }
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = 0; i < StorageFilter.SLOTS; i++) {
            int slot = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + DiskDriveMenu.FILTER_X + i * 18, screen.getGuiTop() + DiskDriveMenu.FILTER_Y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    menu.setFilter(slot, value);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, slot, value));
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
