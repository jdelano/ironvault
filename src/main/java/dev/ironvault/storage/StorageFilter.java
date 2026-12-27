package dev.ironvault.storage;

import dev.ironvault.crafting.GhostFluid;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * What a Disk Drive lets in: nine listed items or fluids (ghost slots) plus tag and mod terms, as an allow or block
 * list. "Exact" also compares components (enchantments, damage, potion contents...), which are ignored otherwise.
 * "Void excess" destroys listed items once the drive is full, so a farm never backs up into other storage.
 */
public final class StorageFilter {
    public static final int SLOTS = 9;

    private final Runnable onChange;
    private final SimpleContainer items = new SimpleContainer(SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            onChange.run();
        }
    };
    private boolean whitelist = true;
    private boolean exact;
    private boolean voidExcess;
    private TagFilter tags = TagFilter.EMPTY;

    public StorageFilter(Runnable onChange) {
        this.onChange = onChange;
    }

    public SimpleContainer items() {
        return items;
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public boolean isExact() {
        return exact;
    }

    public boolean voidsExcess() {
        return voidExcess;
    }

    public TagFilter tags() {
        return tags;
    }

    public void toggleWhitelist() {
        whitelist = !whitelist;
        onChange.run();
    }

    public void toggleExact() {
        exact = !exact;
        onChange.run();
    }

    public void toggleVoid() {
        voidExcess = !voidExcess;
        onChange.run();
    }

    public void setTags(String text) {
        tags = TagFilter.parse(text);
        onChange.run();
    }

    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOTS) return;
        items.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public void clear() {
        for (int i = 0; i < SLOTS; i++) items.setItem(i, ItemStack.EMPTY);
    }

    /** Whether nothing is listed: no slot and no usable tag or mod term. Such a filter lets everything in. */
    public boolean isEmpty() {
        return items.isEmpty() && tags.isEmpty();
    }

    /** Whether excess is destroyed: only an allow list with something on it can void, never a block list. */
    public boolean voids() {
        return voidExcess && whitelist && !isEmpty();
    }

    public boolean listed(ItemResource resource) {
        return listed(items.getItems(), exact, tags, resource);
    }

    /** Fluids go by a fluid marker or the fluid inside a listed container (a lava bucket lists lava). */
    public boolean listed(FluidResource resource) {
        return listed(items.getItems(), exact, tags, resource);
    }

    /** Whether ghost {@code items} (ignoring fluid markers) or {@code tags} list an item; {@code exact} also compares components. */
    public static boolean listed(java.util.List<ItemStack> items, boolean exact, TagFilter tags, ItemResource resource) {
        if (resource.isEmpty()) return false;
        if (tags.matches(resource)) return true;
        for (ItemStack f : items) {
            if (f.isEmpty() || GhostFluid.isFluid(f) || dev.ironvault.crafting.GhostChemical.isChemical(f)) continue;
            if (exact ? resource.equals(ItemResource.of(f)) : resource.is(f.getItem())) return true;
        }
        return false;
    }

    /** Whether a fluid marker, the fluid in a listed container, or {@code tags} list a fluid. */
    public static boolean listed(java.util.List<ItemStack> items, boolean exact, TagFilter tags, FluidResource resource) {
        if (resource.isEmpty()) return false;
        if (tags.matches(resource)) return true;
        for (ItemStack f : items) {
            if (f.isEmpty()) continue;
            FluidResource fluid = GhostFluid.isFluid(f) ? GhostFluid.resource(f) : Fluids.contained(f);
            if (fluid.isEmpty()) continue;
            if (exact ? resource.equals(fluid) : resource.getFluid().isSame(fluid.getFluid())) return true;
        }
        return false;
    }

    public boolean accepts(ItemResource resource) {
        return isEmpty() || whitelist == listed(resource);
    }

    public boolean accepts(FluidResource resource) {
        return isEmpty() || whitelist == listed(resource);
    }

    public boolean accepts(ChemicalResource resource) {
        return isEmpty() || whitelist == listed(resource);
    }

    public boolean listed(ChemicalResource resource) {
        return listed(items.getItems(), exact, tags, resource);
    }

    /** Whether a chemical marker, the chemical in a listed Mekanism tank, or {@code tags} list a chemical. */
    public static boolean listed(java.util.List<ItemStack> items, boolean exact, TagFilter tags, ChemicalResource resource) {
        if (resource.isEmpty()) return false;
        if (tags.matches(resource)) return true;
        for (ItemStack f : items) {
            if (f.isEmpty()) continue;
            ChemicalResource listed = dev.ironvault.crafting.GhostChemical.isChemical(f) ? dev.ironvault.crafting.GhostChemical.resource(f) : Chemicals.contained(f);
            if (resource.equals(listed)) return true;
        }
        return false;
    }

    public void save(ValueOutput output) {
        if (!items.isEmpty()) ContainerHelper.saveAllItems(output.child("filter"), items.getItems());
        if (!whitelist) output.putBoolean("whitelist", false);
        if (exact) output.putBoolean("exact", true);
        if (voidExcess) output.putBoolean("void", true);
        if (!tags.text().isEmpty()) output.putString("tags", tags.text());
    }

    public void load(ValueInput input) {
        items.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), items.getItems());
        whitelist = input.getBooleanOr("whitelist", true);
        exact = input.getBooleanOr("exact", false);
        voidExcess = input.getBooleanOr("void", false);
        tags = TagFilter.parse(input.getStringOr("tags", ""));
    }
}
