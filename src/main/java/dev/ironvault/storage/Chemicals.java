package dev.ironvault.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Mekanism chemicals. Iron Vault stores them by id ({@link ChemicalResource}) and needs nothing from Mekanism for that;
 * tanks, pipes and names come from a {@link Bridge} that the Mekanism integration installs when Mekanism is loaded.
 * Without Mekanism every method here answers "nothing there".
 */
public final class Chemicals {
    private Chemicals() {
    }

    /** What only Mekanism can answer. */
    public interface Bridge {
        Component name(ChemicalResource chemical);

        /** Whether the chemical is in a chemical tag, for tag filters. */
        boolean inTag(ChemicalResource chemical, net.minecraft.resources.Identifier tag);

        /** The chemical tanks of a block on one side, or null. */
        @Nullable ChemicalHandler block(Level level, BlockPos pos, @Nullable Direction side);

        /** The chemical tanks of an item (a Mekanism tank, a jetpack...), or null. Changes go into the stack. */
        @Nullable ChemicalHandler item(ItemStack stack);

        /** A chemical marker for a recipe viewer's ingredient (Mekanism's chemical stack), or empty for anything else. */
        ItemStack marker(Object ingredient);
    }

    private static @Nullable Bridge bridge;

    public static void install(Bridge value) {
        bridge = value;
    }

    /** Whether Mekanism is loaded, so chemicals can be moved and shown. */
    public static boolean available() {
        return bridge != null;
    }

    public static Component name(ChemicalResource chemical) {
        if (bridge != null) return bridge.name(chemical);
        return Component.translatable(net.minecraft.util.Util.makeDescriptionId("chemical", chemical.id()));
    }

    public static boolean inTag(ChemicalResource chemical, net.minecraft.resources.Identifier tag) {
        return bridge != null && bridge.inTag(chemical, tag);
    }

    public static @Nullable ChemicalHandler block(Level level, BlockPos pos, @Nullable Direction side) {
        return bridge == null ? null : bridge.block(level, pos, side);
    }

    public static @Nullable ChemicalHandler item(ItemStack stack) {
        return bridge == null || stack.isEmpty() ? null : bridge.item(stack);
    }

    /** A chemical marker ({@link dev.ironvault.crafting.GhostChemical}) for JEI's or REI's chemical ingredient, or empty. */
    public static ItemStack markerFor(@Nullable Object ingredient) {
        return bridge == null || ingredient == null ? ItemStack.EMPTY : bridge.marker(ingredient);
    }

    /** The chemical inside a tank item, or empty. */
    public static ChemicalResource contained(ItemStack stack) {
        ChemicalHandler handler = item(stack);
        return handler == null ? ChemicalResource.EMPTY : handler.firstStored();
    }

    /** Whether an item holds chemicals (an empty or filled Mekanism tank). */
    public static boolean isContainer(ItemStack stack) {
        return item(stack) != null;
    }
}
