package dev.ironvault.compat.rei;

import dev.ironvault.compat.RecipeTransfer;
import dev.ironvault.compat.RecipeTransfer.SlotOptions;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.PatternTerminalMenu;
import java.util.List;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.plugin.common.displays.crafting.CraftingDisplay;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** REI's "+" button on the Crafting Terminal and the Pattern Encoding Terminal; see {@link RecipeTransfer}. */
final class ReiTransferHandlers {
    private ReiTransferHandlers() {
    }

    /** A crafting recipe's inputs laid out on the 3x3 grid (blank slots empty). */
    private static List<EntryIngredient> grid(CraftingDisplay display) {
        return display.getOrganisedInputEntries(3, 3);
    }

    /** Fills the Crafting Terminal grid from the network and the player's inventory. */
    static final class CraftingTerminal implements TransferHandler {
        @Override
        public Result handle(Context context) {
            if (!(context.getMenu() instanceof CraftingTerminalMenu menu) || !(context.getDisplay() instanceof CraftingDisplay display)) {
                return Result.createNotApplicable();
            }
            Component problem = RecipeTransfer.networkProblem(menu);
            if (problem != null) return Result.createFailed(problem);
            List<EntryIngredient> grid = grid(display);
            if (grid.size() > 9) return Result.createNotApplicable();
            List<Integer> missing = RecipeTransfer.craftingTerminal(menu, Minecraft.getInstance().player,
                    ReiStacks.options(grid), context.isActuallyCrafting());
            if (!missing.isEmpty()) {
                return Result.createFailed(Component.translatable("jei.ironvault.missing_items"))
                        .tooltipMissing(missing.stream().map(grid::get).toList());
            }
            return Result.createSuccessful().blocksFurtherHandling();
        }
    }

    /**
     * Crafting recipes fill the Pattern Encoding Terminal's grid in crafting mode; any other recipe becomes a
     * processing pattern with its amounts. Nothing is needed in storage.
     */
    /**
     * The machines REI lists for a recipe's category (its workstations: the Furnace for smelting, a mod's machine for
     * its recipes), so encode and upload can find the Pattern Provider beside one, as with JEI's crafting stations.
     */
    static List<net.minecraft.world.item.ItemStack> workstations(me.shedaniel.rei.api.common.category.CategoryIdentifier<?> category) {
        List<net.minecraft.world.item.ItemStack> machines = new java.util.ArrayList<>();
        me.shedaniel.rei.api.client.registry.category.CategoryRegistry.getInstance().tryGet(category).ifPresent(config -> {
            for (var ingredient : config.getWorkstations()) {
                for (var entry : ingredient) {
                    net.minecraft.world.item.ItemStack stack = ReiStacks.item(entry);
                    if (!stack.isEmpty() && machines.size() < 16) machines.add(stack);
                }
            }
        });
        return machines;
    }

    static final class PatternTerminal implements TransferHandler {
        @Override
        public Result handle(Context context) {
            if (!(context.getMenu() instanceof PatternTerminalMenu menu)) return Result.createNotApplicable();
            Display display = context.getDisplay();
            boolean send = context.isActuallyCrafting();
            if (display instanceof CraftingDisplay crafting) {
                List<SlotOptions> grid = ReiStacks.options(grid(crafting));
                return RecipeTransfer.patternCrafting(menu, grid, send)
                        ? Result.createSuccessful().blocksFurtherHandling() : Result.createNotApplicable();
            }
            var category = display.getCategoryIdentifier();
            dev.ironvault.crafting.PatternEncoder.Mode mode = category.equals(me.shedaniel.rei.plugin.common.BuiltinPlugin.STONE_CUTTING)
                    ? dev.ironvault.crafting.PatternEncoder.Mode.STONECUTTING
                    : category.equals(me.shedaniel.rei.plugin.common.BuiltinPlugin.SMITHING) ? dev.ironvault.crafting.PatternEncoder.Mode.SMITHING : null;
            Component problem = mode != null
                    ? RecipeTransfer.patternSingle(menu, mode, ReiStacks.options(display.getInputEntries()), ReiStacks.options(display.getOutputEntries()), send)
                    : RecipeTransfer.patternProcessing(menu, ReiStacks.options(display.getInputEntries()),
                    ReiStacks.options(display.getOutputEntries()), workstations(category), send);
            return problem == null ? Result.createSuccessful().blocksFurtherHandling() : Result.createFailed(problem);
        }
    }
}
