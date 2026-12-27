package dev.ironvault.storage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The text filter of a bus: {@code #namespace:path} lists everything in an item (or fluid) tag, {@code @modid} everything
 * a mod adds. Terms are separated by spaces or commas; anything else is ignored.
 */
public final class TagFilter {
    public static final int MAX_LENGTH = 200;
    public static final TagFilter EMPTY = new TagFilter("", List.of(), List.of(), Set.of());

    private final String text;
    private final List<TagKey<Item>> itemTags;
    private final List<TagKey<Fluid>> fluidTags;
    private final Set<String> mods;

    private TagFilter(String text, List<TagKey<Item>> itemTags, List<TagKey<Fluid>> fluidTags, Set<String> mods) {
        this.text = text;
        this.itemTags = itemTags;
        this.fluidTags = fluidTags;
        this.mods = mods;
    }

    public static TagFilter parse(String text) {
        if (text.length() > MAX_LENGTH) text = text.substring(0, MAX_LENGTH);
        List<TagKey<Item>> items = new ArrayList<>();
        List<TagKey<Fluid>> fluids = new ArrayList<>();
        Set<String> mods = new HashSet<>();
        for (String term : text.trim().split("[\\s,]+")) {
            if (term.length() < 2) continue;
            if (term.charAt(0) == '#') {
                Identifier id = Identifier.tryParse(term.substring(1).toLowerCase(java.util.Locale.ROOT));
                if (id == null) continue;
                items.add(TagKey.create(Registries.ITEM, id));
                fluids.add(TagKey.create(Registries.FLUID, id));
            } else if (term.charAt(0) == '@') {
                mods.add(term.substring(1).toLowerCase(java.util.Locale.ROOT));
            }
        }
        if (items.isEmpty() && mods.isEmpty()) return text.isEmpty() ? EMPTY : new TagFilter(text, List.of(), List.of(), Set.of());
        return new TagFilter(text, List.copyOf(items), List.copyOf(fluids), Set.copyOf(mods));
    }

    public String text() {
        return text;
    }

    /** Whether it has no usable term. */
    public boolean isEmpty() {
        return itemTags.isEmpty() && mods.isEmpty();
    }

    public boolean matches(ItemResource resource) {
        if (resource.isEmpty() || isEmpty()) return false;
        if (!mods.isEmpty() && mods.contains(BuiltInRegistries.ITEM.getKey(resource.getItem()).getNamespace())) return true;
        for (TagKey<Item> tag : itemTags) if (resource.typeHolder().is(tag)) return true;
        return false;
    }

    /** A chemical matches a mod term ({@code @mekanism}) or a chemical tag of the same name. */
    public boolean matches(ChemicalResource resource) {
        if (resource.isEmpty() || isEmpty()) return false;
        if (!mods.isEmpty() && mods.contains(resource.id().getNamespace())) return true;
        for (TagKey<Item> tag : itemTags) if (Chemicals.inTag(resource, tag.location())) return true;
        return false;
    }

    public boolean matches(FluidResource resource) {
        if (resource.isEmpty() || isEmpty()) return false;
        if (!mods.isEmpty() && mods.contains(BuiltInRegistries.FLUID.getKey(resource.getFluid()).getNamespace())) return true;
        for (TagKey<Fluid> tag : fluidTags) if (resource.typeHolder().is(tag)) return true;
        return false;
    }
}
