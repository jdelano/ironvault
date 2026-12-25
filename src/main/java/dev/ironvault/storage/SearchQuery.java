package dev.ironvault.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;

/**
 * A terminal search: words separated by spaces, all of which must match.
 * <ul>
 *     <li>{@code word}: the name contains it.</li>
 *     <li>{@code @mod}: the mod id contains it ({@code @create}).</li>
 *     <li>{@code #tag} (or JEI's {@code $tag}): one of the item's or fluid's tags contains it, so {@code #logs}
 *     finds {@code minecraft:logs} and {@code #c:ingots} finds every ingot.</li>
 *     <li>{@code ~text}: the item's tooltip contains it: its enchantments ({@code ~sharpness}), an enchanted book's,
 *     potion effects, a custom name or lore, and whatever other mods add to the tooltip.</li>
 * </ul>
 * Double quotes keep words together: {@code ~"sharpness v"}, {@code "oak planks"}. Case is ignored. A lone
 * {@code @}, {@code #}, {@code $} or {@code ~} (while typing) matches everything.
 */
public final class SearchQuery {
    public static final SearchQuery EMPTY = new SearchQuery(List.of(), List.of(), List.of(), List.of());

    private final List<String> names;
    private final List<String> mods;
    private final List<String> tags;
    private final List<String> tooltips;

    private SearchQuery(List<String> names, List<String> mods, List<String> tags, List<String> tooltips) {
        this.names = names;
        this.mods = mods;
        this.tags = tags;
        this.tooltips = tooltips;
    }

    public static SearchQuery parse(String text) {
        List<String> names = new ArrayList<>();
        List<String> mods = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        List<String> tooltips = new ArrayList<>();
        for (String term : terms(text.toLowerCase(Locale.ROOT))) {
            if (term.isEmpty()) continue;
            char first = term.charAt(0);
            String rest = term.substring(1);
            if (first == '@') {
                if (!rest.isEmpty()) mods.add(rest);
            } else if (first == '#' || first == '$') {
                if (!rest.isEmpty()) tags.add(rest);
            } else if (first == '~') {
                if (!rest.isEmpty()) tooltips.add(rest);
            } else {
                names.add(term);
            }
        }
        if (names.isEmpty() && mods.isEmpty() && tags.isEmpty() && tooltips.isEmpty()) return EMPTY;
        return new SearchQuery(List.copyOf(names), List.copyOf(mods), List.copyOf(tags), List.copyOf(tooltips));
    }

    /** Splits on spaces outside double quotes, dropping the quotes: {@code ~"sharpness v" iron} is {@code ~sharpness v} and {@code iron}. */
    private static List<String> terms(String text) {
        List<String> terms = new ArrayList<>();
        StringBuilder term = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (!term.isEmpty()) terms.add(term.toString());
                term.setLength(0);
            } else {
                term.append(c);
            }
        }
        if (!term.isEmpty()) terms.add(term.toString());
        return terms;
    }

    public boolean isEmpty() {
        return names.isEmpty() && mods.isEmpty() && tags.isEmpty() && tooltips.isEmpty();
    }

    /** Whether the search looks at tooltips, which cost much more to work out than names. */
    public boolean usesTooltips() {
        return !tooltips.isEmpty();
    }

    /**
     * Whether an entry matches. {@code tags} is only asked for when the search has a tag term, as working out
     * an item's tags costs more than comparing its name.
     */
    public boolean matches(String name, String mod, Supplier<Stream<Identifier>> tags) {
        return matches(name, mod, tags, () -> name);
    }

    /**
     * Whether an entry matches; {@code tooltip} (the whole tooltip as text) is only asked for when the search has a
     * tooltip term.
     */
    public boolean matches(String name, String mod, Supplier<Stream<Identifier>> tags, Supplier<String> tooltip) {
        if (isEmpty()) return true;
        String lowerName = name.toLowerCase(Locale.ROOT);
        for (String n : names) if (!lowerName.contains(n)) return false;
        String lowerMod = mod.toLowerCase(Locale.ROOT);
        for (String m : mods) if (!lowerMod.contains(m)) return false;
        if (!this.tags.isEmpty()) {
            List<String> ids = tags.get().map(Identifier::toString).toList();
            for (String t : this.tags) {
                if (ids.stream().noneMatch(id -> id.contains(t))) return false;
            }
        }
        if (!tooltips.isEmpty()) {
            String text = tooltip.get().toLowerCase(Locale.ROOT);
            for (String t : tooltips) if (!text.contains(t)) return false;
        }
        return true;
    }

    /** An item's tooltip as one piece of text, a line each: what a {@code ~} term searches. */
    public static String tooltipText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.Item.TooltipContext context,
                                     net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player player, boolean advanced) {
        StringBuilder text = new StringBuilder();
        for (net.minecraft.network.chat.Component line : stack.getTooltipLines(context, player,
                advanced ? net.minecraft.world.item.TooltipFlag.ADVANCED : net.minecraft.world.item.TooltipFlag.NORMAL)) {
            text.append(line.getString()).append('\n');
        }
        return text.toString();
    }
}
