package dev.ironvault.compat.jei;

import dev.ironvault.bus.StorageBusPart;
import dev.ironvault.client.StorageBusScreen;
import dev.ironvault.menu.StorageBusMenu;
import dev.ironvault.packet.SetFilterPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Drag an item from JEI onto a Storage Bus filter slot. */
public class StorageBusGhostHandler implements IGhostIngredientHandler<StorageBusScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(StorageBusScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) return List.of();
        StorageBusMenu menu = screen.getMenu();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = 0; i < StorageBusPart.FILTER_SLOTS; i++) {
            int slot = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + StorageBusMenu.FILTER_X + i * 18, screen.getGuiTop() + StorageBusMenu.FILTER_Y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    menu.setFilter(slot, stack.get());
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, slot, stack.get().copyWithCount(1)));
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
