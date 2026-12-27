package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.setup.ModComponents;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * A disk's own filter, set in a Disk Workbench and carried on the disk item, so it goes wherever the disk goes: up to
 * {@value #SLOTS} listed items or fluids plus tag and mod terms, as an allow or block list, with Exact matching. In an
 * Advanced Disk Drive both filters apply: the disk only takes what the drive's filter and its own both let in. An allow
 * list also makes the disk the first place its listed items go, ahead of other disks, as a disk already holding an
 * item is.
 */
public final class DiskFilter {
    public static final int SLOTS = 18;
    public static final DiskFilter NONE = new DiskFilter(List.of(), true, false, "");

    public static final Codec<DiskFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(DiskFilter::items),
            Codec.BOOL.optionalFieldOf("whitelist", true).forGetter(DiskFilter::whitelist),
            Codec.BOOL.optionalFieldOf("exact", false).forGetter(DiskFilter::exact),
            Codec.STRING.optionalFieldOf("tags", "").forGetter(DiskFilter::tagText)
    ).apply(i, DiskFilter::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DiskFilter> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS)), DiskFilter::items,
            ByteBufCodecs.BOOL, DiskFilter::whitelist,
            ByteBufCodecs.BOOL, DiskFilter::exact,
            ByteBufCodecs.stringUtf8(TagFilter.MAX_LENGTH), DiskFilter::tagText,
            DiskFilter::new);

    private final List<ItemStack> items;
    private final boolean whitelist;
    private final boolean exact;
    private final TagFilter tags;

    public DiskFilter(List<ItemStack> items, boolean whitelist, boolean exact, String tags) {
        List<ItemStack> list = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = i < items.size() ? items.get(i) : ItemStack.EMPTY;
            list.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
        this.items = Collections.unmodifiableList(list);
        this.whitelist = whitelist;
        this.exact = exact;
        this.tags = TagFilter.parse(tags);
    }

    /** The disk's filter (none if it has never been set). */
    public static DiskFilter of(ItemStack disk) {
        DiskFilter filter = disk.get(ModComponents.DISK_FILTER.get());
        return filter == null ? NONE : filter;
    }

    /** Sets a disk's filter; one with nothing set is removed from the disk. */
    public static void set(ItemStack disk, DiskFilter filter) {
        if (filter.isBlank()) disk.remove(ModComponents.DISK_FILTER.get());
        else disk.set(ModComponents.DISK_FILTER.get(), filter);
    }

    /** Exactly {@value #SLOTS} ghost stacks (empty where nothing is listed). */
    public List<ItemStack> items() {
        return items;
    }

    public boolean whitelist() {
        return whitelist;
    }

    public boolean exact() {
        return exact;
    }

    public TagFilter tags() {
        return tags;
    }

    public String tagText() {
        return tags.text();
    }

    /** How many slots list something. */
    public int count() {
        int n = 0;
        for (ItemStack s : items) if (!s.isEmpty()) n++;
        return n;
    }

    /** Nothing listed: no slot and no usable tag or mod term. Such a filter lets everything in. */
    public boolean isEmpty() {
        return count() == 0 && tags.isEmpty();
    }

    /** Nothing set at all, not even a mode, so the disk needs no filter on it. */
    private boolean isBlank() {
        return count() == 0 && tags.text().isEmpty() && whitelist && !exact;
    }

    public boolean listed(ItemResource resource) {
        return StorageFilter.listed(items, exact, tags, resource);
    }

    public boolean listed(FluidResource resource) {
        return StorageFilter.listed(items, exact, tags, resource);
    }

    public boolean listed(ChemicalResource resource) {
        return StorageFilter.listed(items, exact, tags, resource);
    }

    public boolean listed(Resource resource) {
        if (resource instanceof ChemicalResource chemical) return listed(chemical);
        return resource instanceof FluidResource fluid ? listed(fluid) : resource instanceof ItemResource item && listed(item);
    }

    public boolean accepts(Resource resource) {
        return isEmpty() || whitelist == listed(resource);
    }

    /** An allow list that lists the resource: the disk is where it belongs. */
    public boolean prefers(Resource resource) {
        return whitelist && !isEmpty() && listed(resource);
    }

    public DiskFilter withSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOTS) return this;
        List<ItemStack> list = new ArrayList<>(items);
        list.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        return new DiskFilter(list, whitelist, exact, tags.text());
    }

    public DiskFilter withWhitelist(boolean value) {
        return new DiskFilter(items, value, exact, tags.text());
    }

    public DiskFilter withExact(boolean value) {
        return new DiskFilter(items, whitelist, value, tags.text());
    }

    public DiskFilter withTags(String text) {
        return new DiskFilter(items, whitelist, exact, text);
    }

    /** Clears the listed slots and terms; the mode and Exact stay. */
    public DiskFilter cleared() {
        return new DiskFilter(List.of(), whitelist, exact, "");
    }

    /** An allow list of what the disk holds (the first {@value #SLOTS} kinds), keeping the tag and mod terms. */
    public DiskFilter fromContents(List<ItemStack> ghosts) {
        return new DiskFilter(ghosts, true, exact, tags.text());
    }

    /** Ghost stacks for a disk's contents, items first, as many as fit in the filter. */
    public static List<ItemStack> ghosts(Map<? extends Resource, Long> contents) {
        List<ItemStack> out = new ArrayList<>();
        for (Resource r : contents.keySet()) {
            if (out.size() >= SLOTS) break;
            if (r instanceof ItemResource item) out.add(item.toStack(1));
            else if (r instanceof FluidResource fluid) out.add(dev.ironvault.crafting.GhostFluid.stack(fluid, 1000));
            else if (r instanceof ChemicalResource chemical) out.add(dev.ironvault.crafting.GhostChemical.stack(chemical, 1000));
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DiskFilter other) || whitelist != other.whitelist || exact != other.exact
                || !tags.text().equals(other.tags.text())) return false;
        for (int i = 0; i < SLOTS; i++) {
            if (!ItemStack.matches(items.get(i), other.items.get(i))) return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int h = Boolean.hashCode(whitelist) * 31 + Boolean.hashCode(exact);
        h = h * 31 + tags.text().hashCode();
        for (ItemStack s : items) h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s));
        return h;
    }
}
