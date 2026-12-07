package dev.ironvault.compat.jei;

import dev.ironvault.client.JobRequesterScreen;
import dev.ironvault.crafting.JobRequesterMenu;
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

/** Drag an item or a fluid from JEI onto a Job Requester's job slot to pick it for that job. */
public class JobRequesterGhostHandler implements IGhostIngredientHandler<JobRequesterScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(JobRequesterScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Optional<ItemStack> stack = ingredient.getItemStack().map(s -> s.copyWithCount(1));
        if (stack.isEmpty()) {
            stack = ingredient.getIngredient(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK)
                    .map(f -> dev.ironvault.crafting.GhostFluid.stack(net.neoforged.neoforge.transfer.fluid.FluidResource.of(f), 1000))
                    .filter(s -> !s.isEmpty());
        }
        if (stack.isEmpty()) return List.of();
        ItemStack value = stack.get();
        JobRequesterMenu menu = screen.getMenu();
        List<Target<I>> targets = new ArrayList<>();
        for (int i = 0; i < menu.unlockedJobs(); i++) {
            int job = i;
            Slot slot = menu.slots.get(i);
            Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    menu.setTarget(job, value);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, job, value));
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {
    }
}
