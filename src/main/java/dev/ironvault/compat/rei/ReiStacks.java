package dev.ironvault.compat.rei;

import dev.ironvault.compat.RecipeTransfer.SlotOptions;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Conversions between REI's entries (which use Architectury's fluid stack) and NeoForge stacks. */
final class ReiStacks {
    private ReiStacks() {
    }

    static ItemStack item(EntryStack<?> entry) {
        return entry.getType() == VanillaEntryTypes.ITEM ? entry.<ItemStack>castValue() : ItemStack.EMPTY;
    }

    static FluidStack fluid(EntryStack<?> entry) {
        if (entry.getType() != VanillaEntryTypes.FLUID) return FluidStack.EMPTY;
        dev.architectury.fluid.FluidStack f = entry.castValue();
        if (f.isEmpty()) return FluidStack.EMPTY;
        return new FluidStack(f.getFluid(), (int) Math.min(Integer.MAX_VALUE, f.getAmount()), f.getPatch());
    }

    static EntryStack<?> entry(FluidStack fluid) {
        return EntryStacks.of(dev.architectury.fluid.FluidStack.create(fluid.getFluid(), fluid.getAmount(), fluid.getComponentsPatch()));
    }

    /** One recipe slot's items (in REI's order) and, failing those, its first fluid. */
    static SlotOptions options(EntryIngredient ingredient) {
        List<ItemStack> items = new ArrayList<>();
        FluidStack fluid = FluidStack.EMPTY;
        for (EntryStack<?> entry : ingredient) {
            ItemStack item = item(entry);
            if (!item.isEmpty()) items.add(item);
            else if (fluid.isEmpty()) fluid = fluid(entry);
        }
        return new SlotOptions(items, fluid);
    }

    static List<SlotOptions> options(List<EntryIngredient> ingredients) {
        return ingredients.stream().map(ReiStacks::options).toList();
    }
}
