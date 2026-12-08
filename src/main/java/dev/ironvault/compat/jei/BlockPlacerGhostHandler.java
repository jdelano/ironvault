package dev.ironvault.compat.jei;

import dev.ironvault.bus.BlockPlacerPart;
import dev.ironvault.client.WorldPartScreen;
import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.packet.SetFilterPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Drag a block from JEI onto a Block Placer's list. */
public class BlockPlacerGhostHandler implements IGhostIngredientHandler<WorldPartScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(WorldPartScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        WorldPartMenu menu = screen.getMenu();
        if (menu.isBreaker()) return List.of();
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1)).filter(BlockPlacerPart::placeable);
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = 0; i < BlockPlacerPart.FILTER_SLOTS; i++) {
            int slot = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + WorldPartMenu.FILTER_X + i * 18, screen.getGuiTop() + WorldPartMenu.ROW_Y, 16, 16);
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
