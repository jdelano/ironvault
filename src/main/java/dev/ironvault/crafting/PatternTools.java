package dev.ironvault.crafting;

import dev.ironvault.setup.ModComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Changes to patterns already encoded, as the Pattern Editor makes them: each pattern is loaded into a Pattern Encoding
 * Terminal's grid (one nobody sees), changed there, and encoded again, so it comes out as if written by hand.
 */
public final class PatternTools {
    private PatternTools() {
    }

    /**
     * A processing pattern with every amount multiplied (or divided) by {@code factor}, or null when it can't be: a pattern
     * that isn't processing (a recipe fixes its amounts), an amount that would pass 99 items or 99 buckets, or one that
     * doesn't divide evenly.
     */
    public static @Nullable PatternData scale(PatternData data, int factor, boolean divide) {
        if (!data.processing()) return null;
        PatternEncoder encoder = new PatternEncoder(() -> {
        });
        encoder.load(data);
        return encoder.scale(factor, divide) ? encoder.pattern() : null;
    }

    /**
     * The pattern with {@code to} in place of {@code from} (see {@link PatternEncoder#replace}), or null when nothing
     * changes or the result no longer works: a crafting or smithing pattern whose ingredients no recipe takes any more (one
     * that matches another recipe makes that recipe's result), or a stonecutting pattern whose result the stonecutter no
     * longer offers.
     */
    public static @Nullable PatternData replace(PatternData data, ItemStack from, ItemStack to, ServerLevel level) {
        PatternEncoder encoder = new PatternEncoder(() -> {
        });
        encoder.load(data);
        if (encoder.replace(from, to) == 0) return null;
        encoder.refresh(level);
        PatternData result = encoder.pattern();
        if (result == null) return null;
        if (!data.processing() && data.kind() == PatternData.Kind.STONECUTTING
                && !ItemStack.isSameItemSameComponents(result.output(), data.output())) return null;
        return result;
    }

    /** An encoded pattern stack, holding {@code data} instead. */
    public static ItemStack withData(ItemStack pattern, PatternData data) {
        ItemStack copy = pattern.copy();
        copy.set(ModComponents.PATTERN.get(), data);
        return copy;
    }
}
