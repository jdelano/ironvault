package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.block.CableBlock;
import dev.ironvault.block.ChestLinkBlock;
import dev.ironvault.block.DiskDriveBlock;
import dev.ironvault.block.ExporterBlock;
import dev.ironvault.block.ImporterBlock;
import dev.ironvault.block.TerminalBlock;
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

    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.registerBlock("cable", CableBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.4f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.registerBlock("terminal",
            p -> new TerminalBlock(p, false), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<TerminalBlock> CRAFTING_TERMINAL = BLOCKS.registerBlock("crafting_terminal",
            p -> new TerminalBlock(p, true), p -> machine(p).lightLevel(s -> 6));
    public static final DeferredBlock<DiskDriveBlock> DISK_DRIVE = BLOCKS.registerBlock("disk_drive", DiskDriveBlock::new, ModBlocks::machine);
    public static final DeferredBlock<ChestLinkBlock> CHEST_LINK = BLOCKS.registerBlock("chest_link", ChestLinkBlock::new, ModBlocks::machine);
    public static final DeferredBlock<ImporterBlock> IMPORTER = BLOCKS.registerBlock("importer", ImporterBlock::new, ModBlocks::machine);
    public static final DeferredBlock<ExporterBlock> EXPORTER = BLOCKS.registerBlock("exporter", ExporterBlock::new, ModBlocks::machine);

    public static final DeferredBlock<PowerCellBlock> POWER_CELL = BLOCKS.registerBlock("power_cell", PowerCellBlock::new, ModBlocks::machine);
    public static final DeferredBlock<CoalGeneratorBlock> COAL_GENERATOR = BLOCKS.registerBlock("coal_generator", CoalGeneratorBlock::new,
            p -> machine(p).lightLevel(s -> s.getValue(CoalGeneratorBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.registerBlock("solar_panel", SolarPanelBlock::new,
            p -> machine(p).noOcclusion());

    private ModBlocks() {
    }
}
