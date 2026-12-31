package dev.ironvault.compat;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.packet.CraftingTransferPayload;
import dev.ironvault.packet.GridEntry;
import dev.ironvault.packet.PatternTransferPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Filling a terminal's grid from a recipe shown in a recipe viewer. JEI and REI both turn their recipe
 * slots into {@link SlotOptions} and call these, so the two behave the same. Client side only.
 */
public final class RecipeTransfer {
    /** At most this many alternatives are looked at for one slot. */
    private static final int MAX_OPTIONS = 64;

    /**
     * One recipe slot: the items it accepts, the one the viewer shows first, and, for a slot that holds
     * no item, its fluid (or {@link FluidStack#EMPTY}).
     */
    public record SlotOptions(List<ItemStack> items, FluidStack fluid, ItemStack chemical) {
        public static final SlotOptions EMPTY = new SlotOptions(List.of(), FluidStack.EMPTY);

        public SlotOptions(List<ItemStack> items, FluidStack fluid) {
            this(items, fluid, ItemStack.EMPTY);
        }

        public SlotOptions {
            items = items.stream().filter(s -> !s.isEmpty()).limit(MAX_OPTIONS).map(ItemStack::copy).toList();
        }

        public boolean isEmpty() {
            return items.isEmpty() && fluid.isEmpty();
        }
    }

    private RecipeTransfer() {
    }

    /** Why the terminal can't take a recipe now, or null if it can. */
    public static @Nullable Component networkProblem(GridMenu menu) {
        return menu.isClientConnected() && menu.isClientPowered() ? null : Component.translatable("jei.ironvault.no_network");
    }

    /**
     * How a recipe viewer tells whether an item it shows for a slot (a new jetpack, a new helmet) and an item the player
     * has (a charged jetpack, a worn or enchanted helmet) are the same kind of item for a recipe.
     */
    @FunctionalInterface
    public interface SameKind {
        boolean test(ItemStack shown, ItemStack held);
    }

    /** As {@link #craftingTerminal(CraftingTerminalMenu, Player, List, boolean, SameKind)}, matching items exactly. */
    public static List<Integer> craftingTerminal(CraftingTerminalMenu menu, Player player, List<SlotOptions> grid, boolean send) {
        return craftingTerminal(menu, player, grid, send, null);
    }

    /**
     * The Crafting Terminal's 3x3 grid, filled from the network and the player's inventory. Each slot takes an item that
     * matches one the viewer shows exactly; failing that, with {@code sameKind}, any item the viewer counts as the same
     * kind (a used one: charged, worn, enchanted or renamed), which then goes first in that slot's list so the server
     * takes that very item. A new item is used before a used one when both are there.
     *
     * @param grid nine slots in grid order (blank ones empty)
     * @param send whether to fill the grid now, or only check
     * @param sameKind the viewer's rule for "the same item for a recipe", or null to match exactly only
     * @return the indexes of slots nothing available can fill; when there are any, nothing is sent
     */
    public static List<Integer> craftingTerminal(CraftingTerminalMenu menu, Player player, List<SlotOptions> grid, boolean send,
                                                 @Nullable SameKind sameKind) {
        GridFill fill = planGrid(menu, player, grid, sameKind);
        if (fill.missing().isEmpty() && send) sendGrid(menu, fill);
        return fill.missing();
    }

    /**
     * The Crafting Terminal's grid worked out for a recipe: what each slot gets (the item known to be available first),
     * the slots nothing available fills, and, of those, the item the network can craft for each.
     */
    public record GridFill(List<List<ItemStack>> options, List<Integer> missing, Map<Integer, ItemResource> craftable) {
        /** Missing slots the network can't craft for either. */
        public List<Integer> uncraftable() {
            return missing.stream().filter(i -> !craftable.containsKey(i)).toList();
        }

        /** How many of each missing item to craft: one per slot it's missing from, in grid order. */
        public Map<ItemResource, Integer> toCraft() {
            Map<ItemResource, Integer> counts = new LinkedHashMap<>();
            for (int i : missing) {
                ItemResource res = craftable.get(i);
                if (res != null) counts.merge(res, 1, Integer::sum);
            }
            return counts;
        }
    }

