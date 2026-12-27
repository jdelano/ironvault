package dev.ironvault.menu;

import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.PatternProviderPart;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.PatternItem;
import dev.ironvault.crafting.PatternProviderBlockEntity;
import dev.ironvault.crafting.PatternProviderLogic;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/**
 * Nine pattern slots on the network, as a Pattern Access screen shows them: a name (the machine a provider feeds,
 * where there is one), an icon, where it is, which kind of pattern it takes, and the slots. A machine with more
 * slots (an Advanced Autocrafter) is one holder per row of nine, {@code row} counting from 0, shown together as one
 * grid under one name. On the server the slots are the holder's own (guarded against the holder going away); on the
 * client they are a copy kept in step by the menu.
 */
public record PatternHolder(Component name, ItemStack icon, BlockPos pos, boolean processing, Container patterns, int row,
                            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
    public static final int SLOTS = 9;

    public PatternHolder(Component name, ItemStack icon, BlockPos pos, boolean processing, Container patterns) {
        this(name, icon, pos, processing, patterns, 0, net.minecraft.world.level.Level.OVERWORLD);
    }

    public PatternHolder(Component name, ItemStack icon, BlockPos pos, boolean processing, Container patterns, int row) {
        this(name, icon, pos, processing, patterns, row, net.minecraft.world.level.Level.OVERWORLD);
    }

    /** Whether this is a further row of the machine in the holder before it. */
    public boolean continued() {
        return row > 0;
    }

    /** Whether a pattern fits this holder: crafting patterns in Autocrafters, processing patterns in providers. */
    public boolean accepts(ItemStack stack) {
        var data = PatternItem.data(stack);
        return data != null && data.processing() == processing;
    }

    /** Every pattern holder on the network: Autocrafters first, then providers, each group ordered by position. */
    public static List<PatternHolder> collect(@Nullable StorageNetwork network) {
        if (network == null) return List.of();
        List<PatternHolder> crafters = new ArrayList<>();
        List<PatternHolder> providers = new ArrayList<>();
        for (var be : network.blockEntities()) {
            if (!(be.getLevel() instanceof ServerLevel level)) continue;
            BlockPos pos = be.getBlockPos();
            if (be instanceof AutocrafterBlockEntity crafter) {
                // An Advanced Autocrafter is one holder per row in use, shown together under its name
                Component name = be.getBlockState().getBlock().getName();
                ItemStack icon = new ItemStack(crafter.isAdvanced() ? ModItems.ADVANCED_AUTOCRAFTER.get() : ModItems.AUTOCRAFTER.get());
                int rows = crafter.unlockedPatterns() / SLOTS;
                for (int row = 0; row < rows; row++) {
                    crafters.add(new PatternHolder(name, icon, pos, false,
                            guard(crafter.getPatterns(), row * SLOTS, () -> !crafter.isRemoved() && level.getBlockEntity(pos) == crafter), row,
                            level.dimension()));
                }
            } else if (be instanceof PatternProviderBlockEntity provider) {
                Component machine = null;
                for (Direction dir : Direction.values()) {
                    machine = machineName(level, pos.relative(dir));
                    if (machine != null) break;
                }
                providers.addAll(provider(level, machine, new ItemStack(provider.isAdvanced() ? ModItems.ADVANCED_PATTERN_PROVIDER.get()
                        : ModItems.PATTERN_PROVIDER.get()), pos, provider.logic(),
                        () -> !provider.isRemoved() && level.getBlockEntity(pos) == provider, be.getBlockState().getBlock().getName()));
            } else if (be instanceof CableBusBlockEntity bus) {
                for (Map.Entry<Direction, Part> e : bus.parts().entrySet()) {
                    if (!(e.getValue() instanceof PatternProviderPart part)) continue;
                    Direction side = e.getKey();
                    boolean advanced = part.logic().advanced();
                    providers.addAll(provider(level, machineName(level, pos.relative(side)), new ItemStack(advanced ? ModItems.SLIM_ADVANCED_PATTERN_PROVIDER.get()
                                    : ModItems.SLIM_PATTERN_PROVIDER.get()), pos, part.logic(), () -> !bus.isRemoved() && bus.getPart(side) == part,
                            Component.translatable(advanced ? "item.ironvault.slim_advanced_pattern_provider" : "item.ironvault.slim_pattern_provider")));
                }
            }
        }
        Comparator<PatternHolder> byPos = Comparator.comparing(PatternHolder::pos).thenComparingInt(PatternHolder::row);
        crafters.sort(byPos);
        providers.sort(Comparator.comparing((PatternHolder h) -> h.name().getString()).thenComparing(byPos));
        List<PatternHolder> all = new ArrayList<>(crafters);
        all.addAll(providers);
        return all;
    }

    /** A provider's rows of nine patterns (four for an Advanced Pattern Provider), shown together under one name. */
    private static List<PatternHolder> provider(ServerLevel level, @Nullable Component machine, ItemStack icon, BlockPos pos, PatternProviderLogic logic,
                                                BooleanSupplier valid, Component fallback) {
        List<PatternHolder> rows = new ArrayList<>();
        for (int row = 0; row < logic.unlockedPatterns() / SLOTS; row++) {
            rows.add(new PatternHolder(machine == null ? fallback : machine, icon, pos, true, guard(logic.patterns(), row * SLOTS, valid), row,
                    level.dimension()));
        }
        return rows;
    }

    /**
     * The name of the machine at a position: a block with an item handler on some face that isn't part of the
     * network. Null if there is none (so a provider on the ground isn't named after the dirt under it).
     */
    public static @Nullable Component machineName(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof NetworkBlock) return null;
        if (level.getCapability(Capabilities.Item.BLOCK, pos, null) == null) {
            boolean any = false;
            for (Direction face : Direction.values()) {
                if (level.getCapability(Capabilities.Item.BLOCK, pos, face) != null) {
                    any = true;
                    break;
                }
            }
            if (!any) return null;
        }
        return state.getBlock().getName();
    }

    public static void write(RegistryFriendlyByteBuf buf, List<PatternHolder> holders) {
        buf.writeVarInt(holders.size());
        for (PatternHolder h : holders) {
            ComponentSerialization.STREAM_CODEC.encode(buf, h.name());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, h.icon());
            buf.writeBlockPos(h.pos());
            buf.writeBoolean(h.processing());
            buf.writeVarInt(h.row());
            buf.writeResourceKey(h.dimension());
        }
    }

    /** The client's copy of the holders a server menu was made with: same order, empty slots for the menu to fill. */
    public static List<PatternHolder> read(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<PatternHolder> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Component name = ComponentSerialization.STREAM_CODEC.decode(buf);
            ItemStack icon = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            BlockPos pos = buf.readBlockPos();
            boolean processing = buf.readBoolean();
            int row = buf.readVarInt();
            var dimension = buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
            list.add(new PatternHolder(name, icon, pos, processing, new SimpleContainer(SLOTS), row, dimension));
        }
        return list;
    }

    private static Container guard(Container inner, int offset, BooleanSupplier valid) {
        return new GuardedContainer(inner, offset, valid);
    }

    /**
     * A holder's nine pattern slots (from {@code offset} on in its container), reached from afar: once the holder
     * is broken or removed it reads as empty and takes nothing, so a pattern can't be put into something that
     * no longer exists.
     */
    private record GuardedContainer(Container inner, int offset, BooleanSupplier valid) implements Container {
        @Override
        public int getContainerSize() {
            return SLOTS;
        }

        @Override
        public boolean isEmpty() {
            if (!valid.getAsBoolean()) return true;
            for (int i = 0; i < SLOTS; i++) {
                if (!inner.getItem(offset + i).isEmpty()) return false;
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return valid.getAsBoolean() ? inner.getItem(offset + slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return valid.getAsBoolean() ? inner.removeItem(offset + slot, count) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return valid.getAsBoolean() ? inner.removeItemNoUpdate(offset + slot) : ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (valid.getAsBoolean()) inner.setItem(offset + slot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            if (valid.getAsBoolean()) inner.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return valid.getAsBoolean();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return valid.getAsBoolean() && inner.canPlaceItem(offset + slot, stack);
        }

        @Override
        public void clearContent() {
        }
    }
}
