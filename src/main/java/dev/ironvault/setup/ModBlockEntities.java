package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.block.entity.TerminalBlockEntity;
import dev.ironvault.power.CoalGeneratorBlockEntity;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.power.SolarPanelBlockEntity;
import dev.ironvault.bus.CableBusBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ironvault.MODID);

    public static final Supplier<BlockEntityType<TerminalBlockEntity>> TERMINAL = BLOCK_ENTITIES.register("terminal",
            () -> new BlockEntityType<>(TerminalBlockEntity::new, ModBlocks.TERMINAL.get(), ModBlocks.CRAFTING_TERMINAL.get(),
                    ModBlocks.PATTERN_TERMINAL.get(), ModBlocks.CRAFTING_STATUS_TERMINAL.get(), ModBlocks.PATTERN_ACCESS_TERMINAL.get(),
                    ModBlocks.UNIVERSAL_TERMINAL.get()));
    public static final Supplier<BlockEntityType<CableBusBlockEntity>> CABLE_BUS = BLOCK_ENTITIES.register("cable_bus",
            () -> new BlockEntityType<>(CableBusBlockEntity::new, ModBlocks.CABLE.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.block.entity.VaultChestBlockEntity>> VAULT_CHEST = BLOCK_ENTITIES.register("vault_chest",
            () -> new BlockEntityType<>(dev.ironvault.block.entity.VaultChestBlockEntity::new, ModBlocks.VAULT_CHEST.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.block.entity.AntennaBlockEntity>> ANTENNA = BLOCK_ENTITIES.register("wireless_antenna",
            () -> new BlockEntityType<>(dev.ironvault.block.entity.AntennaBlockEntity::new, ModBlocks.ANTENNA.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.wireless.WirelessHubBlockEntity>> WIRELESS_HUB = BLOCK_ENTITIES.register("wireless_hub",
            () -> new BlockEntityType<>(dev.ironvault.wireless.WirelessHubBlockEntity::new, ModBlocks.WIRELESS_HUB.get(), ModBlocks.ADVANCED_WIRELESS_HUB.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.wireless.WirelessClientBlockEntity>> WIRELESS_CLIENT = BLOCK_ENTITIES.register("wireless_client",
            () -> new BlockEntityType<>(dev.ironvault.wireless.WirelessClientBlockEntity::new, ModBlocks.WIRELESS_CLIENT.get(),
                    ModBlocks.ADVANCED_WIRELESS_CLIENT.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.crafting.AutocrafterBlockEntity>> AUTOCRAFTER = BLOCK_ENTITIES.register("autocrafter",
            () -> new BlockEntityType<>(dev.ironvault.crafting.AutocrafterBlockEntity::new, ModBlocks.AUTOCRAFTER.get(),
                    ModBlocks.ADVANCED_AUTOCRAFTER.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.crafting.PatternProviderBlockEntity>> PATTERN_PROVIDER = BLOCK_ENTITIES.register("pattern_provider",
            () -> new BlockEntityType<>(dev.ironvault.crafting.PatternProviderBlockEntity::new, ModBlocks.PATTERN_PROVIDER.get(),
                    ModBlocks.ADVANCED_PATTERN_PROVIDER.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.crafting.JobRequesterBlockEntity>> JOB_REQUESTER = BLOCK_ENTITIES.register("job_requester",
            () -> new BlockEntityType<>(dev.ironvault.crafting.JobRequesterBlockEntity::new, ModBlocks.JOB_REQUESTER.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.workbench.DiskWorkbenchBlockEntity>> DISK_WORKBENCH = BLOCK_ENTITIES.register("disk_workbench",
            () -> new BlockEntityType<>(dev.ironvault.workbench.DiskWorkbenchBlockEntity::new, ModBlocks.DISK_WORKBENCH.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.security.NetworkLockBlockEntity>> NETWORK_LOCK = BLOCK_ENTITIES.register("network_lock",
            () -> new BlockEntityType<>(dev.ironvault.security.NetworkLockBlockEntity::new, ModBlocks.NETWORK_LOCK.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.iface.InterfaceBlockEntity>> INTERFACE = BLOCK_ENTITIES.register("interface",
            () -> new BlockEntityType<>(dev.ironvault.iface.InterfaceBlockEntity::new, ModBlocks.INTERFACE.get(), ModBlocks.ADVANCED_INTERFACE.get()));
    public static final Supplier<BlockEntityType<DiskDriveBlockEntity>> DISK_DRIVE = BLOCK_ENTITIES.register("disk_drive",
            () -> new BlockEntityType<>(DiskDriveBlockEntity::new, ModBlocks.DISK_DRIVE.get(), ModBlocks.ADVANCED_DISK_DRIVE.get()));

    public static final Supplier<BlockEntityType<PowerCellBlockEntity>> POWER_CELL = BLOCK_ENTITIES.register("power_cell",
            () -> new BlockEntityType<>(PowerCellBlockEntity::new, ModBlocks.POWER_CELL.get(), ModBlocks.CREATIVE_POWER_CELL.get()));
    public static final Supplier<BlockEntityType<CoalGeneratorBlockEntity>> COAL_GENERATOR = BLOCK_ENTITIES.register("coal_generator",
            () -> new BlockEntityType<>(CoalGeneratorBlockEntity::new, ModBlocks.COAL_GENERATOR.get()));
    public static final Supplier<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL = BLOCK_ENTITIES.register("solar_panel",
            () -> new BlockEntityType<>(SolarPanelBlockEntity::new, ModBlocks.SOLAR_PANEL.get()));
    public static final Supplier<BlockEntityType<dev.ironvault.power.PotatoBatteryBlockEntity>> POTATO_BATTERY = BLOCK_ENTITIES.register("potato_battery",
            () -> new BlockEntityType<>(dev.ironvault.power.PotatoBatteryBlockEntity::new, ModBlocks.POTATO_BATTERY.get()));

    private ModBlockEntities() {
    }
}