    /** Fills the grid with what {@code fill} found; slots it found nothing for are left empty. */
    public static void sendGrid(CraftingTerminalMenu menu, GridFill fill) {
        if (fill.options().size() > 9) return;
        List<List<ItemStack>> options = new ArrayList<>(fill.options());
        for (int i : fill.missing()) options.set(i, List.of());
        ClientPacketDistributor.sendToServer(new CraftingTransferPayload(menu.containerId, options));
    }

    /** As {@link #craftingTerminal}, without sending: see {@link GridFill}. */
    public static GridFill planGrid(CraftingTerminalMenu menu, Player player, List<SlotOptions> grid, @Nullable SameKind sameKind) {
        // Everything the player could use: network contents, their inventory, and what is already in the grid.
        Map<ItemResource, Long> available = new LinkedHashMap<>();
        for (GridEntry e : menu.getClientEntries()) available.merge(e.resource(), e.amount(), Long::sum);
        for (int i = 0; i < 36; i++) addStack(available, player.getInventory().getItem(i));
        for (int i = 1; i <= 9; i++) addStack(available, menu.getSlot(i).getItem());
        // What's available by item, for the second pass (built only if a slot needs it)
        Map<net.minecraft.world.item.Item, List<ItemResource>> byItem = null;

        List<List<ItemStack>> options = new ArrayList<>();
        List<Integer> missing = new ArrayList<>();
        for (int index = 0; index < grid.size(); index++) {
            List<ItemStack> stacks = grid.get(index).items();
            if (stacks.isEmpty()) {
                options.add(List.of());
                continue;
            }
            ItemStack chosen = null;
            for (ItemStack s : stacks) {
                ItemResource res = ItemResource.of(s);
                long have = available.getOrDefault(res, 0L);
                if (have > 0) {
                    available.put(res, have - 1);
                    chosen = s;
                    break;
                }
            }
            if (chosen == null && sameKind != null) {
                // A used item of the same kind: its own stack, components and all, so the server takes exactly it
                if (byItem == null) byItem = byItem(available);
                chosen = sameKindAvailable(stacks, available, byItem, sameKind);
            }
            if (chosen == null) {
                missing.add(index);
                options.add(stacks);
            } else {
                // Put the item we know is available first, so the server takes that one.
                List<ItemStack> ordered = new ArrayList<>(Math.min(stacks.size() + 1, MAX_OPTIONS));
                ordered.add(chosen);
                for (ItemStack s : stacks) {
                    if (ordered.size() >= MAX_OPTIONS) break;
                    if (s != chosen) ordered.add(s);
                }
                options.add(ordered);
            }
        }
        // For a missing slot, the first item it accepts that the network has a pattern for
        Map<Integer, ItemResource> craftable = new LinkedHashMap<>();
        Set<net.neoforged.neoforge.transfer.resource.Resource> craftables = menu.getClientCraftables();
        for (int index : missing) {
            for (ItemStack s : grid.get(index).items()) {
                ItemResource res = ItemResource.of(s);
                if (craftables.contains(res)) {
                    craftable.put(index, res);
                    break;
                }
            }
        }
        return new GridFill(options, missing, craftable);
    }

    private static Map<net.minecraft.world.item.Item, List<ItemResource>> byItem(Map<ItemResource, Long> available) {
        Map<net.minecraft.world.item.Item, List<ItemResource>> map = new HashMap<>();
        for (ItemResource res : available.keySet()) map.computeIfAbsent(res.getItem(), k -> new ArrayList<>()).add(res);
        return map;
    }

    /**
     * An available item the viewer counts as the same kind as one of {@code shown}, taken out of {@code available};
     * null if there is none. Only items of the same item type are looked at.
     */
    private static @Nullable ItemStack sameKindAvailable(List<ItemStack> shown, Map<ItemResource, Long> available,
                                                         Map<net.minecraft.world.item.Item, List<ItemResource>> byItem, SameKind sameKind) {
        for (ItemStack s : shown) {
            List<ItemResource> candidates = byItem.get(s.getItem());
            if (candidates == null) continue;
            for (ItemResource res : candidates) {
                long have = available.getOrDefault(res, 0L);
                if (have <= 0) continue;
                ItemStack held = res.toStack(1);
                if (!sameKind.test(s, held)) continue;
                available.put(res, have - 1);
                return held;
            }
        }
        return null;
    }

