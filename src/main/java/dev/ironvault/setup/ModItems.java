package dev.ironvault.setup;

import dev.ironvault.Ironvault;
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

    public static final DeferredItem<BlockItem> CABLE = ITEMS.registerSimpleBlockItem("cable", ModBlocks.CABLE);
    public static final DeferredItem<BlockItem> TERMINAL = ITEMS.registerSimpleBlockItem("terminal", ModBlocks.TERMINAL);
    public static final DeferredItem<BlockItem> CRAFTING_TERMINAL = ITEMS.registerSimpleBlockItem("crafting_terminal", ModBlocks.CRAFTING_TERMINAL);
    public static final DeferredItem<BlockItem> DISK_DRIVE = ITEMS.registerSimpleBlockItem("disk_drive", ModBlocks.DISK_DRIVE);
    public static final DeferredItem<BlockItem> CHEST_LINK = ITEMS.registerSimpleBlockItem("chest_link", ModBlocks.CHEST_LINK);
    public static final DeferredItem<BlockItem> IMPORTER = ITEMS.registerSimpleBlockItem("importer", ModBlocks.IMPORTER);
    public static final DeferredItem<BlockItem> EXPORTER = ITEMS.registerSimpleBlockItem("exporter", ModBlocks.EXPORTER);

    public static final DeferredItem<BlockItem> POWER_CELL = ITEMS.registerSimpleBlockItem("power_cell", ModBlocks.POWER_CELL);
    public static final DeferredItem<BlockItem> COAL_GENERATOR = ITEMS.registerSimpleBlockItem("coal_generator", ModBlocks.COAL_GENERATOR);
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem("solar_panel", ModBlocks.SOLAR_PANEL);

    public static final DeferredItem<Item> DISK_HOUSING = ITEMS.registerSimpleItem("disk_housing");
    public static final DeferredItem<Item> IRON_CHIP = ITEMS.registerSimpleItem("iron_storage_chip");
    public static final DeferredItem<Item> GOLD_CHIP = ITEMS.registerSimpleItem("gold_storage_chip");
    public static final DeferredItem<Item> DIAMOND_CHIP = ITEMS.registerSimpleItem("diamond_storage_chip", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> NETHERITE_CHIP = ITEMS.registerSimpleItem("netherite_storage_chip", p -> p.rarity(Rarity.RARE).fireResistant());

    public static final DeferredItem<StorageDiskItem> IRON_DISK = ITEMS.registerItem("iron_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.IRON, IRON_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> GOLD_DISK = ITEMS.registerItem("gold_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.GOLD, GOLD_CHIP), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> DIAMOND_DISK = ITEMS.registerItem("diamond_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.DIAMOND, DIAMOND_CHIP), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<StorageDiskItem> NETHERITE_DISK = ITEMS.registerItem("netherite_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.NETHERITE, NETHERITE_CHIP), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());

    public static final DeferredItem<WirelessTerminalItem> WIRELESS_TERMINAL = ITEMS.registerItem("wireless_terminal",
            p -> new WirelessTerminalItem(p, false), p -> p.stacksTo(1));
    public static final DeferredItem<WirelessTerminalItem> WIRELESS_CRAFTING_TERMINAL = ITEMS.registerItem("wireless_crafting_terminal",
            p -> new WirelessTerminalItem(p, true), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final DeferredItem<UpgradeItem> RANGE_UPGRADE = ITEMS.registerItem("range_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.RANGE), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> DIMENSIONAL_UPGRADE = ITEMS.registerItem("dimensional_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.DIMENSIONAL), p -> p.stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE = ITEMS.registerItem("speed_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.SPEED), p -> p.stacksTo(16));
    public static final DeferredItem<UpgradeItem> STACK_UPGRADE = ITEMS.registerItem("stack_upgrade",
            p -> new UpgradeItem(p, UpgradeItem.Type.STACK), p -> p.stacksTo(16));

    private ModItems() {
    }
}
