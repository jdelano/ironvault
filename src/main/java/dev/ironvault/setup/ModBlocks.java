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

    /** Cable bus: cable core plus parts and facades. Drops are handled by the block entity (one item per piece). */
    public static final DeferredBlock<CableBusBlock> CABLE = BLOCKS.registerBlock("cable", CableBusBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.4f).sound(SoundType.COPPER).noOcclusion().noLootTable());
    /** Day-one storage: one disk plus a built-in terminal, made from wood and copper. */
    public static final DeferredBlock<dev.ironvault.block.VaultChestBlock> VAULT_CHEST = BLOCKS.registerBlock("vault_chest",
            dev.ironvault.block.VaultChestBlock::new, p -> p.mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD));
    public static final DeferredBlock<dev.ironvault.block.AntennaBlock> ANTENNA = BLOCKS.registerBlock("wireless_antenna",
            dev.ironvault.block.AntennaBlock::new, p -> machine(p).noOcclusion());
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
    public static final DeferredBlock<DiskDriveBlock> DISK_DRIVE = BLOCKS.registerBlock("disk_drive", DiskDriveBlock::new, ModBlocks::machine);

    public static final DeferredBlock<PowerCellBlock> POWER_CELL = BLOCKS.registerBlock("power_cell", PowerCellBlock::new, ModBlocks::machine);
    public static final DeferredBlock<CoalGeneratorBlock> COAL_GENERATOR = BLOCKS.registerBlock("coal_generator", CoalGeneratorBlock::new,
            p -> machine(p).lightLevel(s -> s.getValue(CoalGeneratorBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.registerBlock("solar_panel", SolarPanelBlock::new,
            p -> machine(p).noOcclusion());

    private ModBlocks() {
    }
}