    /**
     * A crafting recipe into the Pattern Encoding Terminal: the exact grid, one item per slot. Nothing is
     * needed in storage. Returns false if the recipe has more slots than the grid.
     */
    public static boolean patternCrafting(PatternTerminalMenu menu, List<SlotOptions> grid, boolean send) {
        if (grid.size() > PatternData.INPUTS) return false;
        if (!send) return true;
        Set<ItemResource> stored = stored(menu);
        List<ItemStack> inputs = new ArrayList<>();
        // The other items the viewer shows for each slot, in case the first choice makes no recipe (the server checks)
        List<List<ItemStack>> alternatives = new ArrayList<>();
        for (SlotOptions slot : grid) {
            ItemStack s = choose(slot, stored);
            inputs.add(GhostFluid.isFluid(s) || dev.ironvault.crafting.GhostChemical.isChemical(s) ? ItemStack.EMPTY : s.copyWithCount(1));
            List<ItemStack> others = new ArrayList<>();
            for (ItemStack o : slot.items()) {
                if (others.size() >= PatternTransferPayload.MAX_ALTERNATIVES) break;
                if (!ItemStack.isSameItemSameComponents(o, s)) others.add(o.copyWithCount(1));
            }
            alternatives.add(others);
        }
        while (inputs.size() < PatternData.INPUTS) inputs.add(ItemStack.EMPTY);
        while (alternatives.size() < PatternData.INPUTS) alternatives.add(List.of());
        ClientPacketDistributor.sendToServer(new PatternTransferPayload(menu.containerId, false, inputs, List.of(), alternatives));
        return true;
    }

    /**
     * Any other recipe into the Pattern Encoding Terminal, as a processing pattern: item and fluid inputs
     * and outputs with their amounts. A recipe shown with exactly nine input slots is a 3x3 grid (a machine's
     * crafting grid, blank slots included): its slots keep their places, input slot {@code k} becoming pattern
     * input {@code k}, so a Pattern Provider can lay it out the same way in a machine that keeps the layout.
     * Otherwise equal inputs are added together.
     *
     * @return why it can't be encoded, or null when it can (and was sent, if {@code send})
     */
    public static @Nullable Component patternProcessing(PatternTerminalMenu menu, List<SlotOptions> in, List<SlotOptions> out, boolean send) {
        return patternProcessing(menu, in, out, List.of(), send);
    }

    /** As above, with the machines the recipe is for (the viewer's crafting stations), so encode and upload finds its provider. */
    public static @Nullable Component patternProcessing(PatternTerminalMenu menu, List<SlotOptions> in, List<SlotOptions> out,
                                                        List<ItemStack> machines, boolean send) {
        Set<ItemResource> stored = stored(menu);
        List<ItemStack> inputs = in.size() == PatternData.INPUTS ? inPlace(in, stored) : merge(in, stored);
        List<ItemStack> outputs = merge(out, stored);
        if (inputs.stream().allMatch(ItemStack::isEmpty) || outputs.isEmpty()) return Component.translatable("jei.ironvault.pattern.no_items");
        if (inputs.size() > PatternData.INPUTS) {
            return Component.translatable("jei.ironvault.pattern.too_many_inputs", PatternData.INPUTS);
        }
        if (send) {
            ClientPacketDistributor.sendToServer(new PatternTransferPayload(menu.containerId,
                    dev.ironvault.crafting.PatternEncoder.Mode.PROCESSING.ordinal(), inputs,
                    outputs.subList(0, Math.min(outputs.size(), PatternData.OUTPUTS)), List.of(),
                    machines.subList(0, Math.min(machines.size(), PatternTransferPayload.MAX_MACHINES))));
        }
        return null;
    }

