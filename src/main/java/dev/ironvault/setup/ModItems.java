package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import dev.ironvault.item.StorageDiskItem;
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

    public static final DeferredItem<StorageDiskItem> IRON_DISK = ITEMS.registerItem("iron_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.IRON), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> GOLD_DISK = ITEMS.registerItem("gold_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.GOLD), p -> p.stacksTo(1));
    public static final DeferredItem<StorageDiskItem> DIAMOND_DISK = ITEMS.registerItem("diamond_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.DIAMOND), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<StorageDiskItem> NETHERITE_DISK = ITEMS.registerItem("netherite_storage_disk",
            p -> new StorageDiskItem(p, DiskTier.NETHERITE), p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant());

    public static final DeferredItem<WirelessTerminalItem> WIRELESS_TERMINAL = ITEMS.registerItem("wireless_terminal",
            WirelessTerminalItem::new, p -> p.stacksTo(1));

    private ModItems() {
    }
}
