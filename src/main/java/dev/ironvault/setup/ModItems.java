package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.bus.CableItem;
import dev.ironvault.bus.FacadeItem;
import dev.ironvault.bus.PartItem;
import dev.ironvault.bus.TerminalItem;
import dev.ironvault.bus.PartType;
import dev.ironvault.item.EnergyDiskItem;
import dev.ironvault.item.FluidDiskItem;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.storage.DiskTier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Ironvault.MODID);

    public static final DeferredItem<Item> VAULT_CIRCUIT = ITEMS.registerSimpleItem("vault_circuit");
    /** For the advanced devices and the Gold, Diamond and Netherite chips: quartz, gold and a diamond on two Vault Circuits. */
    public static final DeferredItem<Item> ADVANCED_VAULT_CIRCUIT = ITEMS.registerSimpleItem("advanced_vault_circuit", p -> p.rarity(Rarity.UNCOMMON));
    /** For the largest disks (Stellar, Galactic, Cosmic): Echo Shards and Netherite Scrap on two Advanced Vault Circuits. */
    public static final DeferredItem<Item> STELLAR_VAULT_CIRCUIT = ITEMS.registerSimpleItem("stellar_vault_circuit", p -> p.rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<BlockItem> FERRITE_ORE = ITEMS.registerSimpleBlockItem("ferrite_ore", ModBlocks.FERRITE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_FERRITE_ORE = ITEMS.registerSimpleBlockItem("deepslate_ferrite_ore", ModBlocks.DEEPSLATE_FERRITE_ORE);
    public static final DeferredItem<BlockItem> RAW_FERRITE_BLOCK = ITEMS.registerSimpleBlockItem("raw_ferrite_block", ModBlocks.RAW_FERRITE_BLOCK);
    public static final DeferredItem<BlockItem> FERRITE_BLOCK = ITEMS.registerSimpleBlockItem("ferrite_block", ModBlocks.FERRITE_BLOCK);
    public static final DeferredItem<Item> RAW_FERRITE = ITEMS.registerSimpleItem("raw_ferrite");
    public static final DeferredItem<Item> FERRITE_INGOT = ITEMS.registerSimpleItem("ferrite_ingot");
    public static final DeferredItem<Item> FERRITE_NUGGET = ITEMS.registerSimpleItem("ferrite_nugget");

    public static final DeferredItem<CableItem> CABLE = ITEMS.registerItem("cable", p -> new CableItem(ModBlocks.CABLE.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> VAULT_CHEST = ITEMS.registerSimpleBlockItem("vault_chest", ModBlocks.VAULT_CHEST);
    public static final DeferredItem<BlockItem> ANTENNA = ITEMS.registerSimpleBlockItem("wireless_antenna", ModBlocks.ANTENNA);
    public static final DeferredItem<BlockItem> AUTOCRAFTER = ITEMS.registerSimpleBlockItem("autocrafter", ModBlocks.AUTOCRAFTER);
    public static final DeferredItem<BlockItem> WIRELESS_HUB = ITEMS.registerSimpleBlockItem("wireless_hub", ModBlocks.WIRELESS_HUB);
    public static final DeferredItem<BlockItem> ADVANCED_WIRELESS_HUB = ITEMS.registerSimpleBlockItem("advanced_wireless_hub",
            ModBlocks.ADVANCED_WIRELESS_HUB, p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.wireless.WirelessClientItem> WIRELESS_CLIENT = ITEMS.registerItem("wireless_client",
            p -> new dev.ironvault.wireless.WirelessClientItem(ModBlocks.WIRELESS_CLIENT.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<dev.ironvault.wireless.WirelessClientItem> ADVANCED_WIRELESS_CLIENT = ITEMS.registerItem("advanced_wireless_client",
            p -> new dev.ironvault.wireless.WirelessClientItem(ModBlocks.ADVANCED_WIRELESS_CLIENT.get(), p),
            p -> p.useBlockDescriptionPrefix().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BlockItem> ADVANCED_AUTOCRAFTER = ITEMS.registerSimpleBlockItem("advanced_autocrafter",
            ModBlocks.ADVANCED_AUTOCRAFTER, p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.crafting.AutocrafterUpgradeKitItem> AUTOCRAFTER_UPGRADE_KIT = ITEMS.registerItem(
            "autocrafter_upgrade_kit", dev.ironvault.crafting.AutocrafterUpgradeKitItem::new, p -> p.stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<TerminalItem> TERMINAL = ITEMS.registerItem("terminal",
            p -> new TerminalItem(ModBlocks.TERMINAL.get(), p, PartType.TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TerminalItem> CRAFTING_TERMINAL = ITEMS.registerItem("crafting_terminal",
            p -> new TerminalItem(ModBlocks.CRAFTING_TERMINAL.get(), p, PartType.CRAFTING_TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TerminalItem> PATTERN_TERMINAL = ITEMS.registerItem("pattern_terminal",
            p -> new TerminalItem(ModBlocks.PATTERN_TERMINAL.get(), p, PartType.PATTERN_TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TerminalItem> CRAFTING_STATUS_TERMINAL = ITEMS.registerItem("crafting_status_terminal",
            p -> new TerminalItem(ModBlocks.CRAFTING_STATUS_TERMINAL.get(), p, PartType.CRAFTING_STATUS_TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TerminalItem> PATTERN_ACCESS_TERMINAL = ITEMS.registerItem("pattern_access_terminal",
            p -> new TerminalItem(ModBlocks.PATTERN_ACCESS_TERMINAL.get(), p, PartType.PATTERN_ACCESS_TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TerminalItem> UNIVERSAL_TERMINAL = ITEMS.registerItem("universal_terminal",
            p -> new TerminalItem(ModBlocks.UNIVERSAL_TERMINAL.get(), p, PartType.UNIVERSAL_TERMINAL), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> PATTERN_PROVIDER = ITEMS.registerSimpleBlockItem("pattern_provider", ModBlocks.PATTERN_PROVIDER);
    public static final DeferredItem<BlockItem> ADVANCED_PATTERN_PROVIDER = ITEMS.registerSimpleBlockItem("advanced_pattern_provider", ModBlocks.ADVANCED_PATTERN_PROVIDER);
    public static final DeferredItem<BlockItem> JOB_REQUESTER = ITEMS.registerSimpleBlockItem("job_requester", ModBlocks.JOB_REQUESTER);
    public static final DeferredItem<BlockItem> INTERFACE = ITEMS.registerSimpleBlockItem("interface", ModBlocks.INTERFACE);
    public static final DeferredItem<BlockItem> ADVANCED_INTERFACE = ITEMS.registerSimpleBlockItem("advanced_interface", ModBlocks.ADVANCED_INTERFACE);
    public static final DeferredItem<BlockItem> NETWORK_LOCK = ITEMS.registerSimpleBlockItem("network_lock", ModBlocks.NETWORK_LOCK);
    public static final DeferredItem<BlockItem> DISK_WORKBENCH = ITEMS.registerSimpleBlockItem("disk_workbench", ModBlocks.DISK_WORKBENCH);
    public static final DeferredItem<BlockItem> DISK_DRIVE = ITEMS.registerSimpleBlockItem("disk_drive", ModBlocks.DISK_DRIVE);
    public static final DeferredItem<BlockItem> ADVANCED_DISK_DRIVE = ITEMS.registerSimpleBlockItem("advanced_disk_drive", ModBlocks.ADVANCED_DISK_DRIVE);
    // Cable bus parts: use on a cable, or sneak-use on the face of a chest or machine.
    public static final DeferredItem<PartItem> CHEST_LINK = ITEMS.registerItem("chest_link", p -> new PartItem(p, PartType.CHEST_LINK));
    public static final DeferredItem<PartItem> STORAGE_BUS = ITEMS.registerItem("storage_bus", p -> new PartItem(p, PartType.STORAGE_BUS));
    public static final DeferredItem<PartItem> IMPORTER = ITEMS.registerItem("importer", p -> new PartItem(p, PartType.IMPORTER));
    public static final DeferredItem<PartItem> EXPORTER = ITEMS.registerItem("exporter", p -> new PartItem(p, PartType.EXPORTER));
    public static final DeferredItem<PartItem> SLIM_PATTERN_PROVIDER = ITEMS.registerItem("slim_pattern_provider", p -> new PartItem(p, PartType.PATTERN_PROVIDER));
    public static final DeferredItem<PartItem> SLIM_ADVANCED_PATTERN_PROVIDER = ITEMS.registerItem("slim_advanced_pattern_provider",
            p -> new PartItem(p, PartType.ADVANCED_PATTERN_PROVIDER));
    public static final DeferredItem<PartItem> SLIM_INTERFACE = ITEMS.registerItem("slim_interface", p -> new PartItem(p, PartType.INTERFACE));
    public static final DeferredItem<PartItem> SLIM_ADVANCED_INTERFACE = ITEMS.registerItem("slim_advanced_interface", p -> new PartItem(p, PartType.ADVANCED_INTERFACE));
    public static final DeferredItem<PartItem> LEVEL_EMITTER = ITEMS.registerItem("level_emitter", p -> new PartItem(p, PartType.LEVEL_EMITTER));
    public static final DeferredItem<PartItem> BLOCK_BREAKER = ITEMS.registerItem("block_breaker", p -> new PartItem(p, PartType.BLOCK_BREAKER));
    public static final DeferredItem<PartItem> BLOCK_PLACER = ITEMS.registerItem("block_placer", p -> new PartItem(p, PartType.BLOCK_PLACER));
    public static final DeferredItem<PartItem> VACUUM = ITEMS.registerItem("vacuum", p -> new PartItem(p, PartType.VACUUM));
    public static final DeferredItem<PartItem> FERRITE_BEAD = ITEMS.registerItem("ferrite_bead", p -> new PartItem(p, PartType.FERRITE_BEAD));
    public static final DeferredItem<PartItem> STORAGE_MONITOR = ITEMS.registerItem("storage_monitor", p -> new PartItem(p, PartType.STORAGE_MONITOR));
    public static final DeferredItem<PartItem> CONVERSION_MONITOR = ITEMS.registerItem("conversion_monitor", p -> new PartItem(p, PartType.CONVERSION_MONITOR));
    public static final DeferredItem<dev.ironvault.item.NetworkVisualizerItem> NETWORK_VISUALIZER = ITEMS.registerItem("network_visualizer",
            dev.ironvault.item.NetworkVisualizerItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<dev.ironvault.item.PatternEditorItem> PATTERN_EDITOR = ITEMS.registerItem("pattern_editor",
            dev.ironvault.item.PatternEditorItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<dev.ironvault.item.PortableVaultItem> PORTABLE_VAULT = ITEMS.registerItem("portable_vault",
            dev.ironvault.item.PortableVaultItem::new, p -> p.stacksTo(1).component(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY,
                    net.minecraft.world.item.component.TooltipDisplay.DEFAULT.withHidden(net.minecraft.core.component.DataComponents.CONTAINER, true)));
    public static final DeferredItem<FacadeItem> FACADE = ITEMS.registerItem("facade", FacadeItem::new);

    public static final DeferredItem<BlockItem> POWER_CELL = ITEMS.registerSimpleBlockItem("power_cell", ModBlocks.POWER_CELL);
    public static final DeferredItem<BlockItem> CREATIVE_POWER_CELL = ITEMS.registerSimpleBlockItem("creative_power_cell",
            ModBlocks.CREATIVE_POWER_CELL, p -> p.rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> COAL_GENERATOR = ITEMS.registerSimpleBlockItem("coal_generator", ModBlocks.COAL_GENERATOR);
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem("solar_panel", ModBlocks.SOLAR_PANEL);
    public static final DeferredItem<BlockItem> POTATO_BATTERY = ITEMS.registerSimpleBlockItem("potato_battery", ModBlocks.POTATO_BATTERY);

    public static final DeferredItem<Item> BLANK_PATTERN = ITEMS.registerSimpleItem("blank_pattern");
    /** Stands for a fluid in the pattern encoder's ghost grid; never a real item. */
    public static final DeferredItem<dev.ironvault.crafting.GhostFluid.Marker> FLUID_GHOST = ITEMS.registerItem("fluid_ghost",
            dev.ironvault.crafting.GhostFluid.Marker::new);
    /** Stands for a Mekanism chemical in a ghost slot; never a real item. */
    public static final DeferredItem<dev.ironvault.crafting.GhostChemical.Marker> CHEMICAL_GHOST = ITEMS.registerItem("chemical_ghost",
            dev.ironvault.crafting.GhostChemical.Marker::new);
    public static final DeferredItem<dev.ironvault.crafting.PatternItem> ENCODED_PATTERN = ITEMS.registerItem("encoded_pattern",
            dev.ironvault.crafting.PatternItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<Item> DISK_HOUSING = ITEMS.registerSimpleItem("disk_housing");
    public static final DeferredItem<Item> COPPER_CHIP = ITEMS.registerSimpleItem("copper_storage_chip");
    public static final DeferredItem<Item> IRON_CHIP = ITEMS.registerSimpleItem("iron_storage_chip");
    public static final DeferredItem<Item> GOLD_CHIP = ITEMS.registerSimpleItem("gold_storage_chip");
    public static final DeferredItem<Item> DIAMOND_CHIP = ITEMS.registerSimpleItem("diamond_storage_chip", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> NETHERITE_CHIP = ITEMS.registerSimpleItem("netherite_storage_chip", p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> STELLAR_CHIP = ITEMS.registerSimpleItem("stellar_storage_chip", p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> GALACTIC_CHIP = ITEMS.registerSimpleItem("galactic_storage_chip", p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> COSMIC_CHIP = ITEMS.registerSimpleItem("cosmic_storage_chip", p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> QUANTUM_CHIP = ITEMS.registerSimpleItem("quantum_storage_chip", p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> SINGULARITY_CHIP = ITEMS.registerSimpleItem("singularity_storage_chip", p -> p.rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<StorageDiskItem> COPPER_DISK = ITEMS.registerItem("copper_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.COPPER, COPPER_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> IRON_DISK = ITEMS.registerItem("iron_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.IRON, IRON_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> GOLD_DISK = ITEMS.registerItem("gold_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.GOLD, GOLD_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> DIAMOND_DISK = ITEMS.registerItem("diamond_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.DIAMOND, DIAMOND_CHIP), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<StorageDiskItem> NETHERITE_DISK = ITEMS.registerItem("netherite_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.NETHERITE, NETHERITE_CHIP), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<StorageDiskItem> STELLAR_DISK = ITEMS.registerItem("stellar_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.STELLAR, STELLAR_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<StorageDiskItem> GALACTIC_DISK = ITEMS.registerItem("galactic_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.GALACTIC, GALACTIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<StorageDiskItem> COSMIC_DISK = ITEMS.registerItem("cosmic_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.COSMIC, COSMIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<StorageDiskItem> QUANTUM_DISK = ITEMS.registerItem("quantum_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.QUANTUM, QUANTUM_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<StorageDiskItem> SINGULARITY_DISK = ITEMS.registerItem("singularity_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.SINGULARITY, SINGULARITY_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // Fluid disks: a Fluid Disk Housing (made with a bucket) and the same storage chips
    public static final DeferredItem<Item> FLUID_DISK_HOUSING = ITEMS.registerSimpleItem("fluid_disk_housing");
    public static final DeferredItem<FluidDiskItem> COPPER_FLUID_DISK = ITEMS.registerItem("copper_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.COPPER, COPPER_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<FluidDiskItem> IRON_FLUID_DISK = ITEMS.registerItem("iron_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.IRON, IRON_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<FluidDiskItem> GOLD_FLUID_DISK = ITEMS.registerItem("gold_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.GOLD, GOLD_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<FluidDiskItem> DIAMOND_FLUID_DISK = ITEMS.registerItem("diamond_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.DIAMOND, DIAMOND_CHIP), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<FluidDiskItem> NETHERITE_FLUID_DISK = ITEMS.registerItem("netherite_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.NETHERITE, NETHERITE_CHIP), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<FluidDiskItem> STELLAR_FLUID_DISK = ITEMS.registerItem("stellar_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.STELLAR, STELLAR_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<FluidDiskItem> GALACTIC_FLUID_DISK = ITEMS.registerItem("galactic_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.GALACTIC, GALACTIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<FluidDiskItem> COSMIC_FLUID_DISK = ITEMS.registerItem("cosmic_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.COSMIC, COSMIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<FluidDiskItem> QUANTUM_FLUID_DISK = ITEMS.registerItem("quantum_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.QUANTUM, QUANTUM_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<FluidDiskItem> SINGULARITY_FLUID_DISK = ITEMS.registerItem("singularity_fluid_disk",
            p -> new FluidDiskItem(p, DiskTier.SINGULARITY, SINGULARITY_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // Chemical disks: Mekanism's gases, infusion types, pigments and slurries (useful with Mekanism installed)
    public static final DeferredItem<Item> CHEMICAL_DISK_HOUSING = ITEMS.registerSimpleItem("chemical_disk_housing");
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> COPPER_CHEMICAL_DISK = ITEMS.registerItem("copper_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.COPPER, COPPER_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> IRON_CHEMICAL_DISK = ITEMS.registerItem("iron_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.IRON, IRON_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> GOLD_CHEMICAL_DISK = ITEMS.registerItem("gold_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.GOLD, GOLD_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> DIAMOND_CHEMICAL_DISK = ITEMS.registerItem("diamond_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.DIAMOND, DIAMOND_CHIP), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> NETHERITE_CHEMICAL_DISK = ITEMS.registerItem("netherite_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.NETHERITE, NETHERITE_CHIP), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> STELLAR_CHEMICAL_DISK = ITEMS.registerItem("stellar_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.STELLAR, STELLAR_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> GALACTIC_CHEMICAL_DISK = ITEMS.registerItem("galactic_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.GALACTIC, GALACTIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> COSMIC_CHEMICAL_DISK = ITEMS.registerItem("cosmic_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.COSMIC, COSMIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> QUANTUM_CHEMICAL_DISK = ITEMS.registerItem("quantum_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.QUANTUM, QUANTUM_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<dev.ironvault.item.ChemicalDiskItem> SINGULARITY_CHEMICAL_DISK = ITEMS.registerItem("singularity_chemical_disk",
            p -> new dev.ironvault.item.ChemicalDiskItem(p, DiskTier.SINGULARITY, SINGULARITY_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // FE disks: an FE Disk Housing (made with a block of redstone) and the same storage chips
    public static final DeferredItem<Item> ENERGY_DISK_HOUSING = ITEMS.registerSimpleItem("energy_disk_housing");
    public static final DeferredItem<EnergyDiskItem> COPPER_ENERGY_DISK = ITEMS.registerItem("copper_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.COPPER, COPPER_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<EnergyDiskItem> IRON_ENERGY_DISK = ITEMS.registerItem("iron_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.IRON, IRON_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<EnergyDiskItem> GOLD_ENERGY_DISK = ITEMS.registerItem("gold_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.GOLD, GOLD_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<EnergyDiskItem> DIAMOND_ENERGY_DISK = ITEMS.registerItem("diamond_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.DIAMOND, DIAMOND_CHIP), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<EnergyDiskItem> NETHERITE_ENERGY_DISK = ITEMS.registerItem("netherite_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.NETHERITE, NETHERITE_CHIP), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<EnergyDiskItem> STELLAR_ENERGY_DISK = ITEMS.registerItem("stellar_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.STELLAR, STELLAR_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<EnergyDiskItem> GALACTIC_ENERGY_DISK = ITEMS.registerItem("galactic_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.GALACTIC, GALACTIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<EnergyDiskItem> COSMIC_ENERGY_DISK = ITEMS.registerItem("cosmic_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.COSMIC, COSMIC_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<EnergyDiskItem> QUANTUM_ENERGY_DISK = ITEMS.registerItem("quantum_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.QUANTUM, QUANTUM_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<EnergyDiskItem> SINGULARITY_ENERGY_DISK = ITEMS.registerItem("singularity_energy_disk",
            p -> new EnergyDiskItem(p, DiskTier.SINGULARITY, SINGULARITY_CHIP), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** Endless cobblestone and water from a Disk Drive. */
    public static final DeferredItem<dev.ironvault.item.InfiniteDiskItem> INFINITE_COBBLESTONE_DISK = ITEMS.registerItem("infinite_cobblestone_disk",
            p -> dev.ironvault.item.InfiniteDiskItem.ofItem(p, () -> net.minecraft.world.item.Items.COBBLESTONE), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<dev.ironvault.item.InfiniteDiskItem> INFINITE_WATER_DISK = ITEMS.registerItem("infinite_water_disk",
            p -> dev.ironvault.item.InfiniteDiskItem.ofFluid(p, () -> net.minecraft.world.level.material.Fluids.WATER), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final DeferredItem<WirelessTerminalItem> WIRELESS_TERMINAL = ITEMS.registerItem("wireless_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.BASIC), p -> p.stacksTo(1));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_CRAFTING_TERMINAL = ITEMS.registerItem("wireless_crafting_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.CRAFTING), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_PATTERN_TERMINAL = ITEMS.registerItem("wireless_pattern_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.PATTERN), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_PATTERN_ACCESS_TERMINAL = ITEMS.registerItem("wireless_pattern_access_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.ACCESS), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_CRAFTING_STATUS_TERMINAL = ITEMS.registerItem("wireless_crafting_status_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.STATUS), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_UNIVERSAL_TERMINAL = ITEMS.registerItem("wireless_universal_terminal",
            p -> new WirelessTerminalItem(p, dev.ironvault.menu.TerminalKind.UNIVERSAL), p -> p.stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredItem<UpgradeItem> RANGE_UPGRADE = ITEMS.registerItem("range_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.RANGE), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> DIMENSIONAL_UPGRADE = ITEMS.registerItem("dimensional_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.DIMENSIONAL), p -> p.stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<UpgradeItem> LINK_UPGRADE = ITEMS.registerItem("link_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.LINK), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE = ITEMS.registerItem("speed_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.SPEED), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> STACK_UPGRADE = ITEMS.registerItem("stack_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.STACK), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> REDSTONE_CARD = ITEMS.registerItem("redstone_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.REDSTONE), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> AUTOCRAFTING_CARD = ITEMS.registerItem("autocrafting_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.AUTOCRAFTING), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> ENERGY_CARD = ITEMS.registerItem("energy_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.ENERGY), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> ACCELERATOR_CARD = ITEMS.registerItem("accelerator_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.ACCELERATOR), p -> p.stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<UpgradeItem> MAGNET_CARD = ITEMS.registerItem("magnet_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.MAGNET), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> RESTOCK_CARD = ITEMS.registerItem("restock_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.RESTOCK), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> AUTO_STOCK_CARD = ITEMS.registerItem("auto_stock_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.AUTO_STOCK), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> PICK_BLOCK_CARD = ITEMS.registerItem("pick_block_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.PICK_BLOCK), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> CHARGING_CARD = ITEMS.registerItem("charging_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.CHARGING), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> UNIVERSAL_CARD = ITEMS.registerItem("universal_card",
            p -> new UpgradeItem(p, UpgradeItem.Type.UNIVERSAL), p -> p.stacksTo(16).rarity(Rarity.UNCOMMON));

    public static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPE_SERIALIZERS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.RECIPE_SERIALIZER, Ironvault.MODID);
    public static final java.util.function.Supplier<net.minecraft.world.item.crafting.RecipeSerializer<dev.ironvault.bus.FacadeRecipe>> FACADE_RECIPE =
            RECIPE_SERIALIZERS.register("facade", () -> dev.ironvault.bus.FacadeRecipe.SERIALIZER);
    /** Shaped and shapeless recipes whose result keeps the contents of the device it's made from. */
    public static final java.util.function.Supplier<net.minecraft.world.item.crafting.RecipeSerializer<net.minecraft.world.item.crafting.ShapedRecipe>> KEEP_CONTENTS_SHAPED =
            RECIPE_SERIALIZERS.register("keep_contents_shaped", () -> dev.ironvault.crafting.KeepContentsRecipes.SHAPED);
    public static final java.util.function.Supplier<net.minecraft.world.item.crafting.RecipeSerializer<net.minecraft.world.item.crafting.ShapelessRecipe>> KEEP_CONTENTS_SHAPELESS =
            RECIPE_SERIALIZERS.register("keep_contents_shapeless", () -> dev.ironvault.crafting.KeepContentsRecipes.SHAPELESS);

    private ModItems() {
    }
}