    /**
     * A stonecutter recipe (one input, its result) or a smithing recipe (template, base and addition, in that order)
     * into the Pattern Encoding Terminal, in that mode. The result is worked out again on the server; a stonecutter
     * recipe's result picks which of the stonecutter's results the pattern makes.
     *
     * @return why it can't be encoded, or null when it can (and was sent, if {@code send})
     */
    public static @Nullable Component patternSingle(PatternTerminalMenu menu, dev.ironvault.crafting.PatternEncoder.Mode mode,
                                                    List<SlotOptions> in, List<SlotOptions> out, boolean send) {
        Set<ItemResource> stored = stored(menu);
        List<ItemStack> inputs = new ArrayList<>();
        for (SlotOptions slot : in) {
            if (inputs.size() >= mode.inputSlots()) break;
            ItemStack s = slot.items().isEmpty() ? ItemStack.EMPTY : choose(slot, stored).copyWithCount(1);
            inputs.add(s);
        }
        List<ItemStack> outputs = merge(out, stored);
        if (inputs.stream().allMatch(ItemStack::isEmpty) || outputs.isEmpty()) return Component.translatable("jei.ironvault.pattern.no_items");
        if (send) {
            ClientPacketDistributor.sendToServer(new PatternTransferPayload(menu.containerId, mode, inputs, List.of(outputs.getFirst())));
        }
        return null;
    }

    /**
     * For one slot, the shown item, or an alternative the network has if there is one. A slot that only
     * holds fluid gives its fluid as a {@link GhostFluid} marker stack.
     */
    private static ItemStack choose(SlotOptions slot, Set<ItemResource> stored) {
        if (slot.items().isEmpty()) return slot.chemical().isEmpty() ? GhostFluid.stack(slot.fluid()) : slot.chemical().copy();
        ItemStack shown = slot.items().getFirst();
        if (stored.contains(ItemResource.of(shown))) return shown.copy();
        for (ItemStack s : slot.items()) {
            if (stored.contains(ItemResource.of(s))) return s.copyWithCount(shown.getCount());
        }
        return shown.copy();
    }

    private static Set<ItemResource> stored(GridMenu menu) {
        Set<ItemResource> set = new HashSet<>();
        for (GridEntry e : menu.getClientEntries()) set.add(e.resource());
        return set;
    }

    /** The items and fluids of some slots, one per slot in the same order, blank slots kept as empty stacks. */
    private static List<ItemStack> inPlace(List<SlotOptions> slots, Set<ItemResource> stored) {
        List<ItemStack> list = new ArrayList<>(slots.size());
        for (SlotOptions slot : slots) list.add(choose(slot, stored));
        return list;
    }

    /**
     * The items and fluids of some slots (fluids as {@link GhostFluid} marker stacks), with equal ones added
     * together. Slots holding neither are left out.
     */
    private static List<ItemStack> merge(List<SlotOptions> slots, Set<ItemResource> stored) {
        List<ItemStack> list = new ArrayList<>();
        for (SlotOptions slot : slots) {
            ItemStack s = choose(slot, stored);
            if (s.isEmpty()) continue;
            FluidStack fluid = GhostFluid.fluid(s);
            boolean added = false;
            for (int i = 0; i < list.size() && !added; i++) {
                ItemStack existing = list.get(i);
                FluidStack had = GhostFluid.fluid(existing);
                var chemical = dev.ironvault.crafting.GhostChemical.resource(s);
                if (!chemical.isEmpty() && chemical.equals(dev.ironvault.crafting.GhostChemical.resource(existing))) {
                    list.set(i, dev.ironvault.crafting.GhostChemical.stack(chemical,
                            dev.ironvault.crafting.GhostChemical.amount(existing) + dev.ironvault.crafting.GhostChemical.amount(s)));
                    added = true;
                } else if (!fluid.isEmpty() && FluidStack.isSameFluidSameComponents(had, fluid)) {
                    list.set(i, GhostFluid.stack(FluidResource.of(had), had.getAmount() + fluid.getAmount()));
                    added = true;
                } else if (fluid.isEmpty() && had.isEmpty() && ItemStack.isSameItemSameComponents(existing, s)) {
                    existing.grow(s.getCount());
                    added = true;
                }
            }
            if (!added) list.add(s);
        }
        return list;
    }

    private static void addStack(Map<ItemResource, Long> map, ItemStack stack) {
        if (!stack.isEmpty()) map.merge(ItemResource.of(stack), (long) stack.getCount(), Long::sum);
    }
}
