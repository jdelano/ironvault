package dev.ironvault.crafting;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** Picks the Autocrafter a new job goes to (shared by the terminals' Request Crafting and the Job Requester). */
public final class JobPlacement {
    private JobPlacement() {
    }

    /** Whether any of the Autocrafters has crafting memory for the plan's intermediates (busy or not). */
    public static boolean anyFits(List<AutocrafterBlockEntity> crafters, CraftingPlan plan) {
        for (AutocrafterBlockEntity a : crafters) {
            if (fits(a, plan)) return true;
        }
        return false;
    }

    /** The least busy Autocrafter with room in its queue and memory for the plan, or null if none has. */
    public static @Nullable AutocrafterBlockEntity pick(List<AutocrafterBlockEntity> crafters, CraftingPlan plan) {
        AutocrafterBlockEntity crafter = null;
        for (AutocrafterBlockEntity a : crafters) {
            if (!a.canAcceptJob() || !fits(a, plan)) continue;
            if (crafter == null || a.queueSize() < crafter.queueSize()) crafter = a;
        }
        return crafter;
    }

    private static boolean fits(AutocrafterBlockEntity a, CraftingPlan plan) {
        return a.hasMemoryFor(plan.memoryItems(), plan.memoryTypes(), plan.memoryFluid(), plan.memoryFluidTypes());
    }
}
