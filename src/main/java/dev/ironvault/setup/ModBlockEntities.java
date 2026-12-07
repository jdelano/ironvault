package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.block.entity.ChestLinkBlockEntity;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.ExporterBlockEntity;
import dev.ironvault.block.entity.ImporterBlockEntity;
import dev.ironvault.block.entity.TerminalBlockEntity;
import dev.ironvault.power.CoalGeneratorBlockEntity;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.power.SolarPanelBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ironvault.MODID);

    public static final Supplier<BlockEntityType<TerminalBlockEntity>> TERMINAL = BLOCK_ENTITIES.register("terminal",
            () -> new BlockEntityType<>(TerminalBlockEntity::new, ModBlocks.TERMINAL.get(), ModBlocks.CRAFTING_TERMINAL.get()));
    public static final Supplier<BlockEntityType<DiskDriveBlockEntity>> DISK_DRIVE = BLOCK_ENTITIES.register("disk_drive",
            () -> new BlockEntityType<>(DiskDriveBlockEntity::new, ModBlocks.DISK_DRIVE.get()));
    public static final Supplier<BlockEntityType<ChestLinkBlockEntity>> CHEST_LINK = BLOCK_ENTITIES.register("chest_link",
            () -> new BlockEntityType<>(ChestLinkBlockEntity::new, ModBlocks.CHEST_LINK.get()));
    public static final Supplier<BlockEntityType<ImporterBlockEntity>> IMPORTER = BLOCK_ENTITIES.register("importer",
            () -> new BlockEntityType<>(ImporterBlockEntity::new, ModBlocks.IMPORTER.get()));
    public static final Supplier<BlockEntityType<ExporterBlockEntity>> EXPORTER = BLOCK_ENTITIES.register("exporter",
            () -> new BlockEntityType<>(ExporterBlockEntity::new, ModBlocks.EXPORTER.get()));

    public static final Supplier<BlockEntityType<PowerCellBlockEntity>> POWER_CELL = BLOCK_ENTITIES.register("power_cell",
            () -> new BlockEntityType<>(PowerCellBlockEntity::new, ModBlocks.POWER_CELL.get()));
    public static final Supplier<BlockEntityType<CoalGeneratorBlockEntity>> COAL_GENERATOR = BLOCK_ENTITIES.register("coal_generator",
            () -> new BlockEntityType<>(CoalGeneratorBlockEntity::new, ModBlocks.COAL_GENERATOR.get()));
    public static final Supplier<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL = BLOCK_ENTITIES.register("solar_panel",
            () -> new BlockEntityType<>(SolarPanelBlockEntity::new, ModBlocks.SOLAR_PANEL.get()));

    private ModBlockEntities() {
    }
}
