package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.block.DiskDriveBlock;
import dev.ironvault.bus.CableBusBlock;
import dev.ironvault.block.TerminalBlock;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.power.CoalGeneratorBlock;
import dev.ironvault.power.PowerCellBlock;
import dev.ironvault.power.SolarPanelBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Ironvault.MODID);

    private static BlockBehaviour.Properties machine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(1.5f, 6.0f).sound(SoundType.METAL);
    }

    // Ferrite: Iron Vault's ore, about as common as copper. Its tags are the shared c: ones, so another mod's ferrite works too.
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FERRITE_ORE = BLOCKS.registerBlock("ferrite_ore",
            net.minecraft.world.level.block.Block::new, p -> p.mapColor(MapColor.STONE)
                    .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(3.0f, 3.0f));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> DEEPSLATE_FERRITE_ORE = BLOCKS.registerBlock("deepslate_ferrite_ore",
            net.minecraft.world.level.block.Block::new, p -> p.mapColor(MapColor.DEEPSLATE)
                    .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(4.5f, 3.0f).sound(SoundType.DEEPSLATE));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> RAW_FERRITE_BLOCK = BLOCKS.registerBlock("raw_ferrite_block",
            net.minecraft.world.level.block.Block::new, p -> p.mapColor(MapColor.COLOR_GRAY)
                    .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(5.0f, 6.0f));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FERRITE_BLOCK = BLOCKS.registerBlock("ferrite_block",
            net.minecraft.world.level.block.Block::new, p -> p.mapColor(MapColor.COLOR_GRAY)
                    .instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.IRON_XYLOPHONE)
                    .requiresCorrectToolForDrops().strength(5.0f, 6.0f).sound(SoundType.METAL));

    /** Cable bus: cable core plus parts and facades. Drops are handled by the block entity (one item per piece). */
    public static final DeferredBlock<CableBusBlock> CABLE = BLOCKS.registerBlock("cable", CableBusBlock::new,
            // dynamicShape: the shape comes from the block entity (core, parts, facades), so it isn't cached per state;
            // that's what lets a ladder or torch hold on a facade
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.4f).sound(SoundType.COPPER).noOcclusion().noLootTable().dynamicShape());
    /** Day-one storage: one disk plus a built-in terminal, made from wood and copper. */
    public static final DeferredBlock<dev.ironvault.block.VaultChestBlock> VAULT_CHEST = BLOCKS.registerBlock("vault_chest",
            dev.ironvault.block.VaultChestBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD));
    public static final DeferredBlock<dev.ironvault.block.AntennaBlock> ANTENNA = BLOCKS.registerBlock("wireless_antenna",
            dev.ironvault.block.AntennaBlock::new, p -> machine(p).noOcclusion());
    /** The main network's end of a wireless link; Wireless Clients join its network from elsewhere. */
    public static final DeferredBlock<dev.ironvault.wireless.WirelessHubBlock> WIRELESS_HUB = BLOCKS.registerBlock("wireless_hub",
            dev.ironvault.wireless.WirelessHubBlock::new, ModBlocks::machine);
    public static final DeferredBlock<dev.ironvault.wireless.WirelessHubBlock> ADVANCED_WIRELESS_HUB = BLOCKS.registerBlock("advanced_wireless_hub",
            dev.ironvault.wireless.WirelessHubBlock::new, p -> machine(p).explosionResistance(1200f));
    public static final DeferredBlock<dev.ironvault.wireless.WirelessClientBlock> WIRELESS_CLIENT = BLOCKS.registerBlock("wireless_client",
            dev.ironvault.wireless.WirelessClientBlock::new, ModBlocks::machine);
    public static final DeferredBlock<dev.ironvault.wireless.WirelessClientBlock> ADVANCED_WIRELESS_CLIENT = BLOCKS.registerBlock("advanced_wireless_client",
            dev.ironvault.wireless.WirelessClientBlock::new, p -> machine(p).explosionResistance(1200f));
    public static final DeferredBlock<dev.ironvault.crafting.AutocrafterBlock> AUTOCRAFTER = BLOCKS.registerBlock("autocrafter",
            dev.ironvault.crafting.AutocrafterBlock::new, ModBlocks::machine);
    /** Faster, runs independent steps side by side, and has far more memory (see AutocrafterBlockEntity). */
    public static final DeferredBlock<dev.ironvault.crafting.AutocrafterBlock> ADVANCED_AUTOCRAFTER = BLOCKS.registerBlock("advanced_autocrafter",
            dev.ironvault.crafting.AutocrafterBlock::new, p -> machine(p).explosionResistance(1200f));
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.registerBlock("terminal",
            p -> new TerminalBlock(p, TerminalKind.BASIC), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> CRAFTING_TERMINAL = BLOCKS.registerBlock("crafting_terminal",
            p -> new TerminalBlock(p, TerminalKind.CRAFTING), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> PATTERN_TERMINAL = BLOCKS.registerBlock("pattern_terminal",
            p -> new TerminalBlock(p, TerminalKind.PATTERN), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> CRAFTING_STATUS_TERMINAL = BLOCKS.registerBlock("crafting_status_terminal",
            p -> new TerminalBlock(p, TerminalKind.STATUS), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> PATTERN_ACCESS_TERMINAL = BLOCKS.registerBlock("pattern_access_terminal",
            p -> new TerminalBlock(p, TerminalKind.ACCESS), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> UNIVERSAL_TERMINAL = BLOCKS.registerBlock("universal_terminal",
            p -> new TerminalBlock(p, TerminalKind.UNIVERSAL), p -> machine(p).lightLevel(s -> 6));
    /** Holds processing patterns and feeds their inputs to the machine next to it. */
    public static final DeferredBlock<dev.ironvault.crafting.PatternProviderBlock> PATTERN_PROVIDER = BLOCKS.registerBlock("pattern_provider",
            dev.ironvault.crafting.PatternProviderBlock::new, ModBlocks::machine);
    /** 36 processing patterns; puts each input into the face of the machine its pattern names. */
    public static final DeferredBlock<dev.ironvault.crafting.PatternProviderBlock> ADVANCED_PATTERN_PROVIDER = BLOCKS.registerBlock("advanced_pattern_provider",
            dev.ironvault.crafting.PatternProviderBlock::new, ModBlocks::machine);
    /** Asks the Autocrafters for jobs to keep items in stock. */
    public static final DeferredBlock<dev.ironvault.crafting.JobRequesterBlock> JOB_REQUESTER = BLOCKS.registerBlock("job_requester",
            dev.ironvault.crafting.JobRequesterBlock::new, ModBlocks::machine);
    /** The network as pipes see them: they put anything in, and take out what it keeps ready. */
    public static final DeferredBlock<dev.ironvault.iface.InterfaceBlock> INTERFACE = BLOCKS.registerBlock("interface",
            dev.ironvault.iface.InterfaceBlock::new, ModBlocks::machine);
    public static final DeferredBlock<dev.ironvault.iface.InterfaceBlock> ADVANCED_INTERFACE = BLOCKS.registerBlock("advanced_interface",
            dev.ironvault.iface.InterfaceBlock::new, ModBlocks::machine);
    public static final DeferredBlock<dev.ironvault.security.NetworkLockBlock> NETWORK_LOCK = BLOCKS.registerBlock("network_lock",
            dev.ironvault.security.NetworkLockBlock::new, p -> machine(p).explosionResistance(1200f));
    /** Sets a disk's own filter and moves contents between disks (AE2 cells too). */
    public static final DeferredBlock<dev.ironvault.workbench.DiskWorkbenchBlock> DISK_WORKBENCH = BLOCKS.registerBlock("disk_workbench",
            dev.ironvault.workbench.DiskWorkbenchBlock::new, ModBlocks::machine);
    public static final DeferredBlock<DiskDriveBlock> DISK_DRIVE = BLOCKS.registerBlock("disk_drive", DiskDriveBlock::new, ModBlocks::machine);
    public static final DeferredBlock<DiskDriveBlock> ADVANCED_DISK_DRIVE = BLOCKS.registerBlock("advanced_disk_drive", DiskDriveBlock::new, ModBlocks::machine);

    public static final DeferredBlock<PowerCellBlock> POWER_CELL = BLOCKS.registerBlock("power_cell", PowerCellBlock::new, ModBlocks::machine);
    /** Unlimited power for testing; no recipe. */
    public static final DeferredBlock<dev.ironvault.power.CreativePowerCellBlock> CREATIVE_POWER_CELL = BLOCKS.registerBlock("creative_power_cell",
            dev.ironvault.power.CreativePowerCellBlock::new, p -> machine(p).lightLevel(s -> 7));
    public static final DeferredBlock<CoalGeneratorBlock> COAL_GENERATOR = BLOCKS.registerBlock("coal_generator", CoalGeneratorBlock::new,
            p -> machine(p).lightLevel(s -> s.getValue(CoalGeneratorBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.registerBlock("solar_panel", SolarPanelBlock::new,
            p -> machine(p).noOcclusion());
    public static final DeferredBlock<dev.ironvault.power.PotatoBatteryBlock> POTATO_BATTERY = BLOCKS.registerBlock("potato_battery",
            dev.ironvault.power.PotatoBatteryBlock::new,
            p -> p.mapColor(MapColor.DIRT).strength(0.5f).sound(SoundType.CROP).noOcclusion());

    private ModBlocks() {
    }
}
