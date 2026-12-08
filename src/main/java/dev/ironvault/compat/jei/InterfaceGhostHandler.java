package dev.ironvault.compat.jei;

import dev.ironvault.client.InterfaceScreen;
import dev.ironvault.iface.InterfaceMenu;
import dev.ironvault.packet.SetFilterPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Drag an item or a fluid from JEI onto a Interface entry to keep it ready for pipes. */
public class InterfaceGhostHandler implements IGhostIngredientHandler<InterfaceScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(InterfaceScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1));
        if (stack.isEmpty()) {
            stack = ingredient.getIngredient(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK)
                    .map(f -> dev.ironvault.crafting.GhostFluid.stack(net.neoforged.neoforge.transfer.fluid.FluidResource.of(f), 1000))
                    .filter(s -> !s.isEmpty());
        }
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        InterfaceMenu menu = screen.getMenu();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = 0; i < menu.unlockedEntries(); i++) {
            int entry = i;
            Slot slot = menu.slots.get(i);
            Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    menu.setTarget(entry, value);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, entry, value));
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
