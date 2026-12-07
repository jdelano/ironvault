package dev.ironvault.compat.jei;

import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.packet.CraftingTransferPayload;
import dev.ironvault.packet.GridEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;
import dev.ironvault.setup.ModMenus;

/** Lets JEI's "+" button fill the Crafting Terminal grid using items from the network and the player's inventory. */
public class CraftingTerminalTransferHandler implements IRecipeTransferHandler<CraftingTerminalMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    public CraftingTerminalTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends CraftingTerminalMenu> getContainerClass() {
        return CraftingTerminalMenu.class;
    }

    @Override
    public Optional<MenuType<CraftingTerminalMenu>> getMenuType() {
        return Optional.of(ModMenus.CRAFTING_TERMINAL.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(CraftingTerminalMenu menu, RecipeHolder<CraftingRecipe> recipe,
                                                         IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        if (!menu.isClientConnected() || !menu.isClientPowered()) {
            return helper.createUserErrorWithTooltip(Component.translatable("jei.ironvault.no_network"));
        }

        // Everything the player could use: network contents, their inventory, and what is already in the grid.
        Map<ItemResource, Long> available = new HashMap<>();
        for (GridEntry e : menu.getClientEntries()) available.merge(e.resource(), e.amount(), Long::sum);
        for (int i = 0; i < 36; i++) addStack(available, player.getInventory().getItem(i));
        for (int i = 1; i <= 9; i++) addStack(available, menu.getSlot(i).getItem());

        List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
        List<List<ItemStack>> options = new ArrayList<>();
        List<IRecipeSlotView> missing = new ArrayList<>();
        for (IRecipeSlotView view : inputs) {
            List<ItemStack> stacks = view.getItemStacks().filter(s -> !s.isEmpty()).limit(64).map(ItemStack::copy).toList();
            if (stacks.isEmpty()) {
                options.add(List.of());
                continue;
            }
            ItemStack chosen = null;
            for (ItemStack s : stacks) {
                ItemResource res = ItemResource.of(s);
                long have = available.getOrDefault(res, 0L);
                if (have > 0) {
                    available.put(res, have - 1);
                    chosen = s;
                    break;
                }
            }
            if (chosen == null) {
                missing.add(view);
                options.add(stacks);
            } else {
                // Put the item we know is available first, so the server takes that one.
                List<ItemStack> ordered = new ArrayList<>(stacks.size());
                ordered.add(chosen);
                for (ItemStack s : stacks) if (s != chosen) ordered.add(s);
                options.add(ordered);
            }
        }
        if (!missing.isEmpty()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.ironvault.missing_items"), missing);
        }
        if (options.size() > 9) return helper.createInternalError();
        if (doTransfer) ClientPacketDistributor.sendToServer(new CraftingTransferPayload(menu.containerId, options));
        return null;
    }

    private static void addStack(Map<ItemResource, Long> map, ItemStack stack) {
        if (!stack.isEmpty()) map.merge(ItemResource.of(stack), (long) stack.getCount(), Long::sum);
    }
}
