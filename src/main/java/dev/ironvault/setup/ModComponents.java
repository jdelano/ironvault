package dev.ironvault.setup;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.Ironvault;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Ironvault.MODID);

    /** Fill level shown in a disk's tooltip. Refreshed by the drive holding it. */
    public record DiskUsage(long used, int types) {
        public static final Codec<DiskUsage> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("used").forGetter(DiskUsage::used),
                Codec.INT.fieldOf("types").forGetter(DiskUsage::types)
        ).apply(i, DiskUsage::new));
        public static final StreamCodec<ByteBuf, DiskUsage> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, DiskUsage::used, ByteBufCodecs.VAR_INT, DiskUsage::types, DiskUsage::new);
    }

    /** Key into {@link dev.ironvault.storage.DiskSavedData}. */
    public static final Supplier<DataComponentType<UUID>> DISK_ID = COMPONENTS.registerComponentType("disk_id",
            b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    public static final Supplier<DataComponentType<DiskUsage>> DISK_USAGE = COMPONENTS.registerComponentType("disk_usage",
            b -> b.persistent(DiskUsage.CODEC).networkSynchronized(DiskUsage.STREAM_CODEC));

    /** A broken device's settings (a drive's filter and priority, a provider's Blocking), put back when it's placed. */
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.CustomData>> DEVICE_SETTINGS =
            COMPONENTS.registerComponentType("device_settings", b -> b.persistent(net.minecraft.world.item.component.CustomData.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC));

    /** The network block a Wireless Terminal is bound to. */
    /** The block whose network a Network Visualizer shows. */
    public static final Supplier<DataComponentType<GlobalPos>> VISUALIZED_NETWORK = COMPONENTS.registerComponentType("visualized_network",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));
    public static final Supplier<DataComponentType<GlobalPos>> WIRELESS_LINK = COMPONENTS.registerComponentType("wireless_link",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /** Upgrade cards installed in a wireless terminal. */
    public static final Supplier<DataComponentType<ItemContainerContents>> UPGRADES = COMPONENTS.registerComponentType("upgrades",
            b -> b.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));

    /** A wireless terminal's Magnet Card mode: 0 off, 1 into the inventory, 2 into the network. */
    public static final Supplier<DataComponentType<Integer>> MAGNET_MODE = COMPONENTS.registerComponentType("magnet_mode",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What a wireless terminal's Auto-stock Card keeps in the player's inventory. */
    public static final Supplier<DataComponentType<dev.ironvault.item.AutoStockList>> AUTO_STOCK = COMPONENTS.registerComponentType("auto_stock",
            b -> b.persistent(dev.ironvault.item.AutoStockList.CODEC).networkSynchronized(dev.ironvault.item.AutoStockList.STREAM_CODEC));

    /** The tab a wireless terminal with a Universal Card shows. */
    public static final Supplier<DataComponentType<dev.ironvault.menu.TerminalKind>> TERMINAL_TAB = COMPONENTS.registerComponentType("terminal_tab",
            b -> b.persistent(dev.ironvault.menu.TerminalKind.CODEC).networkSynchronized(
                    ByteBufCodecs.idMapper(i -> dev.ironvault.menu.TerminalKind.values()[i], dev.ironvault.menu.TerminalKind::ordinal)));

    /** A wireless terminal's pattern encoder (grid and pattern slots), for its Pattern Encoding tab. */
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.CustomData>> ENCODER = COMPONENTS.registerComponentType("encoder",
            b -> b.persistent(net.minecraft.world.item.component.CustomData.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC));

    /** The block a facade looks like. */
    public static final Supplier<DataComponentType<net.minecraft.world.level.block.state.BlockState>> FACADE_STATE = COMPONENTS.registerComponentType("facade_state",
            b -> b.persistent(net.minecraft.world.level.block.state.BlockState.CODEC)
                    .networkSynchronized(ByteBufCodecs.idMapper(net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY)));

    /** The recipe stored on an encoded pattern. */
    public static final Supplier<DataComponentType<dev.ironvault.crafting.PatternData>> PATTERN = COMPONENTS.registerComponentType("pattern",
            b -> b.persistent(dev.ironvault.crafting.PatternData.CODEC).networkSynchronized(dev.ironvault.crafting.PatternData.STREAM_CODEC));

    /** A fluid and amount in a Pattern Encoding Terminal's ghost grid. */
    public static final Supplier<DataComponentType<dev.ironvault.crafting.GhostFluid>> GHOST_FLUID = COMPONENTS.registerComponentType("ghost_fluid",
            b -> b.persistent(dev.ironvault.crafting.GhostFluid.CODEC).networkSynchronized(dev.ironvault.crafting.GhostFluid.STREAM_CODEC));

    /** A Mekanism chemical and amount in a ghost slot. */
    public static final Supplier<DataComponentType<dev.ironvault.crafting.GhostChemical>> GHOST_CHEMICAL = COMPONENTS.registerComponentType("ghost_chemical",
            b -> b.persistent(dev.ironvault.crafting.GhostChemical.CODEC).networkSynchronized(dev.ironvault.crafting.GhostChemical.STREAM_CODEC));

    /** A disk's own filter, set in a Disk Workbench. */
    public static final Supplier<DataComponentType<dev.ironvault.storage.DiskFilter>> DISK_FILTER = COMPONENTS.registerComponentType("disk_filter",
            b -> b.persistent(dev.ironvault.storage.DiskFilter.CODEC).networkSynchronized(dev.ironvault.storage.DiskFilter.STREAM_CODEC));

    private ModComponents() {
    }
}
