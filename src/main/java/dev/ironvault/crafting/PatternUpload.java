package dev.ironvault.crafting;

import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.PatternProviderPart;
import dev.ironvault.menu.PatternHolder;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Encode and upload: where a newly encoded pattern can go on the network, and putting it there. Crafting, stonecutting
 * and smithing patterns go into an Autocrafter working for the network; processing patterns into a Pattern Provider,
 * preferably one beside the machine the recipe is for (the "machines" a recipe viewer names for it, a furnace for a
 * smelting recipe).
 */
public final class PatternUpload {
    private PatternUpload() {
    }

    /**
     * One place a pattern can go: an Autocrafter, or a Pattern Provider (block, or slim part on {@code side}), with how many
     * of its unlocked slots are free, and whether it's beside one of the recipe's machines.
     */
    public record Target(Component name, ItemStack icon, BlockPos pos, int side, boolean processing, int free, boolean matches,
                         Container slots, int unlocked) {

    }

    /** What the client shows of a target in the picker. */
    public record View(Component name, ItemStack icon, BlockPos pos, int side, int free, boolean matches) {
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC, View::name,
                ItemStack.OPTIONAL_STREAM_CODEC, View::icon,
                net.minecraft.core.BlockPos.STREAM_CODEC, View::pos,
                ByteBufCodecs.VAR_INT, View::side,
                ByteBufCodecs.VAR_INT, View::free,
                ByteBufCodecs.BOOL, View::matches,
                View::new);

        public static View of(Target t) {
            return new View(t.name(), t.icon(), t.pos(), t.side(), t.free(), t.matches());
        }
    }

    /** The machines a smelting pattern is for (the tree's furnace patterns). */
    public static final Set<Item> FURNACE = Set.of(Items.FURNACE);

    /**
     * Every place on the network that takes this kind of pattern (crafting kinds: Autocrafters working for the network;
     * processing: Pattern Providers), with free slots counted; providers beside one of {@code machines} first.
     */
    public static List<Target> targets(@Nullable StorageNetwork network, boolean processing, Collection<Item> machines) {
        List<Target> list = new ArrayList<>();
        if (network == null || !network.isPowered()) return list;
        for (var be : network.blockEntities()) {
            if (!(be.getLevel() instanceof ServerLevel level)) continue;
            BlockPos pos = be.getBlockPos();
            if (!processing && be instanceof AutocrafterBlockEntity crafter && !crafter.isStandalone()) {
                ItemStack icon = new ItemStack(crafter.isAdvanced() ? ModItems.ADVANCED_AUTOCRAFTER.get() : ModItems.AUTOCRAFTER.get());
                list.add(target(be.getBlockState().getBlock().getName(), icon, pos, -1, false, false, crafter.getPatterns(), crafter.unlockedPatterns()));
            } else if (processing && be instanceof PatternProviderBlockEntity provider) {
                list.add(provider(level, pos, -1, provider.logic(), machines, be.getBlockState().getBlock().getName(),
                        new ItemStack(provider.isAdvanced() ? ModItems.ADVANCED_PATTERN_PROVIDER.get() : ModItems.PATTERN_PROVIDER.get())));
            } else if (processing && be instanceof CableBusBlockEntity bus) {
                for (Map.Entry<Direction, Part> e : bus.parts().entrySet()) {
                    if (!(e.getValue() instanceof PatternProviderPart part)) continue;
                    boolean advanced = part.logic().advanced();
                    list.add(provider(level, pos, e.getKey().ordinal(), part.logic(), machines,
                            Component.translatable(advanced ? "item.ironvault.slim_advanced_pattern_provider" : "item.ironvault.slim_pattern_provider"),
                            new ItemStack(advanced ? ModItems.SLIM_ADVANCED_PATTERN_PROVIDER.get() : ModItems.SLIM_PATTERN_PROVIDER.get())));
                }
            }
        }
        list.sort(Comparator.comparing((Target t) -> !t.matches()).thenComparing(Target::pos).thenComparingInt(Target::side));
        return list;
    }

    private static Target target(Component name, ItemStack icon, BlockPos pos, int side, boolean processing, boolean matches,
                                 Container slots, int unlocked) {
        int free = 0;
        for (int i = 0; i < Math.min(unlocked, slots.getContainerSize()); i++) if (slots.getItem(i).isEmpty()) free++;
        return new Target(name, icon, pos, side, processing, free, matches, slots, unlocked);
    }

    /** A provider, named and pictured after the first machine it feeds; it matches if it feeds one of {@code machines}. */
    private static Target provider(ServerLevel level, BlockPos pos, int side, PatternProviderLogic logic, Collection<Item> machines,
                                   Component fallback, ItemStack providerIcon) {
        Component name = null;
        ItemStack icon = ItemStack.EMPTY;
        boolean matches = false;
        for (Direction dir : logic.machineSides()) {
            BlockPos at = pos.relative(dir);
            if (!level.isLoaded(at)) continue;
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.getBlock() instanceof NetworkBlock) continue;
            Item item = state.getBlock().asItem();
            boolean fits = machines.contains(item);
            Component machine = PatternHolder.machineName(level, at);
            if (machine == null && !fits) continue;
            if (name == null || fits && !matches) {
                name = machine != null ? machine : state.getBlock().getName();
                icon = new ItemStack(item);
            }
            matches |= fits;
        }
        if (name == null) {
            name = fallback;
            icon = providerIcon;
        }
        return target(name, icon.isEmpty() ? providerIcon : icon, pos, side, true, matches, logic.patterns(), logic.unlockedPatterns());
    }

    /**
     * Where a pattern goes without asking: the first Autocrafter with a free slot for a crafting kind, the first provider
     * beside one of its machines with a free slot for a processing pattern. Null if there is none.
     */
    public static @Nullable Target auto(List<Target> targets, boolean processing) {
        for (Target t : targets) {
            if (t.free() > 0 && (!processing || t.matches())) return t;
        }
        return null;
    }

    /** The same target with a different count of free slots (as patterns go in). */
    public static Target free(Target t, int free) {
        return new Target(t.name(), t.icon(), t.pos(), t.side(), t.processing(), free, t.matches(), t.slots(), t.unlocked());
    }

    /** Whether any target has a free slot. */
    public static boolean anyRoom(List<Target> targets) {
        for (Target t : targets) if (t.free() > 0) return true;
        return false;
    }

    /** Puts an encoded pattern into the first free unlocked slot of a target. Returns whether it went in. */
    public static boolean put(Target target, ItemStack pattern) {
        Container slots = target.slots();
        for (int i = 0; i < Math.min(target.unlocked(), slots.getContainerSize()); i++) {
            if (!slots.getItem(i).isEmpty()) continue;
            slots.setItem(i, pattern.copyWithCount(1));
            slots.setChanged();
            return true;
        }
        return false;
    }

    /** The target at a spot (as a player picked it from {@link View}s), worked out afresh, or null if it's gone. */
    public static @Nullable Target find(List<Target> targets, BlockPos pos, int side) {
        for (Target t : targets) if (t.pos().equals(pos) && t.side() == side) return t;
        return null;
    }

    /** The items of the machines a recipe viewer named, as a set. */
    public static Set<Item> machines(List<ItemStack> stacks) {
        Set<Item> set = new LinkedHashSet<>();
        for (ItemStack s : stacks) if (!s.isEmpty()) set.add(s.getItem());
        return set;
    }
}
