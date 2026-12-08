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
 * </ul>
 * Case is ignored. A lone {@code @}, {@code #} or {@code $} (while typing) matches everything.
 */
public final class SearchQuery {
    public static final SearchQuery EMPTY = new SearchQuery(List.of(), List.of(), List.of());

    private final List<String> names;
    private final List<String> mods;
    private final List<String> tags;

    private SearchQuery(List<String> names, List<String> mods, List<String> tags) {
        this.names = names;
        this.mods = mods;
        this.tags = tags;
    }

    public static SearchQuery parse(String text) {
        List<String> names = new ArrayList<>();
        List<String> mods = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        for (String term : text.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (term.isEmpty()) continue;
            char first = term.charAt(0);
            if (first == '@') {
                if (term.length() > 1) mods.add(term.substring(1));
            } else if (first == '#' || first == '$') {
                if (term.length() > 1) tags.add(term.substring(1));
            } else {
                names.add(term);
            }
        }
        if (names.isEmpty() && mods.isEmpty() && tags.isEmpty()) return EMPTY;
        return new SearchQuery(List.copyOf(names), List.copyOf(mods), List.copyOf(tags));
    }

    public boolean isEmpty() {
        return names.isEmpty() && mods.isEmpty() && tags.isEmpty();
    }

    /**
     * Whether an entry matches. {@code tags} is only asked for when the search has a tag term, as working out
     * an item's tags costs more than comparing its name.
     */
    public boolean matches(String name, String mod, Supplier<Stream<Identifier>> tags) {
        if (isEmpty()) return true;
        String lowerName = name.toLowerCase(Locale.ROOT);
        for (String n : names) if (!lowerName.contains(n)) return false;
        String lowerMod = mod.toLowerCase(Locale.ROOT);
        for (String m : mods) if (!lowerMod.contains(m)) return false;
        if (this.tags.isEmpty()) return true;
        List<String> ids = tags.get().map(Identifier::toString).toList();
        for (String t : this.tags) {
            if (ids.stream().noneMatch(id -> id.contains(t))) return false;
        }
        return true;
    }
}
