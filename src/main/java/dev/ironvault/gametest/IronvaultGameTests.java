package dev.ironvault.gametest;

import dev.ironvault.Ironvault;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.PartType;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.power.CoalGeneratorBlock;
import dev.ironvault.power.CoalGeneratorBlockEntity;
import dev.ironvault.power.PowerCellBlockEntity;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * In-world tests for the storage network. Run with {@code ./gradlew runGameTestServer}
 * or in game with {@code /test runall}.
 */
public final class IronvaultGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, Ironvault.MODID);

    static {
        TEST_FUNCTIONS.register("chest_link_storage", () -> IronvaultGameTests::chestLinkStorage);
        TEST_FUNCTIONS.register("disk_drive_capacity", () -> IronvaultGameTests::diskDriveCapacity);
        TEST_FUNCTIONS.register("disks_fill_before_chests", () -> IronvaultGameTests::disksFillBeforeChests);
        TEST_FUNCTIONS.register("network_split_and_merge", () -> IronvaultGameTests::networkSplitAndMerge);
        TEST_FUNCTIONS.register("import_export", () -> IronvaultGameTests::importExport);
        TEST_FUNCTIONS.register("unpowered_network_is_offline", () -> IronvaultGameTests::unpoweredNetworkIsOffline);
        TEST_FUNCTIONS.register("upkeep_drains_power_cell", () -> IronvaultGameTests::upkeepDrainsPowerCell);
        TEST_FUNCTIONS.register("creative_power_cell_runs_network", () -> IronvaultGameTests::creativePowerCellRunsNetwork);
        TEST_FUNCTIONS.register("patterns_can_be_wiped", () -> IronvaultGameTests::patternsCanBeWiped);
        TEST_FUNCTIONS.register("terminal_search_by_tag", () -> IronvaultGameTests::terminalSearchByTag);
        TEST_FUNCTIONS.register("job_requester_lists_shortfalls", () -> IronvaultGameTests::jobRequesterListsShortfalls);
        TEST_FUNCTIONS.register("cable_bus_names_its_parts", () -> IronvaultGameTests::cableBusNamesItsParts);
        TEST_FUNCTIONS.register("coal_generator_charges_cell", () -> IronvaultGameTests::coalGeneratorChargesCell);
        TEST_FUNCTIONS.register("stack_upgrades_speed_up_importer", () -> IronvaultGameTests::stackUpgradesSpeedUpImporter);
        TEST_FUNCTIONS.register("copied_disk_counted_once", () -> IronvaultGameTests::copiedDiskCountedOnce);
        TEST_FUNCTIONS.register("restart_needs_buffer", () -> IronvaultGameTests::restartNeedsBuffer);
        TEST_FUNCTIONS.register("importer_placed_on_cable_faces_chest", () -> IronvaultGameTests::importerPlacedOnCableFacesChest);
        TEST_FUNCTIONS.register("vault_chest_needs_no_power", () -> IronvaultGameTests::vaultChestNeedsNoPower);
        TEST_FUNCTIONS.register("crafted_vault_chest_has_disk", () -> IronvaultGameTests::craftedVaultChestHasDisk);
        TEST_FUNCTIONS.register("storage_bus_filter_priority_access", () -> IronvaultGameTests::storageBusFilterPriorityAccess);
        TEST_FUNCTIONS.register("antenna_range", () -> IronvaultGameTests::antennaRange);
        TEST_FUNCTIONS.register("facade_recipe", () -> IronvaultGameTests::facadeRecipe);
        TEST_FUNCTIONS.register("autocraft_chests_from_logs", () -> IronvaultGameTests::autocraftChestsFromLogs);
        TEST_FUNCTIONS.register("autocraft_reports_missing", () -> IronvaultGameTests::autocraftReportsMissing);
        TEST_FUNCTIONS.register("autocraft_job_survives_reload", () -> IronvaultGameTests::autocraftJobSurvivesReload);
        TEST_FUNCTIONS.register("fluid_disk_storage", () -> IronvaultGameTests::fluidDiskStorage);
        TEST_FUNCTIONS.register("fluid_import_export", () -> IronvaultGameTests::fluidImportExport);
        TEST_FUNCTIONS.register("bucket_fill_and_empty", () -> IronvaultGameTests::bucketFillAndEmpty);
        TEST_FUNCTIONS.register("terminal_part_on_cable", () -> IronvaultGameTests::terminalPartOnCable);
        TEST_FUNCTIONS.register("pattern_terminal_encodes", () -> IronvaultGameTests::patternTerminalEncodes);
        TEST_FUNCTIONS.register("processing_pattern_via_provider", () -> IronvaultGameTests::processingPatternViaProvider);
        TEST_FUNCTIONS.register("slim_pattern_provider_part", () -> IronvaultGameTests::slimPatternProviderPart);
        TEST_FUNCTIONS.register("pattern_providers_run_furnaces", () -> IronvaultGameTests::patternProvidersRunFurnaces);
        TEST_FUNCTIONS.register("pattern_provider_blocking_mode", () -> IronvaultGameTests::patternProviderBlockingMode);
        TEST_FUNCTIONS.register("facades_only_on_cables", () -> IronvaultGameTests::facadesOnlyOnCables);
        TEST_FUNCTIONS.register("crafting_status_lists_and_cancels", () -> IronvaultGameTests::craftingStatusListsAndCancels);
        TEST_FUNCTIONS.register("pattern_access_terminal", () -> IronvaultGameTests::patternAccessTerminal);
        TEST_FUNCTIONS.register("universal_terminal_tabs", () -> IronvaultGameTests::universalTerminalTabs);
        TEST_FUNCTIONS.register("planner_scales", () -> IronvaultGameTests::plannerScales);
        TEST_FUNCTIONS.register("planner_avoids_loops", () -> IronvaultGameTests::plannerAvoidsLoops);
        TEST_FUNCTIONS.register("crafting_memory_holds_intermediates", () -> IronvaultGameTests::craftingMemoryHoldsIntermediates);
        TEST_FUNCTIONS.register("crafting_memory_disks", () -> IronvaultGameTests::craftingMemoryDisks);
        TEST_FUNCTIONS.register("crafting_memory_is_read_only", () -> IronvaultGameTests::craftingMemoryIsReadOnly);
        TEST_FUNCTIONS.register("fluid_pattern_chain", () -> IronvaultGameTests::fluidPatternChain);
        TEST_FUNCTIONS.register("encoder_fluid_slots", () -> IronvaultGameTests::encoderFluidSlots);
        TEST_FUNCTIONS.register("results_reach_storage_as_made", () -> IronvaultGameTests::resultsReachStorageAsMade);
        TEST_FUNCTIONS.register("advanced_autocrafter_runs_steps_side_by_side", () -> IronvaultGameTests::advancedAutocrafterParallel);
        TEST_FUNCTIONS.register("stellar_disk_holds_a_million", () -> IronvaultGameTests::stellarDisk);
        TEST_FUNCTIONS.register("wireless_hub_joins_networks", () -> IronvaultGameTests::wirelessHubJoinsNetworks);
        TEST_FUNCTIONS.register("wireless_hub_capacity", () -> IronvaultGameTests::wirelessHubCapacity);
        TEST_FUNCTIONS.register("advanced_wireless_crosses_dimensions", () -> IronvaultGameTests::advancedWirelessCrossesDimensions);
        TEST_FUNCTIONS.register("ferrite_smelts_and_crafts", () -> IronvaultGameTests::ferriteSmeltsAndCrafts);
        TEST_FUNCTIONS.register("ferrite_generates_in_overworld", () -> IronvaultGameTests::ferriteGeneratesInOverworld);
        TEST_FUNCTIONS.register("basic_wireless_stays_in_its_dimension", () -> IronvaultGameTests::basicWirelessStaysInItsDimension);
        TEST_FUNCTIONS.register("advanced_wireless_loads_chunks", () -> IronvaultGameTests::advancedWirelessLoadsChunks);
        TEST_FUNCTIONS.register("advanced_autocrafter_upgrades", () -> IronvaultGameTests::advancedAutocrafterUpgrades);
        TEST_FUNCTIONS.register("upgrade_kit_keeps_contents", () -> IronvaultGameTests::upgradeKitKeepsContents);
        TEST_FUNCTIONS.register("sneak_use_inserts_disks_and_cards", () -> IronvaultGameTests::sneakUseInsertsDisksAndCards);
        TEST_FUNCTIONS.register("generator_charges_cell_through_cable", () -> IronvaultGameTests::generatorChargesCellThroughCable);
        TEST_FUNCTIONS.register("potato_battery_charges_cell", () -> IronvaultGameTests::potatoBatteryChargesCell);
        TEST_FUNCTIONS.register("job_requester_keeps_stock", () -> IronvaultGameTests::jobRequesterKeepsStock);
        TEST_FUNCTIONS.register("job_requester_stops_at_max", () -> IronvaultGameTests::jobRequesterStopsAtMax);
        TEST_FUNCTIONS.register("job_requester_settings", () -> IronvaultGameTests::jobRequesterSettings);
        TEST_FUNCTIONS.register("crafting_status_shows_machine", () -> IronvaultGameTests::craftingStatusShowsMachine);
        TEST_FUNCTIONS.register("cable_draws_no_arm_to_lone_part", () -> IronvaultGameTests::cableDrawsNoArmToLonePart);
        TEST_FUNCTIONS.register("exporter_keeps_tagged_items", () -> IronvaultGameTests::exporterKeepsTaggedItems);
        TEST_FUNCTIONS.register("tag_and_mod_filters", () -> IronvaultGameTests::tagAndModFilters);
        TEST_FUNCTIONS.register("redstone_card_controls_exporter", () -> IronvaultGameTests::redstoneCardControlsExporter);
        TEST_FUNCTIONS.register("level_emitter_signals", () -> IronvaultGameTests::levelEmitterSignals);
        TEST_FUNCTIONS.register("exporter_crafts_missing", () -> IronvaultGameTests::exporterCraftsMissing);
        TEST_FUNCTIONS.register("wireless_cards", () -> IronvaultGameTests::wirelessCards);
        TEST_FUNCTIONS.register("wireless_universal_card", () -> IronvaultGameTests::wirelessUniversalCard);
        Tests06.register(TEST_FUNCTIONS);
        PowerTests.register(TEST_FUNCTIONS);
        Tests07.register(TEST_FUNCTIONS);
    }

    private IronvaultGameTests() {
    }

    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(Ironvault.id("default"));
        // -PtestOnly=<text> (see build.gradle) runs only the tests whose names contain it
        String only = System.getProperty("ironvault.testOnly", "");
        for (var entry : TEST_FUNCTIONS.getEntries()) {
            Identifier id = entry.getId();
            // Benchmarks (bench_...) run only when asked for by name
            boolean bench = id.getPath().startsWith("bench_");
            if (only.isBlank() ? bench : !id.getPath().contains(only)) continue;
            int maxTicks = switch (id.getPath()) {
                case "import_export", "coal_generator_charges_cell" -> 400;
                case "pattern_providers_run_furnaces" -> 700;
                case "advanced_provider_follows_faces" -> 500;
                case "stonecutting_and_smithing_patterns", "self_copying_pattern_job", "standalone_autocrafter",
                     "standalone_autocrafter_keeps_crystals" -> 300;
                case "standalone_reserved_slots_and_keep", "standalone_on_a_network", "standalone_interface_junction",
                     "standalone_shared_interface", "standalone_row", "standalone_loop_pattern", "workbench_io_port" -> 400;
                case "pattern_provider_blocking_mode", "redstone_card_controls_exporter", "exporter_crafts_missing" -> 400;
                case "exporter_keeps_tagged_items", "tag_and_mod_filters", "level_emitter_signals" -> 200;
                case "crafting_status_shows_machine" -> 400;
                case "job_requester_keeps_stock", "job_requester_stops_at_max", "job_requester_lists_shortfalls" -> 600;
                case "upkeep_drains_power_cell", "generator_charges_cell_through_cable", "potato_battery_charges_cell",
                     "creative_power_cell_runs_network" -> 100;
                case "stack_upgrades_speed_up_importer" -> 40;
                case "importer_placed_on_cable_faces_chest" -> 100;
                case "autocraft_chests_from_logs", "autocraft_job_survives_reload", "processing_pattern_via_provider",
                     "slim_pattern_provider_part", "crafting_status_lists_and_cancels" -> 200;
                case "crafting_memory_disks" -> 1000;
                case "fluid_pattern_chain", "results_reach_storage_as_made", "advanced_autocrafter_runs_steps_side_by_side",
                        "mekanism_chemical_processing" -> 300;
                case "advanced_wireless_loads_chunks" -> 1200;
                case "interface_pipes_in_and_out", "advanced_interface_filters", "pattern_substitutes", "autocrafters_share_a_job",
                     "slim_interfaces", "block_breaker_and_placer", "queued_job_moves_to_spare_autocrafter" -> 200;
                case "advanced_interface_crafts", "basic_interface_crafts" -> 400;
                case "stress_heavy_transfer" -> 2400;
                case "stress_interface_ticks", "network_keeps_storage_lists", "network_index_matches_storage" -> 100;
                case "stress_big_network" -> 300;
                case "bench_max_network" -> 6000;
                case "terminal_requests_fluids_and_chemicals" -> 300;
                case "level_emitter_latched", "level_emitter_crafting_modes" -> 400;
                case "pattern_provider_redstone_pulse" -> 100;
                case "accelerator_card" -> 200;
                case "storage_monitors" -> 100;
                case "vacuum" -> 220;
                case "grid_machine_job_end_to_end" -> 400;
                case "master_infusion_crystal_reused", "worn_infusion_crystals_used_up" -> 200;
                default -> 20;
            };
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(env, Identifier.withDefaultNamespace("empty"),
                    maxTicks, 0, true, Rotation.NONE, false, 1, 1, false, 6);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }

    /** Mounts a part on a core-less cable bus at {@code rel}, facing {@code side}. */
    /** A part on a cable at {@code rel} (the cable is added if there isn't one), on its side {@code side}. */
    static Part part(GameTestHelper h, BlockPos rel, Direction side, PartType type) {
        if (!(h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof CableBusBlockEntity)) h.setBlock(rel, ModBlocks.CABLE.get());
        return h.getBlockEntity(rel, CableBusBlockEntity.class).addPart(side, type);
    }

    /** A part mounted without a cable (sneak-used on the block it faces): a bus with no core. */
    static Part lonePart(GameTestHelper h, BlockPos rel, Direction side, PartType type) {
        if (!(h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof CableBusBlockEntity)) {
            h.setBlock(rel, ModBlocks.CABLE.get());
            h.getBlockEntity(rel, CableBusBlockEntity.class).setCore(false);
        }
        return h.getBlockEntity(rel, CableBusBlockEntity.class).addPart(side, type);
    }

    static int count(Container container, Item item) {
        int n = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Places a fully charged Power Cell so the network can run. */
    static PowerCellBlockEntity powerCell(GameTestHelper h, BlockPos rel, int energy) {
        h.setBlock(rel, ModBlocks.POWER_CELL.get());
        PowerCellBlockEntity cell = h.getBlockEntity(rel, PowerCellBlockEntity.class);
        cell.setEnergy(energy);
        return cell;
    }

    static void powered(GameTestHelper h, BlockPos rel) {
        powerCell(h, rel, PowerCellBlockEntity.CAPACITY);
    }

    static StorageNetwork network(GameTestHelper h, BlockPos rel) {
        StorageNetwork net = NetworkManager.get(h.getLevel(), h.absolutePos(rel));
        h.assertTrue(net != null, "expected a network at " + rel);
        return net;
    }

    /** A Chest Link exposes the chest it faces; insert and extract go straight to the chest. */
    private static void chestLinkStorage(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.CHEST_LINK);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.TERMINAL.get());
        powered(h, new BlockPos(3, 1, 1));
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 10));

        StorageNetwork net = network(h, new BlockPos(3, 1, 0));
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        h.assertValueEqual(net.count(iron), 10L, "iron seen by network");
        h.assertValueEqual(net.insert(ItemResource.of(Items.DIAMOND), 5, false), 5L, "diamonds inserted");
        h.assertValueEqual(count(chest, Items.DIAMOND), 5, "diamonds in chest");
        h.assertValueEqual(net.extract(iron, 4, false), 4L, "iron extracted");
        h.assertValueEqual(count(chest, Items.IRON_INGOT), 6, "iron left in chest");
        h.assertValueEqual(net.extract(iron, 100, true), 6L, "simulated extract is capped");
        h.assertValueEqual(count(chest, Items.IRON_INGOT), 6, "simulation changed nothing");
        h.succeed();
    }

    /** Disks respect capacity, and keep their contents when removed and reinserted. */
    private static void diskDriveCapacity(GameTestHelper h) {
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        powered(h, new BlockPos(1, 1, 1));
        DiskDriveBlockEntity drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));

        StorageNetwork net = network(h, new BlockPos(1, 1, 0));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(net.insert(cobble, 5000, false), 4096L, "iron disk capacity");
        h.assertValueEqual(net.extract(cobble, 96, false), 96L, "extracted");
        h.assertValueEqual(net.count(cobble), 4000L, "remaining");

        ItemStack disk = drive.getDisks().removeItemNoUpdate(0);
        h.assertValueEqual(net.count(cobble), 0L, "removed disk is offline");
        drive.getDisks().setItem(3, disk);
        h.assertValueEqual(net.count(cobble), 4000L, "contents survive moving the disk");

        // Type limit: an iron disk holds at most 64 item types.
        drive.getDisks().setItem(4, new ItemStack(ModItems.IRON_DISK.get()));
        int accepted = 0;
        for (Item item : new Item[]{Items.OAK_LOG, Items.BIRCH_LOG}) {
            accepted += (int) net.insert(ItemResource.of(item), 1, false);
        }
        h.assertValueEqual(accepted, 2, "second disk accepts new types");
        h.succeed();
    }

    /** New items go to disks first; items already in a chest keep stacking there. */
    private static void disksFillBeforeChests(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.CHEST_LINK);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(2, 1, 1));
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 1));
        h.getBlockEntity(new BlockPos(2, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.GOLD_DISK.get()));

        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        net.insert(ItemResource.of(Items.STONE), 32, false);
        net.insert(ItemResource.of(Items.GOLD_INGOT), 10, false);
        h.assertValueEqual(count(chest, Items.STONE), 0, "stone went to the disk");
        h.assertValueEqual(count(chest, Items.GOLD_INGOT), 11, "gold stacked with existing gold");
        h.assertValueEqual(net.count(ItemResource.of(Items.STONE)), 32L, "stone stored");
        h.succeed();
    }

    /** Breaking a cable splits a network; replacing it joins them again. */
    private static void networkSplitAndMerge(GameTestHelper h) {
        BlockPos a = new BlockPos(0, 1, 0);
        BlockPos mid = new BlockPos(1, 1, 0);
        BlockPos b = new BlockPos(2, 1, 0);
        h.setBlock(a, ModBlocks.CABLE.get());
        h.setBlock(mid, ModBlocks.CABLE.get());
        h.setBlock(b, ModBlocks.CABLE.get());
        StorageNetwork whole = network(h, a);
        h.assertTrue(whole == network(h, b), "connected cables share one network");
        h.assertValueEqual(whole.size(), 3, "network size");

        h.setBlock(mid, Blocks.AIR);
        h.assertTrue(!whole.isValid(), "old network invalidated");
        StorageNetwork left = network(h, a);
        StorageNetwork right = network(h, b);
        h.assertTrue(left != right, "split networks are separate");

        h.setBlock(mid, ModBlocks.TERMINAL.get());
        h.assertTrue(network(h, a) == network(h, b), "devices connect without cable");
        h.succeed();
    }

    /** Importer pulls from chest A into a disk; Exporter pushes the filtered item into chest B. */
    private static void importExport(GameTestHelper h) {
        BlockPos chestA = new BlockPos(0, 1, 0);
        BlockPos chestB = new BlockPos(2, 1, 2);
        h.setBlock(chestA, Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.IMPORTER);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.DISK_DRIVE.get());
        part(h, new BlockPos(2, 1, 1), Direction.SOUTH, PartType.EXPORTER);
        h.setBlock(chestB, Blocks.CHEST);
        powered(h, new BlockPos(3, 1, 1));
        h.getBlockEntity(new BlockPos(3, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        ((TransferPart) h.getBlockEntity(new BlockPos(2, 1, 1), CableBusBlockEntity.class).getPart(Direction.SOUTH)).setFilter(0, new ItemStack(Items.IRON_INGOT));

        ChestBlockEntity a = h.getBlockEntity(chestA, ChestBlockEntity.class);
        a.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
        a.setItem(1, new ItemStack(Items.COAL, 5));
        ChestBlockEntity b = h.getBlockEntity(chestB, ChestBlockEntity.class);

        h.succeedWhen(() -> {
            h.assertValueEqual(count(a, Items.IRON_INGOT), 0, "iron left in chest A");
            h.assertValueEqual(count(a, Items.COAL), 0, "coal left in chest A");
            h.assertValueEqual(count(b, Items.IRON_INGOT), 20, "iron exported to chest B");
            h.assertValueEqual(count(b, Items.COAL), 0, "coal is not in the exporter filter");
            h.assertValueEqual(network(h, new BlockPos(2, 1, 0)).count(ItemResource.of(Items.COAL)), 5L, "coal stored on disk");
        });
    }

    /** A survival player beside an antenna on a disk network, holding a wireless terminal linked to it with these cards. */
    static net.minecraft.server.level.ServerPlayer wirelessPlayer(GameTestHelper h, Item... cards) {
        diskNetwork(h);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.ANTENNA.get());
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5)));
        ItemStack terminal = new ItemStack(ModItems.WIRELESS_TERMINAL.get());
        terminal.set(dev.ironvault.setup.ModComponents.WIRELESS_LINK.get(),
                net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0))));
        java.util.List<ItemStack> list = new java.util.ArrayList<>();
        for (Item card : cards) list.add(new ItemStack(card));
        terminal.set(dev.ironvault.setup.ModComponents.UPGRADES.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(list));
        player.getInventory().setSelectedSlot(4);
        player.getInventory().setItem(4, terminal);
        return player;
    }

    /** Restock keeps hotbar stacks full; the magnet pulls into the inventory or the network; pick block takes from it. */
    private static void wirelessCards(GameTestHelper h) {
        net.minecraft.server.level.ServerPlayer player = wirelessPlayer(h, ModItems.MAGNET_CARD.get(), ModItems.RESTOCK_CARD.get(),
                ModItems.PICK_BLOCK_CARD.get());
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemStack terminal = player.getInventory().getItem(4);
        h.assertTrue(dev.ironvault.item.WirelessCards.network(player, terminal) != null, "the terminal reaches its network");

        // Restock
        net.insert(ItemResource.of(Items.COBBLESTONE), 100, false);
        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        player.getInventory().setItem(1, new ItemStack(Items.DIAMOND_SWORD));
        dev.ironvault.item.WirelessCards.restock(player, terminal);
        h.assertValueEqual(player.getInventory().getItem(0).getCount(), 64, "the cobblestone stack is topped up");
        h.assertValueEqual(net.count(ItemResource.of(Items.COBBLESTONE)), 46L, "from the network");
        h.assertValueEqual(player.getInventory().getItem(1).getCount(), 1, "unstackable items are left alone");

        // Magnet, inventory mode (a new card's default)
        net.minecraft.world.phys.Vec3 at = player.position().add(3, 0, 0);
        net.minecraft.world.entity.item.ItemEntity gold = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.GOLD_INGOT, 3));
        gold.setNoPickUpDelay();
        h.getLevel().addFreshEntity(gold);
        dev.ironvault.item.WirelessCards.magnet(player, terminal);
        h.assertTrue(gold.isRemoved(), "the gold was picked up");
        h.assertValueEqual(player.getInventory().countItem(Items.GOLD_INGOT), 3, "into the inventory");

        // Magnet, network mode
        terminal.set(dev.ironvault.setup.ModComponents.MAGNET_MODE.get(), dev.ironvault.item.WirelessCards.MAGNET_NETWORK);
        net.minecraft.world.entity.item.ItemEntity iron = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 5));
        iron.setNoPickUpDelay();
        h.getLevel().addFreshEntity(iron);
        net.minecraft.world.entity.item.ItemEntity thrown = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 2));
        thrown.setDefaultPickUpDelay();
        h.getLevel().addFreshEntity(thrown);
        dev.ironvault.item.WirelessCards.magnet(player, terminal);
        h.assertTrue(iron.isRemoved(), "the iron was pulled in");
        h.assertValueEqual(net.count(ItemResource.of(Items.IRON_INGOT)), 5L, "into the network");
        h.assertTrue(!thrown.isRemoved(), "items that can't be picked up yet stay put");
        thrown.discard();

        // Off
        terminal.set(dev.ironvault.setup.ModComponents.MAGNET_MODE.get(), dev.ironvault.item.WirelessCards.MAGNET_OFF);
        net.minecraft.world.entity.item.ItemEntity left = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 1));
        left.setNoPickUpDelay();
        h.getLevel().addFreshEntity(left);
        dev.ironvault.item.WirelessCards.magnet(player, terminal);
        h.assertTrue(!left.isRemoved(), "the magnet can be switched off");
        left.discard();

        // Pick block
        BlockPos shelf = new BlockPos(3, 1, 3);
        h.setBlock(shelf, Blocks.BOOKSHELF);
        net.insert(ItemResource.of(Items.BOOKSHELF), 80, false);
        dev.ironvault.item.WirelessCards.pickFromNetwork(player, h.absolutePos(shelf));
        ItemStack picked = player.getInventory().getSelectedItem();
        h.assertTrue(picked.is(Items.BOOKSHELF), "pick block selected a bookshelf, got " + picked);
        h.assertValueEqual(picked.getCount(), 64, "a full stack came from the network");
        h.assertValueEqual(net.count(ItemResource.of(Items.BOOKSHELF)), 16L, "leaving the rest");
        h.assertTrue(player.getInventory().findSlotMatchingItem(terminal) != -1, "the terminal it displaced is still in the inventory");
        dev.ironvault.item.WirelessCards.pickFromNetwork(player, h.absolutePos(shelf));
        h.assertValueEqual(net.count(ItemResource.of(Items.BOOKSHELF)), 16L, "nothing more while one is in the inventory");

        // Out of range: nothing works
        player.setPos(player.position().add(500, 0, 0));
        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        dev.ironvault.item.WirelessCards.restock(player, terminal);
        h.assertValueEqual(player.getInventory().getItem(0).getCount(), 10, "no restocking out of range");
        h.succeed();
    }

    /** A Universal Card turns a wireless terminal into a Universal Terminal that keeps its tab and encoder on the item. */
    @SuppressWarnings("removal")
    private static void wirelessUniversalCard(GameTestHelper h) {
        net.minecraft.server.level.ServerPlayer player = wirelessPlayer(h, ModItems.UNIVERSAL_CARD.get());
        net.minecraft.world.InteractionHand hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        dev.ironvault.menu.TerminalHost host = dev.ironvault.item.WirelessTerminalItem.universalHost(player, hand);
        h.assertTrue(host != null && host.kind() == dev.ironvault.menu.TerminalKind.UNIVERSAL, "the card makes it a Universal Terminal");
        var crafting = host.createShownMenu(1, player.getInventory(), java.util.List.of());
        h.assertTrue(crafting instanceof dev.ironvault.menu.CraftingTerminalMenu, "it opens on the Crafting tab");
        var craftingMenu = (dev.ironvault.menu.CraftingTerminalMenu) crafting;
        h.assertTrue(craftingMenu.hasSidePanel() && craftingMenu.sideSlotCount() == dev.ironvault.item.WirelessTerminalItem.SLOTS,
                "...with the card slots");
        h.assertValueEqual(craftingMenu.universalTab(), dev.ironvault.menu.TerminalKind.CRAFTING, "...as a tab");

        // The terminal can't be moved while its screen is open
        int held = craftingMenu.playerSlotStart() + 27 + 4;
        craftingMenu.clicked(held, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        h.assertTrue(craftingMenu.getCarried().isEmpty() && player.getInventory().getItem(4).is(ModItems.WIRELESS_TERMINAL.get()),
                "clicking the terminal's own slot does nothing");
        craftingMenu.clicked(craftingMenu.playerSlotStart(), 4, net.minecraft.world.inventory.ContainerInput.SWAP, player);
        h.assertTrue(player.getInventory().getItem(4).is(ModItems.WIRELESS_TERMINAL.get()), "nor does a hotbar swap into it");

        host.setTab(dev.ironvault.menu.TerminalKind.PATTERN);
        h.assertValueEqual(player.getMainHandItem().get(dev.ironvault.setup.ModComponents.TERMINAL_TAB.get()),
                dev.ironvault.menu.TerminalKind.PATTERN, "the tab is kept on the item");
        var pattern = host.createShownMenu(1, player.getInventory(), java.util.List.of());
        h.assertTrue(pattern instanceof dev.ironvault.menu.PatternTerminalMenu, "the Pattern Encoding tab");
        host.encoder().patterns.setItem(dev.ironvault.crafting.PatternEncoder.BLANK, new ItemStack(ModItems.BLANK_PATTERN.get(), 7));
        host.encoder().inputs.setItem(0, new ItemStack(Items.OAK_LOG));

        dev.ironvault.menu.TerminalHost reopened = dev.ironvault.item.WirelessTerminalItem.universalHost(player, hand);
        h.assertValueEqual(reopened.tab(), dev.ironvault.menu.TerminalKind.PATTERN, "it reopens on the last tab");
        h.assertValueEqual(reopened.encoder().patterns.getItem(dev.ironvault.crafting.PatternEncoder.BLANK).getCount(), 7,
                "blank patterns are kept on the item");
        h.assertTrue(reopened.encoder().inputs.getItem(0).is(Items.OAK_LOG), "so is the grid");

        player.getMainHandItem().set(dev.ironvault.setup.ModComponents.UPGRADES.get(),
                net.minecraft.world.item.component.ItemContainerContents.EMPTY);
        h.assertTrue(dev.ironvault.item.WirelessTerminalItem.universalHost(player, hand) == null, "without the card it's a plain terminal");
        h.succeed();
    }

    /** A disk drive with an Iron Disk at (0,1,0) and a charged Power Cell at (1,1,0). */
    static StorageNetwork diskNetwork(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        return network(h, new BlockPos(0, 1, 0));
    }

    /** An Exporter listing #minecraft:logs keeps 10 of each log in its chest and leaves everything else. */
    private static void exporterKeepsTaggedItems(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        TransferPart exporter = (TransferPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.EXPORTER);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        exporter.setTags("#minecraft:logs");
        exporter.setKeep(10);
        net.insert(ItemResource.of(Items.OAK_LOG), 30, false);
        net.insert(ItemResource.of(Items.BIRCH_LOG), 30, false);
        net.insert(ItemResource.of(Items.COBBLESTONE), 5, false);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertValueEqual(count(chest, Items.OAK_LOG), 10, "oak logs kept in the chest");
                    h.assertValueEqual(count(chest, Items.BIRCH_LOG), 10, "birch logs kept in the chest");
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertValueEqual(count(chest, Items.OAK_LOG), 10, "no more than 10 oak logs");
                    h.assertValueEqual(count(chest, Items.BIRCH_LOG), 10, "no more than 10 birch logs");
                    h.assertValueEqual(count(chest, Items.COBBLESTONE), 0, "cobblestone is no log");
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 20L, "20 oak logs stay in the network");
                    // Taking some out of the chest makes it top up again
                    chest.removeItem(0, 4);
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.OAK_LOG) + count(chest, Items.BIRCH_LOG), 20, "topped up again"))
                .thenSucceed();
    }

    /**
     * An Importer in block mode with #c:ingots leaves the iron behind; a Storage Bus allowing #minecraft:logs takes
     * logs only, and in block mode with @minecraft takes nothing from vanilla.
     */
    private static void tagAndModFilters(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        BlockPos chestA = new BlockPos(0, 1, 2);
        h.setBlock(chestA, Blocks.CHEST);
        TransferPart importer = (TransferPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.IMPORTER);
        importer.setWhitelist(false);
        importer.setTags("#c:ingots");
        ChestBlockEntity a = h.getBlockEntity(chestA, ChestBlockEntity.class);
        a.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
        a.setItem(1, new ItemStack(Items.COAL, 8));

        BlockPos chestB = new BlockPos(0, 3, 0);
        h.setBlock(chestB, Blocks.CHEST);
        var bus = (dev.ironvault.bus.StorageBusPart) part(h, new BlockPos(0, 2, 0), Direction.UP, PartType.STORAGE_BUS);
        bus.setPriority(20); // above the disk drive's 10
        bus.setTags("#minecraft:logs");
        ChestBlockEntity b = h.getBlockEntity(chestB, ChestBlockEntity.class);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(a, Items.COAL), 0, "coal imported"))
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertValueEqual(count(a, Items.IRON_INGOT), 8, "ingots are blocked");
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(count(b, Items.COAL), 0, "the storage bus refuses coal");
                    h.assertValueEqual(n.insert(ItemResource.of(Items.OAK_LOG), 16, false), 16L, "logs stored");
                    h.assertValueEqual(count(b, Items.OAK_LOG), 16, "logs went to the storage bus first");
                    bus.toggleWhitelist();
                    bus.setTags("@minecraft");
                    h.assertValueEqual(n.insert(ItemResource.of(Items.STONE), 4, false), 4L, "stone stored");
                    h.assertValueEqual(count(b, Items.STONE), 0, "block mode with @minecraft keeps vanilla stone out");
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE)), 4L, "...so it went on the disk");
                })
                .thenSucceed();
    }

    /** With a Redstone Card an Exporter runs only with a signal, and in pulse mode moves once per pulse. */
    private static void redstoneCardControlsExporter(GameTestHelper h) {
        StorageNetwork net = diskNetwork(h);
        TransferPart exporter = (TransferPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.EXPORTER);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        exporter.setFilter(0, new ItemStack(Items.IRON_INGOT));
        exporter.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_CARD.get()));
        exporter.setRedstone(TransferPart.Redstone.HIGH);
        net.insert(ItemResource.of(Items.IRON_INGOT), 64, false);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        BlockPos lever = new BlockPos(1, 1, 1);
        h.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertValueEqual(count(chest, Items.IRON_INGOT), 0, "nothing without a signal");
                    h.assertValueEqual(exporter.status(), TransferPart.STATUS_REDSTONE, "it says it waits for redstone");
                    h.setBlock(lever, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.IRON_INGOT), 64, "exports with a signal"))
                .thenExecute(() -> {
                    h.setBlock(lever, Blocks.AIR);
                    chest.clearContent();
                    network(h, new BlockPos(0, 1, 0)).insert(ItemResource.of(Items.IRON_INGOT), 64, false);
                    exporter.setRedstone(TransferPart.Redstone.PULSE);
                })
                .thenIdle(5)
                .thenExecute(() -> h.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.IRON_INGOT), TransferPart.BASE_ITEMS_PER_TRANSFER, "one transfer"))
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertValueEqual(count(chest, Items.IRON_INGOT), TransferPart.BASE_ITEMS_PER_TRANSFER, "only one per pulse");
                    h.setBlock(lever, Blocks.AIR);
                })
                .thenIdle(5)
                .thenExecute(() -> h.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.IRON_INGOT), 2 * TransferPart.BASE_ITEMS_PER_TRANSFER, "a second pulse"))
                .thenSucceed();
    }

    /** A Level Emitter lights the lamp it faces while the network holds at least 10 iron, or (switched) less. */
    private static void levelEmitterSignals(GameTestHelper h) {
        StorageNetwork network = diskNetwork(h);
        var emitter = (dev.ironvault.bus.LevelEmitterPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.LEVEL_EMITTER);
        BlockPos lamp = new BlockPos(0, 1, 2);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        emitter.getFilter().setItem(0, new ItemStack(Items.IRON_INGOT));
        emitter.setThreshold(10);
        network.insert(ItemResource.of(Items.IRON_INGOT), 5, false);
        var LIT = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        h.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertBlockProperty(lamp, LIT, false);
                    network(h, new BlockPos(0, 1, 0)).insert(ItemResource.of(Items.IRON_INGOT), 5, false);
                })
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, true))
                .thenExecute(() -> {
                    h.assertValueEqual(emitter.signal(), 15, "full signal");
                    emitter.setBelow(true);
                })
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, false))
                .thenExecute(() -> {
                    network(h, new BlockPos(0, 1, 0)).extract(ItemResource.of(Items.IRON_INGOT), 1, false);
                })
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, LIT, true))
                .thenSucceed();
    }

    /** An Exporter set to craft if missing asks for planks when there are none, and stops at its keep amount. */
    private static void exporterCraftsMissing(GameTestHelper h) {
        craftingSetup(h, 4);
        TransferPart exporter = (TransferPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.EXPORTER);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        exporter.setFilter(0, new ItemStack(Items.OAK_PLANKS));
        exporter.setKeep(8);
        exporter.setCraft(true);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.OAK_PLANKS), 8, "planks crafted and exported"))
                .thenIdle(60)
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(count(chest, Items.OAK_PLANKS), 8, "it stops at 8");
                    h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 2L, "two logs made the 8 planks");
                    h.assertValueEqual(n.count(ItemResource.of(Items.OAK_PLANKS)), 0L, "no planks left over");
                })
                .thenSucceed();
    }

    /** Without a charged Power Cell the network sees no storage; charging it brings everything back. */
    private static void unpoweredNetworkIsOffline(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.CHEST_LINK);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.TERMINAL.get());
        h.getBlockEntity(chestPos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);

        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        h.assertTrue(!net.isPowered(), "no Power Cell: offline");
        h.assertValueEqual(net.count(iron), 0L, "offline network shows nothing");
        h.assertValueEqual(net.insert(iron, 5, false), 0L, "offline network accepts nothing");

        PowerCellBlockEntity cell = powerCell(h, new BlockPos(2, 1, 1), 0);
        net = network(h, new BlockPos(2, 1, 0));
        h.assertTrue(!net.isPowered(), "empty Power Cell: still offline");

        cell.setEnergy(1_000);
        h.runAfterDelay(1, () -> {
            StorageNetwork charged = network(h, new BlockPos(2, 1, 0));
            h.assertTrue(charged.isPowered(), "charged Power Cell: online");
            h.assertValueEqual(charged.count(iron), 10L, "items are back");
            h.succeed();
        });
    }

    /** Devices draw their upkeep every tick; when the cell runs dry the network shuts down. */
    private static void upkeepDrainsPowerCell(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.CHEST_LINK); // 1 FE/t
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.TERMINAL.get());                         // 1 FE/t
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(2, 1, 1), 100);
        StorageNetwork net = network(h, new BlockPos(2, 1, 0));
        h.assertValueEqual(net.upkeep(), 2, "chest link + terminal upkeep");
        h.runAfterDelay(20, () -> {
            h.assertTrue(cell.getEnergy() < 100 && cell.getEnergy() >= 50,
                    "cell should drain by about 2 FE/t, has " + cell.getEnergy());
            h.succeedWhen(() -> {
                h.assertTrue(cell.getEnergy() < 2, "cell drained, has " + cell.getEnergy());
                h.assertTrue(!network(h, new BlockPos(2, 1, 0)).isPowered(), "network offline when drained");
            });
        });
    }

    /**
     * A Creative Power Cell runs a network for free: a real cell beside it is not drained, and the totals shown
     * describe the real cells only. Take the creative cell away and the real cell pays the upkeep again.
     */
    private static void creativePowerCellRunsNetwork(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.getBlockEntity(chestPos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.CHEST_LINK);
        BlockPos terminal = new BlockPos(2, 1, 0);
        h.setBlock(terminal, ModBlocks.TERMINAL.get());
        BlockPos creativePos = new BlockPos(2, 1, 1);
        h.setBlock(creativePos, ModBlocks.CREATIVE_POWER_CELL.get());
        PowerCellBlockEntity creative = h.getBlockEntity(creativePos, PowerCellBlockEntity.class);
        PowerCellBlockEntity real = powerCell(h, new BlockPos(3, 1, 0), 100);
        StorageNetwork net = network(h, terminal);
        h.assertTrue(creative.isCreative(), "creative cell is creative");
        h.assertTrue(!real.isCreative(), "a plain cell is not");
        h.assertTrue(net.isPowered() && net.hasCreativePower(), "creative cell powers the network");
        h.assertValueEqual(net.storedEnergy(), 100L, "stored counts the real cell only");
        h.assertValueEqual(net.energyCapacity(), (long) PowerCellBlockEntity.CAPACITY, "capacity counts the real cell only");
        h.assertValueEqual(creative.getEnergyHandler().getAmountAsLong(), (long) PowerCellBlockEntity.CAPACITY, "reads full to other mods");
        h.assertValueEqual(net.count(ItemResource.of(Items.IRON_INGOT)), 10L, "storage is online");
        h.runAfterDelay(40, () -> {
            StorageNetwork later = network(h, terminal);
            h.assertTrue(later.isPowered(), "still powered after 40 ticks");
            h.assertValueEqual(real.getEnergy(), 100, "real cell untouched while the creative cell runs the network");
            h.assertValueEqual(h.getBlockState(creativePos).getValue(dev.ironvault.power.PowerCellBlock.CHARGE), 4, "gauge shows full");
            h.setBlock(creativePos, Blocks.AIR);
            h.succeedWhen(() -> {
                StorageNetwork without = network(h, terminal);
                h.assertTrue(!without.hasCreativePower(), "creative cell gone");
                h.assertTrue(real.getEnergy() < 100, "real cell pays the upkeep again, has " + real.getEnergy());
            });
        });
    }

    /** A Coal Generator burns fuel and pushes FE into an adjacent Power Cell. */
    private static void coalGeneratorChargesCell(GameTestHelper h) {
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(0, 1, 0), 0);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.COAL_GENERATOR.get());
        CoalGeneratorBlockEntity gen = h.getBlockEntity(new BlockPos(1, 1, 0), CoalGeneratorBlockEntity.class);
        gen.getFuel().setItem(0, new ItemStack(Items.COAL, 2));
        h.succeedWhen(() -> {
            h.assertTrue(cell.getEnergy() >= 2_000, "cell charged to at least 2,000 FE, has " + cell.getEnergy());
            h.assertValueEqual(gen.getFuel().getItem(0).getCount(), 1, "one coal burned so far");
            h.assertTrue(h.getBlockState(new BlockPos(1, 1, 0)).getValue(CoalGeneratorBlock.LIT), "generator shows as lit");
        });
    }

    /** Four Stack Upgrades let an Importer move 256 items in a single transfer. */
    private static void stackUpgradesSpeedUpImporter(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.IMPORTER);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(2, 1, 1));
        h.getBlockEntity(new BlockPos(2, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        TransferPart importer = (TransferPart) h.getBlockEntity(new BlockPos(1, 1, 0), CableBusBlockEntity.class).getPart(Direction.WEST);
        for (int i = 0; i < 4; i++) importer.getUpgrades().setItem(i, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(importer.itemsPerTransfer(), 256, "items per transfer with 4 stack upgrades");
        h.assertValueEqual(importer.energyUpkeep(), 6, "upkeep with 4 upgrades");
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        for (int i = 0; i < 4; i++) chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        // Without upgrades this would take 16 transfers (160 ticks); with them it is one transfer.
        h.runAfterDelay(12, () -> {
            h.assertValueEqual(count(chest, Items.COBBLESTONE), 0, "cobblestone left in chest");
            h.succeed();
        });
    }

    /** A disk copied in creative shares its contents id; the network must not count it twice. */
    private static void copiedDiskCountedOnce(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        DiskDriveBlockEntity drive = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        ItemResource dirt = ItemResource.of(Items.DIRT);
        net.insert(dirt, 100, false);
        drive.getDisks().setItem(1, drive.getDisks().getItem(0).copy());
        h.assertValueEqual(net.count(dirt), 100L, "copied disk counted once");
        h.succeed();
    }

    /** An offline network waits for a second's worth of upkeep before restarting (no flicker). */
    private static void restartNeedsBuffer(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.TERMINAL.get());                 // 1 FE/t
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(1, 1, 0), 0);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(!net.isPowered(), "starts offline");
        cell.setEnergy(5); // enough for this tick, but less than 20 ticks of upkeep
        h.runAfterDelay(1, () -> {
            h.assertTrue(!network(h, new BlockPos(0, 1, 0)).isPowered(), "stays offline below the restart buffer");
            cell.setEnergy(100);
            h.runAfterDelay(1, () -> {
                h.assertTrue(network(h, new BlockPos(0, 1, 0)).isPowered(), "restarts once buffered");
                h.succeed();
            });
        });
    }

    /**
     * Reported bug: an Importer placed next to a chest never pulled from it. Now Importers are parts:
     * sneak-using one on a chest's face mounts it as a thin plate in the space in front, facing the chest.
     */
    private static void importerPlacedOnCableFacesChest(GameTestHelper h) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        BlockPos busPos = new BlockPos(1, 1, 0);
        h.setBlock(chestPos, Blocks.CHEST);
        h.setBlock(busPos, Blocks.AIR); // the test arena is padded with barriers
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(3, 1, 1));
        h.getBlockEntity(new BlockPos(3, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 10));

        // Sneak-use the Importer on the chest's east face, as a player would.
        net.minecraft.world.entity.player.Player player = h.makeMockServerPlayerInLevel();
        net.minecraft.world.phys.Vec3 away = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 4)));
        player.setPos(away.x, away.y, away.z);
        player.setShiftKeyDown(true);
        ItemStack importer = new ItemStack(ModItems.IMPORTER.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, importer);
        BlockPos clicked = h.absolutePos(chestPos);
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(clicked).add(0.5, 0, 0), Direction.EAST, clicked, false);
        importer.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));

        CableBusBlockEntity bus = h.getBlockEntity(busPos, CableBusBlockEntity.class);
        h.assertTrue(!bus.hasCore(), "a part placed on a chest needs no cable core");
        h.assertTrue(bus.getPart(Direction.WEST) instanceof TransferPart t && t.isImporter(), "importer mounted facing the chest");
        // Mounted on the chest alone, it only touches the chest: the cable beside its space doesn't reach it
        h.assertTrue(network(h, busPos) != network(h, new BlockPos(2, 1, 0)), "not joined to the cable beside it");
        // A Cable used on the importer's space puts a cable in with it, which joins them
        ItemStack cable = new ItemStack(ModItems.CABLE.get());
        player.setShiftKeyDown(false);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cable);
        BlockPos busAbs = h.absolutePos(busPos);
        cable.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(busAbs), Direction.UP, busAbs, false)));
        h.assertTrue(bus.hasCore(), "the cable went in");
        h.succeedWhen(() -> h.assertValueEqual(count(chest, Items.IRON_INGOT), 0, "iron left in chest"));
    }

    /** A Vault Chest on its own costs nothing to run, so it works with no Power Cell; Copper Disks hold 1,024 items. */
    private static void vaultChestNeedsNoPower(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.VAULT_CHEST.get());
        dev.ironvault.block.entity.VaultChestBlockEntity chest = h.getBlockEntity(pos, dev.ironvault.block.entity.VaultChestBlockEntity.class);
        chest.getDisk().setItem(0, new ItemStack(ModItems.COPPER_DISK.get()));
        StorageNetwork net = network(h, pos);
        h.assertTrue(net.isPowered(), "a lone Vault Chest needs no power");
        h.assertValueEqual(net.insert(ItemResource.of(Items.OAK_LOG), 2000, false), 1024L, "copper disk capacity");
        h.assertValueEqual(chest.getNetwork().count(ItemResource.of(Items.OAK_LOG)), 1024L, "terminal view of the chest");
        // Connecting a Terminal (1 FE/t) makes the network need power.
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.TERMINAL.get());
        h.assertTrue(!network(h, pos).isPowered(), "with a Terminal attached, power is required");
        h.succeed();
    }

    /** The Vault Chest recipe (planks around a Copper Disk) yields a chest with that disk installed. */
    private static void craftedVaultChestHasDisk(GameTestHelper h) {
        var level = h.getLevel();
        java.util.List<ItemStack> grid = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(new ItemStack(i == 4 ? ModItems.COPPER_CHIP.get() : i == 1 ? Items.GLASS_PANE
                    : i == 3 || i == 5 ? ModItems.CABLE.get() : Items.OAK_PLANKS.asItem()));
        }
        var input = CraftingInput.of(3, 3, grid);
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        h.assertTrue(recipe.isPresent(), "vault chest recipe found");
        ItemStack result = recipe.get().value().assemble(input);
        h.assertTrue(result.is(ModItems.VAULT_CHEST.get()), "result is a Vault Chest");
        var contents = result.get(net.minecraft.core.component.DataComponents.CONTAINER);
        h.assertTrue(contents != null && contents.nonEmptyItemCopyStream().anyMatch(st -> st.is(ModItems.COPPER_DISK.get())),
                "crafted Vault Chest contains a Copper Disk");
        h.succeed();
    }

    /** Storage Bus: the filter limits inserts, higher priority fills first, Insert Only hides contents. */
    private static void storageBusFilterPriorityAccess(GameTestHelper h) {
        BlockPos chestA = new BlockPos(0, 1, 0);
        BlockPos chestB = new BlockPos(0, 1, 2);
        h.setBlock(chestA, Blocks.CHEST);
        h.setBlock(chestB, Blocks.CHEST);
        dev.ironvault.bus.StorageBusPart busA = (dev.ironvault.bus.StorageBusPart) part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.STORAGE_BUS);
        dev.ironvault.bus.StorageBusPart busB = (dev.ironvault.bus.StorageBusPart) part(h, new BlockPos(1, 1, 2), Direction.WEST, PartType.STORAGE_BUS);
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.CABLE.get());
        powered(h, new BlockPos(2, 1, 1));
        ChestBlockEntity a = h.getBlockEntity(chestA, ChestBlockEntity.class);
        ChestBlockEntity b = h.getBlockEntity(chestB, ChestBlockEntity.class);

        busA.setFilter(0, new ItemStack(Items.DIAMOND));   // A only accepts diamonds
        busB.setPriority(5);                              // B fills first
        StorageNetwork net = network(h, new BlockPos(1, 1, 1));
        net.insert(ItemResource.of(Items.DIAMOND), 10, false);
        net.insert(ItemResource.of(Items.STONE), 10, false);
        h.assertValueEqual(count(b, Items.DIAMOND), 10, "diamonds go to the higher-priority bus");
        h.assertValueEqual(count(a, Items.STONE), 0, "filtered bus refuses stone");
        h.assertValueEqual(count(b, Items.STONE), 10, "stone goes to the unfiltered bus");

        busB.setAccess(dev.ironvault.bus.StorageBusPart.Access.INSERT_ONLY);
        h.assertValueEqual(net.count(ItemResource.of(Items.STONE)), 0L, "insert-only contents are hidden");
        h.assertValueEqual(net.extract(ItemResource.of(Items.STONE), 5, false), 0L, "insert-only cannot be extracted");
        h.succeed();
    }

    /** Wireless terminals need a Wireless Antenna; Range Upgrades extend it, a Dimensional Upgrade removes the limit. */
    private static void antennaRange(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.TERMINAL.get());
        powered(h, new BlockPos(1, 1, 0));
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.SimpleContainer noCards = new net.minecraft.world.SimpleContainer(4);
        java.util.function.DoubleConsumer moveTo = dx -> {
            net.minecraft.world.phys.Vec3 p = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 1, 0))).add(dx, 0, 0);
            player.setPos(p.x, p.y, p.z);
        };
        moveTo.accept(10);
        h.assertTrue(!dev.ironvault.item.WirelessTerminalItem.canReach(player, network(h, new BlockPos(0, 1, 0)), noCards), "no antenna: no wireless");

        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.ANTENNA.get());
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(dev.ironvault.item.WirelessTerminalItem.canReach(player, net, noCards), "10 blocks from antenna: in range");
        moveTo.accept(100);
        h.assertTrue(!dev.ironvault.item.WirelessTerminalItem.canReach(player, net, noCards), "100 blocks: out of base range");
        dev.ironvault.block.entity.AntennaBlockEntity antenna = h.getBlockEntity(new BlockPos(2, 1, 0), dev.ironvault.block.entity.AntennaBlockEntity.class);
        antenna.getUpgrades().setItem(0, new ItemStack(ModItems.RANGE_UPGRADE.get()));
        h.assertValueEqual(antenna.range(), 128, "range with one Range Upgrade");
        h.assertTrue(dev.ironvault.item.WirelessTerminalItem.canReach(player, net, noCards), "100 blocks: in range with a Range Upgrade");
        antenna.getUpgrades().setItem(1, new ItemStack(ModItems.DIMENSIONAL_UPGRADE.get()));
        moveTo.accept(100000);
        h.assertTrue(dev.ironvault.item.WirelessTerminalItem.canReach(player, net, noCards), "dimensional: unlimited range");
        h.succeed();
    }

    static ItemStack pattern(Item output, int count, Item... grid) {
        java.util.List<ItemStack> inputs = new java.util.ArrayList<>();
        for (Item item : grid) inputs.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        ItemStack stack = new ItemStack(ModItems.ENCODED_PATTERN.get());
        stack.set(dev.ironvault.setup.ModComponents.PATTERN.get(),
                new dev.ironvault.crafting.PatternData(inputs, new ItemStack(output, count)));
        return stack;
    }

    /** A drive with logs, an Autocrafter with plank and chest patterns, and a Power Cell. */
    static dev.ironvault.crafting.AutocrafterBlockEntity craftingSetup(GameTestHelper h, int logs) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        Item P = Items.OAK_PLANKS, A = Items.AIR;
        crafter.getPatterns().setItem(0, pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG, A, A, A, A, A, A, A, A));
        crafter.getPatterns().setItem(1, pattern(Items.CHEST, 1, P, P, P, P, A, P, P, P, P));
        if (logs > 0) network(h, new BlockPos(0, 1, 0)).insert(ItemResource.of(Items.OAK_LOG), logs, false);
        return crafter;
    }

    /** Requesting 2 chests crafts 16 planks from 4 logs first (a sub-craft), then the chests. */
    private static void autocraftChestsFromLogs(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 10);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        h.assertTrue(net.patterns().containsKey(ItemResource.of(Items.CHEST)), "chests are craftable");
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CHEST), 2, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan is possible");
        h.assertValueEqual(plan.reserve.get(ItemResource.of(Items.OAK_LOG)), 4L, "logs reserved");
        h.assertValueEqual(plan.steps.size(), 2, "two steps: planks then chests");
        var job = dev.ironvault.crafting.CraftingJob.start(plan, net, null);
        h.assertTrue(job != null, "job started");
        h.assertValueEqual(net.count(ItemResource.of(Items.OAK_LOG)), 6L, "logs taken out of storage while crafting");
        crafter.addJob(job);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.CHEST)), 2L, "chests crafted into storage");
            h.assertValueEqual(n.count(ItemResource.of(Items.OAK_PLANKS)), 0L, "no planks left over");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
        });
    }

    /** Without logs, the preview lists them as missing and nothing starts. */
    private static void autocraftReportsMissing(GameTestHelper h) {
        craftingSetup(h, 0);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CHEST), 1, net.resourceSnapshot(), net.patterns());
        h.assertTrue(!plan.isPossible(), "not possible without logs");
        h.assertValueEqual(plan.missing.get(ItemResource.of(Items.OAK_LOG)), 2L, "2 logs missing (8 planks)");
        h.succeed();
    }

    /** A job saved halfway (as on a world save) and loaded again still finishes. */
    private static void autocraftJobSurvivesReload(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 8);
        StorageNetwork network = network(h, new BlockPos(0, 1, 0));
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CHEST), 4, network.resourceSnapshot(), network.patterns());
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, network, null));
        var registries = h.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag saved = crafter.saveWithoutMetadata(registries);
        h.setBlock(new BlockPos(1, 1, 0), Blocks.AIR); // breaking would drop the buffer; we restore from the save instead
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        dev.ironvault.crafting.AutocrafterBlockEntity restored = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
        h.assertValueEqual(restored.queueSize(), 1, "job restored from save");
        h.succeedWhen(() -> h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.CHEST)), 4L, "chests crafted after reload"));
    }

    /** Any full block + one Cable = 4 facades of that block; non-full blocks don't qualify. */
    private static void facadeRecipe(GameTestHelper h) {
        var level = h.getLevel();
        java.util.function.Function<Item, ItemStack> craft = block -> {
            java.util.List<ItemStack> grid = new java.util.ArrayList<>();
            for (int i = 0; i < 9; i++) {
                grid.add(i == 4 ? new ItemStack(block) : (i % 2 == 1) ? new ItemStack(ModItems.CABLE.get()) : ItemStack.EMPTY);
            }
            var input = CraftingInput.of(3, 3, grid);
            return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
        };
        ItemStack bricks = craft.apply(Items.STONE_BRICKS);
        h.assertTrue(bricks.is(ModItems.FACADE.get()) && bricks.getCount() == 4, "4 cables around stone bricks = 4 facades");
        h.assertTrue(dev.ironvault.bus.FacadeItem.stateOf(bricks).is(Blocks.STONE_BRICKS), "facade remembers its block");
        h.assertTrue(craft.apply(Items.TORCH).isEmpty(), "torches cannot become facades");
        h.succeed();
    }

    /** Water as a fluid resource (made on use: components are not bound while this class loads). */
    static net.neoforged.neoforge.transfer.fluid.FluidResource water() {
        return net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
    }

    /** Fluid disks hold a bucket per item of the tier's capacity, take no items, and keep their contents. */
    private static void fluidDiskStorage(GameTestHelper h) {
        BlockPos drivePos = new BlockPos(0, 1, 0);
        h.setBlock(drivePos, ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        powered(h, new BlockPos(1, 1, 1));
        DiskDriveBlockEntity drive = h.getBlockEntity(drivePos, DiskDriveBlockEntity.class);
        drive.getDisks().setItem(0, new ItemStack(ModItems.IRON_FLUID_DISK.get()));

        StorageNetwork net = network(h, new BlockPos(1, 1, 0));
        h.assertValueEqual(net.insert(ItemResource.of(Items.COBBLESTONE), 10, false), 0L, "a fluid disk takes no items");
        h.assertValueEqual(net.insertFluid(water(), 5_000_000, false), 4_096_000L, "iron fluid disk capacity in mB");
        h.assertValueEqual(net.extractFluid(water(), 96_000, false), 96_000L, "extracted");
        h.assertValueEqual(net.countFluid(water()), 4_000_000L, "remaining");

        ItemStack disk = drive.getDisks().removeItemNoUpdate(0);
        h.assertValueEqual(net.countFluid(water()), 0L, "removed disk is offline");
        drive.getDisks().setItem(5, disk);
        h.assertValueEqual(net.countFluid(water()), 4_000_000L, "contents survive moving the disk");

        drive.getDisks().setItem(1, new ItemStack(ModItems.IRON_DISK.get()));
        h.assertValueEqual(net.insert(ItemResource.of(Items.COBBLESTONE), 10, false), 10L, "items go to the item disk");
        h.assertValueEqual(net.fluidSnapshot().size(), 1, "only fluids in the fluid snapshot");
        h.succeed();
    }

    /** An Importer drains a water cauldron onto a fluid disk; an Exporter with a water bucket in its filter fills an empty one. */
    private static void fluidImportExport(GameTestHelper h) {
        BlockPos full = new BlockPos(0, 1, 0);
        BlockPos empty = new BlockPos(2, 1, 2);
        h.setBlock(full, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        part(h, new BlockPos(1, 1, 0), Direction.WEST, PartType.IMPORTER);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.DISK_DRIVE.get());
        TransferPart exporter = (TransferPart) part(h, new BlockPos(2, 1, 1), Direction.SOUTH, PartType.EXPORTER);
        h.setBlock(empty, Blocks.CAULDRON);
        powered(h, new BlockPos(3, 1, 1));
        h.getBlockEntity(new BlockPos(3, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.COPPER_FLUID_DISK.get()));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertBlockPresent(Blocks.CAULDRON, full);
                    h.assertValueEqual(network(h, new BlockPos(2, 1, 0)).countFluid(water()), 1_000L, "water stored on the disk");
                })
                // Only now list water in the Exporter, so the import is checked first
                .thenExecute(() -> exporter.setFilter(0, new ItemStack(Items.WATER_BUCKET)))
                .thenWaitUntil(() -> {
                    h.assertBlockPresent(Blocks.WATER_CAULDRON, empty);
                    h.assertValueEqual(network(h, new BlockPos(2, 1, 0)).countFluid(water()), 0L, "water exported");
                })
                .thenSucceed();
    }

    /** A bucket fills from network fluid storage and empties back into it (the Terminal's fluid clicks). */
    private static void bucketFillAndEmpty(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.VAULT_CHEST.get());
        dev.ironvault.block.entity.VaultChestBlockEntity chest = h.getBlockEntity(pos, dev.ironvault.block.entity.VaultChestBlockEntity.class);
        chest.getDisk().setItem(0, new ItemStack(ModItems.COPPER_FLUID_DISK.get()));
        StorageNetwork net = network(h, pos);
        net.insertFluid(water(), 1_500, false);

        SimpleContainer hand = new SimpleContainer(1);
        hand.setItem(0, new ItemStack(Items.BUCKET));
        var slot = ItemAccess.forHandlerIndex(
                VanillaContainerWrapper.of(hand), 0);
        var bucket = slot.getCapability(Capabilities.Fluid.ITEM);
        h.assertTrue(bucket != null, "a bucket is a fluid container");
        h.assertValueEqual(dev.ironvault.menu.GridMenu.fill(net, bucket, water()), 1_000L, "filled one bucket");
        h.assertTrue(hand.getItem(0).is(Items.WATER_BUCKET), "the bucket now holds water");
        h.assertValueEqual(net.countFluid(water()), 500L, "500 mB left");
        h.assertValueEqual(dev.ironvault.menu.GridMenu.fill(net, bucket, water()), 0L, "a full bucket takes no more");

        var filled = slot.getCapability(Capabilities.Fluid.ITEM);
        h.assertValueEqual(dev.ironvault.menu.GridMenu.empty(net, filled), 1_000L, "emptied the bucket");
        h.assertTrue(hand.getItem(0).is(Items.BUCKET), "the bucket is empty again");
        h.assertValueEqual(net.countFluid(water()), 1_500L, "water back in storage");
        h.succeed();
    }

    /** A Terminal mounted on a cable sees the cable's network and drops the Terminal item when removed. */
    private static void terminalPartOnCable(GameTestHelper h) {
        BlockPos cable = new BlockPos(0, 1, 0);
        h.setBlock(cable, ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(0, 1, 1));
        h.getBlockEntity(new BlockPos(1, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        CableBusBlockEntity bus = h.getBlockEntity(cable, CableBusBlockEntity.class);
        Part part = bus.addPart(Direction.UP, PartType.CRAFTING_TERMINAL);
        h.assertTrue(part instanceof dev.ironvault.bus.TerminalPart, "a Crafting Terminal part");
        dev.ironvault.menu.GridHost host = (dev.ironvault.menu.GridHost) part;
        StorageNetwork net = network(h, cable);
        h.assertTrue(host.getNetwork() == net, "the panel uses the cable's network");
        net.insert(ItemResource.of(Items.IRON_INGOT), 7, false);
        h.assertValueEqual(host.getNetwork().count(ItemResource.of(Items.IRON_INGOT)), 7L, "the panel sees stored items");
        h.assertTrue(part.drops().stream().anyMatch(st -> st.is(ModItems.CRAFTING_TERMINAL.get())), "drops the Crafting Terminal item");
        h.assertTrue(part.energyUpkeep() == 2, "same upkeep as the block");
        h.succeed();
    }

    /**
     * The Pattern Encoding Terminal: ghost clicks never take the player's items; a crafting grid encodes
     * onto a Blank Pattern; processing mode keeps amounts and rewrites the pattern in place; the terminal
     * keeps its grid through a save; and patterns saved before processing existed still load.
     */
    @SuppressWarnings("removal")
    private static void patternTerminalEncodes(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.PATTERN_TERMINAL.get());
        dev.ironvault.block.entity.TerminalBlockEntity terminal = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        dev.ironvault.crafting.PatternEncoder encoder = terminal.encoder();
        h.assertTrue(encoder != null, "the Pattern Encoding Terminal has an encoder");
        net.minecraft.world.entity.player.Player player = h.makeMockServerPlayerInLevel();
        var menu = new dev.ironvault.menu.PatternTerminalMenu(1, player.getInventory(), terminal, encoder);

        // Click a log into the grid: the slot shows one log, the player keeps all 5
        menu.setCarried(new ItemStack(Items.OAK_LOG, 5));
        menu.clicked(dev.ironvault.menu.PatternTerminalMenu.INPUT_START, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        h.assertValueEqual(menu.getCarried().getCount(), 5, "the carried logs are not used");
        h.assertValueEqual(encoder.inputs.getItem(0).getCount(), 1, "crafting mode uses one per slot");
        h.assertTrue(encoder.outputs.getItem(0).is(Items.OAK_PLANKS) && encoder.outputs.getItem(0).getCount() == 4, "result shows 4 planks");
        menu.setCarried(ItemStack.EMPTY);

        // Encode onto a Blank Pattern
        encoder.patterns.setItem(dev.ironvault.crafting.PatternEncoder.BLANK, new ItemStack(ModItems.BLANK_PATTERN.get(), 2));
        h.assertTrue(menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE), "encode pressed");
        ItemStack encoded = encoder.patterns.getItem(dev.ironvault.crafting.PatternEncoder.ENCODED);
        dev.ironvault.crafting.PatternData data = dev.ironvault.crafting.PatternItem.data(encoded);
        h.assertTrue(data != null && !data.processing() && data.output().is(Items.OAK_PLANKS), "a crafting pattern for planks");
        h.assertValueEqual(encoder.patterns.getItem(dev.ironvault.crafting.PatternEncoder.BLANK).getCount(), 1, "one blank used");

        // Processing: 2 cobblestone -> 1 stone plus 1 gravel; encoding rewrites the pattern without a new blank
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_PROCESSING);
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_CLEAR);
        menu.setGhost(dev.ironvault.menu.PatternTerminalMenu.INPUT_START, new ItemStack(Items.COBBLESTONE, 2));
        menu.setGhost(dev.ironvault.menu.PatternTerminalMenu.OUTPUT_START, new ItemStack(Items.STONE));
        menu.setGhost(dev.ironvault.menu.PatternTerminalMenu.OUTPUT_START + 1, new ItemStack(Items.GRAVEL));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE);
        data = dev.ironvault.crafting.PatternItem.data(encoder.patterns.getItem(dev.ironvault.crafting.PatternEncoder.ENCODED));
        h.assertTrue(data != null && data.processing(), "rewritten as a processing pattern");
        h.assertValueEqual(data.inputCounts().get(ItemResource.of(Items.COBBLESTONE)), 2, "amounts are kept");
        h.assertTrue(data.output().is(Items.STONE) && data.byproducts().size() == 1, "stone, plus gravel as a byproduct");
        h.assertValueEqual(encoder.patterns.getItem(dev.ironvault.crafting.PatternEncoder.BLANK).getCount(), 1, "no blank used to rewrite");

        // The grid and patterns survive a save
        var registries = h.getLevel().registryAccess();
        net.minecraft.nbt.CompoundTag saved = terminal.saveWithoutMetadata(registries);
        h.setBlock(pos, Blocks.AIR);
        h.setBlock(pos, ModBlocks.PATTERN_TERMINAL.get());
        dev.ironvault.block.entity.TerminalBlockEntity restored = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
        h.assertTrue(restored.encoder().isProcessing(), "mode restored");
        h.assertValueEqual(restored.encoder().inputs.getItem(0).getCount(), 2, "ghost amounts restored");
        h.assertTrue(restored.encoder().drops().size() == 2, "drops the blank and encoded patterns, not the ghost items");

        // A pattern written by 0.3 (no "processing" field) still reads as a crafting pattern
        var ops = registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        com.google.gson.JsonObject old = com.google.gson.JsonParser.parseString(
                "{\"inputs\":[{\"id\":\"minecraft:oak_log\"}],\"output\":{\"id\":\"minecraft:oak_planks\",\"count\":4}}").getAsJsonObject();
        dev.ironvault.crafting.PatternData legacy = dev.ironvault.crafting.PatternData.CODEC.parse(ops, old).getOrThrow();
        h.assertTrue(!legacy.processing() && legacy.outputCount() == 4 && legacy.inputs().size() == 9, "0.3 pattern loads");
        h.succeed();
    }

    /**
     * An encoded pattern goes back to a Blank Pattern: encode an empty grid over it in the Pattern Encoding
     * Terminal, or sneak-use it in the air. A half-filled grid never wipes it, nor does sneak-using it on a block.
     */
    private static void patternsCanBeWiped(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.PATTERN_TERMINAL.get());
        dev.ironvault.block.entity.TerminalBlockEntity terminal = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        dev.ironvault.crafting.PatternEncoder encoder = terminal.encoder();
        net.minecraft.world.entity.player.Player player = h.makeMockServerPlayerInLevel();
        var menu = new dev.ironvault.menu.PatternTerminalMenu(1, player.getInventory(), terminal, encoder);
        int blankSlot = dev.ironvault.crafting.PatternEncoder.BLANK, encodedSlot = dev.ironvault.crafting.PatternEncoder.ENCODED;

        menu.setGhost(dev.ironvault.menu.PatternTerminalMenu.INPUT_START, new ItemStack(Items.OAK_LOG));
        encoder.patterns.setItem(blankSlot, new ItemStack(ModItems.BLANK_PATTERN.get(), 3));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE);
        h.assertTrue(dev.ironvault.crafting.PatternItem.data(encoder.patterns.getItem(encodedSlot)) != null, "a pattern was encoded");
        h.assertValueEqual(encoder.patterns.getItem(blankSlot).getCount(), 2, "one blank used");

        // A grid with no recipe (a lone stick) is a mistake, not a wipe
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_CLEAR);
        menu.setGhost(dev.ironvault.menu.PatternTerminalMenu.INPUT_START, new ItemStack(Items.STICK));
        h.assertTrue(menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE), "encode pressed");
        h.assertTrue(dev.ironvault.crafting.PatternItem.data(encoder.patterns.getItem(encodedSlot)) != null, "incomplete grid keeps the pattern");

        // An empty grid wipes it: the blank goes back on the blank stack
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_CLEAR);
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE);
        h.assertTrue(encoder.patterns.getItem(encodedSlot).isEmpty(), "encoded slot emptied");
        h.assertValueEqual(encoder.patterns.getItem(blankSlot).getCount(), 3, "the wiped pattern is a blank again");

        // Sneak-use: on a block nothing happens; in the air the pattern is wiped
        ItemStack pattern = new ItemStack(ModItems.ENCODED_PATTERN.get());
        pattern.set(dev.ironvault.setup.ModComponents.PATTERN.get(),
                new dev.ironvault.crafting.PatternData(java.util.List.of(new ItemStack(Items.OAK_LOG)), new ItemStack(Items.OAK_PLANKS, 4)));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pattern);
        player.setShiftKeyDown(true);
        BlockPos clicked = h.absolutePos(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        var onBlock = pattern.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        h.assertTrue(onBlock == net.minecraft.world.InteractionResult.FAIL, "sneak-use on a block is refused");
        h.assertTrue(player.getMainHandItem().is(ModItems.ENCODED_PATTERN.get()), "pattern kept after sneak-use on a block");
        pattern.getItem().use(h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(player.getMainHandItem().is(ModItems.BLANK_PATTERN.get()), "sneak-use in the air wipes the pattern");
        h.succeed();
    }

    /** The terminal search: names, @mod, #tag (or JEI's $tag), several words at once. */
    private static void terminalSearchByTag(GameTestHelper h) {
        java.util.function.BiPredicate<String, Item> item = (q, it) -> dev.ironvault.storage.SearchQuery.parse(q).matches(
                new ItemStack(it).getHoverName().getString(), net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getNamespace(),
                () -> ItemResource.of(it).typeHolder().tags().map(net.minecraft.tags.TagKey::location));
        h.assertTrue(item.test("#logs", Items.OAK_LOG), "#logs finds oak logs");
        h.assertTrue(!item.test("#logs", Items.OAK_PLANKS), "#logs leaves out planks");
        h.assertTrue(item.test("$minecraft:logs", Items.BIRCH_LOG), "JEI's $ works too, with a namespace");
        h.assertTrue(item.test("#c:ingots iron", Items.IRON_INGOT), "#c:ingots iron finds iron ingots");
        h.assertTrue(!item.test("#c:ingots iron", Items.GOLD_INGOT), "but not gold ingots");
        h.assertTrue(!item.test("#c:ingots iron", Items.IRON_BLOCK), "nor iron blocks");
        h.assertTrue(item.test("#C:INGOTS", Items.COPPER_INGOT), "case is ignored");
        h.assertTrue(item.test("@minecraft log", Items.SPRUCE_LOG), "mod and name together");
        h.assertTrue(!item.test("@create", Items.SPRUCE_LOG), "another mod's search leaves it out");
        h.assertTrue(item.test("#", Items.STONE) && item.test("", Items.STONE), "a lone # and an empty search match everything");
        h.assertTrue(!item.test("#no_such_tag", Items.STONE), "an unknown tag matches nothing");
        net.neoforged.neoforge.transfer.fluid.FluidResource water = net.neoforged.neoforge.transfer.fluid.FluidResource.of(
                net.minecraft.world.level.material.Fluids.WATER);
        h.assertTrue(dev.ironvault.storage.SearchQuery.parse("#water").matches("Water", "minecraft",
                () -> water.typeHolder().tags().map(net.minecraft.tags.TagKey::location)), "#water finds water");

        // ~ searches the tooltip: a Sharpness V sword's enchantment, and quotes keep words together
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
        String tooltip = dev.ironvault.storage.SearchQuery.tooltipText(sword, Item.TooltipContext.of(h.getLevel()), null, false);
        java.util.function.Predicate<String> swordMatches = q -> dev.ironvault.storage.SearchQuery.parse(q).matches(
                sword.getHoverName().getString(), "minecraft", java.util.stream.Stream::empty, () -> tooltip);
        h.assertTrue(swordMatches.test("~sharpness"), "~sharpness finds the enchanted sword: " + tooltip);
        h.assertTrue(!swordMatches.test("~smite"), "but ~smite doesn't");
        h.assertTrue(swordMatches.test("~SHARPNESS sword"), "a tooltip term and a name together, any case");
        h.assertTrue(swordMatches.test("~"), "a lone ~ matches everything");
        h.assertTrue(!item.test("~sharpness", Items.DIAMOND_SWORD), "a plain sword has no Sharpness");
        java.util.function.Predicate<String> lines = q -> dev.ironvault.storage.SearchQuery.parse(q).matches("Diamond Sword", "minecraft",
                java.util.stream.Stream::empty, () -> "Diamond Sword\nSharpness V\nUnbreaking III");
        h.assertTrue(lines.test("~\"sharpness v\""), "quotes keep words together");
        h.assertTrue(!lines.test("~\"sharpness iii\""), "...so the level has to go with its own enchantment");
        h.assertTrue(lines.test("\"diamond sword\""), "quoted names too");
        h.succeed();
    }

    /**
     * Pick block, and other mods naming a neighbour (Mekanism's side configuration asks getCloneItemStack),
     * see the part facing a machine rather than "Cable".
     */
    private static void cableBusNamesItsParts(GameTestHelper h) {
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 1, 4.5)));
        player.setXRot(-90); // looking at the sky, not at the bus
        BlockPos busPos = new BlockPos(1, 1, 1);
        h.setBlock(busPos, ModBlocks.CABLE.get());
        BlockPos abs = h.absolutePos(busPos);
        h.assertTrue(h.getBlockState(busPos).getCloneItemStack(abs, h.getLevel(), false, player).is(ModItems.CABLE.get()), "a bare cable is a Cable");

        h.setBlock(new BlockPos(1, 1, 0), Blocks.FURNACE);
        part(h, busPos, Direction.UP, PartType.TERMINAL);                 // faces air
        part(h, busPos, Direction.NORTH, PartType.PATTERN_PROVIDER);     // faces the furnace
        ItemStack named = h.getBlockState(busPos).getCloneItemStack(abs, h.getLevel(), false, player);
        h.assertTrue(named.is(ModItems.SLIM_PATTERN_PROVIDER.get()), "the part facing the machine names the bus, got " + named);
        h.succeed();
    }

    /**
     * A processing step: the Pattern Provider pushes cobblestone into the "machine" (a chest) next to it,
     * and the job waits. Stone coming back (pulled from the chest by the provider, or pushed into the
     * provider) completes it, and the crafting step that needs the stone runs after.
     */
    private static void processingPatternViaProvider(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var provider = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);

        ItemStack smelt = new ItemStack(ModItems.ENCODED_PATTERN.get());
        smelt.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE))));
        provider.logic().patterns().setItem(0, smelt);
        h.assertTrue(!crafter.getPatterns().canPlaceItem(0, smelt), "Autocrafters refuse processing patterns");
        Item S = Items.STONE, A = Items.AIR;
        crafter.getPatterns().setItem(0, pattern(Items.STONE_BRICKS, 4, S, S, A, S, S, A, A, A, A));

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 4, false);
        h.assertTrue(net.patterns().containsKey(ItemResource.of(Items.STONE)), "stone is craftable through the provider");
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.STONE_BRICKS), 4, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan: 4 cobblestone -> 4 stone -> 4 stone bricks");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));

        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.COBBLESTONE), 4, "the provider pushed 4 batches into the machine"))
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).awaitedOutputs().get(ItemResource.of(Items.STONE)), 4L, "the job waits for 4 stone");
                    // "Process": the machine holds 3 stone the provider can pull, and pushes 1 back itself
                    chest.clearContent();
                    chest.setItem(0, new ItemStack(Items.STONE, 3));
                    try (var tx = Transaction.openRoot()) {
                        provider.logic().itemHandler().insert(ItemResource.of(Items.STONE), 1, tx);
                        tx.commit();
                    }
                })
                .thenWaitUntil(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE_BRICKS)), 4L, "stone bricks crafted from the processed stone");
                    h.assertValueEqual(crafter.queueSize(), 0, "job finished");
                })
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE)), 0L, "every stone went into the bricks");
                    h.assertValueEqual(n.count(ItemResource.of(Items.COBBLESTONE)), 0L, "every cobblestone was processed");
                    h.assertValueEqual(count(chest, Items.STONE), 0, "the provider emptied the machine");
                })
                .thenSucceed();
    }

    /**
     * In blocking mode a provider sends a machine nothing while it still holds an input of one of the provider's
     * patterns: the next batch goes in only once the machine has used up the last one.
     */
    private static void patternProviderBlockingMode(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var provider = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        ItemStack smelt = new ItemStack(ModItems.ENCODED_PATTERN.get());
        smelt.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE))));
        provider.logic().patterns().setItem(0, smelt);
        provider.logic().setBlocking(true);

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 3, false);
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.STONE), 3, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan for stone");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        Runnable process = () -> {
            // The machine "cooks" what it holds and hands the stone back through the provider.
            chest.clearContent();
            try (var tx = Transaction.openRoot()) {
                provider.logic().itemHandler().insert(ItemResource.of(Items.STONE), 1, tx);
                tx.commit();
            }
        };
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.COBBLESTONE), 1, "one batch went in"))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertValueEqual(count(chest, Items.COBBLESTONE), 1, "no second batch while the first is still there");
                    process.run();
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.COBBLESTONE), 1, "the next batch once the machine was empty"))
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 1L, "the first stone came back");
                    process.run();
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.COBBLESTONE), 1, "the last batch"))
                .thenExecute(() -> {
                    process.run();
                    provider.logic().setBlocking(false);
                })
                .thenWaitUntil(() -> h.assertValueEqual(crafter.queueSize(), 0, "the job finished"))
                .thenExecute(() -> h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 3L, "all three stone"))
                .thenSucceed();
    }

    /**
     * The Slim Pattern Provider (a cable part) feeds only the machine it faces, takes the result back from
     * it, exposes its insert-only handler on that side only, and converts to and from the block by crafting.
     */
    private static void slimPatternProviderPart(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        BlockPos busPos = new BlockPos(0, 1, 1);
        h.setBlock(busPos, ModBlocks.CABLE.get());
        var part = (dev.ironvault.bus.PatternProviderPart) part(h, busPos, Direction.SOUTH, PartType.PATTERN_PROVIDER);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);   // the machine it faces
        h.setBlock(new BlockPos(0, 2, 1), Blocks.CHEST);   // a neighbour it must leave alone
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ChestBlockEntity machine = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        ChestBlockEntity other = h.getBlockEntity(new BlockPos(0, 2, 1), ChestBlockEntity.class);

        var level = h.getLevel();
        BlockPos abs = h.absolutePos(busPos);
        h.assertTrue(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, abs, Direction.SOUTH) != null,
                "the bus takes items in through the provider's side");
        h.assertTrue(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, abs, Direction.UP) == null,
                "...and nowhere else");

        ItemStack smelt = new ItemStack(ModItems.ENCODED_PATTERN.get());
        smelt.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE))));
        part.logic().patterns().setItem(0, smelt);
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 2, false);
        h.assertTrue(net.patterns().containsKey(ItemResource.of(Items.STONE)), "stone is craftable through the slim provider");
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.STONE), 2, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan: 2 cobblestone -> 2 stone");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));

        // Crafting turns the block into the part and back
        for (var pair : java.util.List.of(
                java.util.List.of(ModItems.PATTERN_PROVIDER.get(), ModItems.SLIM_PATTERN_PROVIDER.get()),
                java.util.List.of(ModItems.SLIM_PATTERN_PROVIDER.get(), ModItems.PATTERN_PROVIDER.get()))) {
            var input = CraftingInput.of(1, 1, java.util.List.of(new ItemStack(pair.get(0))));
            var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            h.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(pair.get(1)),
                    pair.get(0) + " crafts into " + pair.get(1));
        }

        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(machine, Items.COBBLESTONE), 2, "the part pushed both batches into the machine it faces"))
                .thenExecute(() -> {
                    h.assertValueEqual(count(other, Items.COBBLESTONE), 0, "nothing went into the other neighbour");
                    machine.clearContent();
                    machine.setItem(0, new ItemStack(Items.STONE, 2));
                    other.setItem(0, new ItemStack(Items.STONE, 5));
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(crafter.queueSize(), 0, "job finished");
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 2L, "the stone came back");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(count(machine, Items.STONE), 0, "the part emptied the machine");
                    h.assertValueEqual(count(other, Items.STONE), 5, "and left the other chest alone");
                })
                .thenSucceed();
    }

    /** Facades go on a cable's free side only: not on a bare wall, a cable-less part bus, or another facade. */
    private static void facadesOnlyOnCables(GameTestHelper h) {
        var level = h.getLevel();
        net.minecraft.world.entity.player.Player player = h.makeMockServerPlayerInLevel();
        ItemStack facade = dev.ironvault.bus.FacadeItem.create(Blocks.STONE_BRICKS.defaultBlockState());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, facade.copyWithCount(8));
        java.util.function.BiFunction<BlockPos, Direction, net.minecraft.world.InteractionResult> use = (rel, face) -> {
            BlockPos abs = h.absolutePos(rel);
            var hit = new net.minecraft.world.phys.BlockHitResult(abs.getCenter(), face, abs, false);
            return player.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND)
                    .useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        };

        BlockPos cable = new BlockPos(1, 1, 1);
        h.setBlock(cable, ModBlocks.CABLE.get());
        CableBusBlockEntity bus = h.getBlockEntity(cable, CableBusBlockEntity.class);
        use.apply(cable, Direction.UP);
        h.assertTrue(bus.getFacade(Direction.UP) != null, "a facade goes on a cable");
        use.apply(cable, Direction.UP);
        h.assertTrue(level.getBlockState(h.absolutePos(cable.above())).isAir(), "a second facade does not stack on the first");

        h.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
        use.apply(new BlockPos(3, 1, 1), Direction.UP);
        h.assertTrue(level.getBlockState(h.absolutePos(new BlockPos(3, 2, 1))).isAir(), "no facade on a bare wall");

        BlockPos partBus = new BlockPos(1, 1, 3);
        lonePart(h, partBus, Direction.DOWN, PartType.CHEST_LINK);
        use.apply(partBus, Direction.UP);
        h.assertTrue(h.getBlockEntity(partBus, CableBusBlockEntity.class).getFacade(Direction.UP) == null, "no facade on a bus without a cable");
        h.succeed();
    }

    /**
     * Providers run furnaces from any side: what cooks goes in the top, fuel in the side, and the result is
     * taken out of the bottom. A slim provider feeds a furnace side-on; a block provider feeds one from below
     * with logs, which burn but here must be cooked.
     */
    private static void patternProvidersRunFurnaces(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.CABLE.get());
        var part = (dev.ironvault.bus.PatternProviderPart) part(h, new BlockPos(0, 1, 1), Direction.SOUTH, PartType.PATTERN_PROVIDER);
        BlockPos sideFurnace = new BlockPos(0, 1, 2);
        h.setBlock(sideFurnace, Blocks.FURNACE);
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        BlockPos topFurnace = new BlockPos(1, 2, 1);
        h.setBlock(topFurnace, Blocks.FURNACE);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var block = h.getBlockEntity(new BlockPos(1, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);

        java.util.function.BiFunction<Item, Item, ItemStack> smelt = (in, out) -> {
            ItemStack p = new ItemStack(ModItems.ENCODED_PATTERN.get());
            p.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                    java.util.List.of(new ItemStack(in), new ItemStack(Items.COAL)), java.util.List.of(new ItemStack(out))));
            return p;
        };
        part.logic().patterns().setItem(0, smelt.apply(Items.COBBLESTONE, Items.STONE));
        block.logic().patterns().setItem(0, smelt.apply(Items.OAK_LOG, Items.CHARCOAL));

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 1, false);
        net.insert(ItemResource.of(Items.OAK_LOG), 1, false);
        net.insert(ItemResource.of(Items.COAL), 2, false);
        for (Item out : new Item[]{Items.STONE, Items.CHARCOAL}) {
            var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(out), 1, net.resourceSnapshot(), net.patterns());
            h.assertTrue(plan.isPossible(), "plan for " + out);
            crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        }

        java.util.function.Function<BlockPos, net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity> furnace =
                pos -> h.getBlockEntity(pos, net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.class);
        h.startSequence()
                // The Autocrafter runs one job at a time: stone first, then charcoal
                .thenWaitUntil(() -> h.assertTrue(furnace.apply(sideFurnace).getItem(0).is(Items.COBBLESTONE),
                        "cobblestone went in the top of the furnace the slim provider faces side-on"))
                .thenExecute(() -> {
                    // Every step is done but the job awaits the furnace: the status list shows what it waits for
                    var views = dev.ironvault.menu.CraftingStatusMenu.views(network(h, new BlockPos(0, 1, 0)));
                    h.assertValueEqual(views.size(), 2, "the stone job and the queued charcoal job");
                    h.assertValueEqual(views.get(0).status(), dev.ironvault.crafting.CraftingJob.STATUS_WAITING_RESULTS, "waiting for the furnace");
                    h.assertTrue(views.get(0).awaiting().size() == 1 && views.get(0).awaiting().get(0).resource().equals(ItemResource.of(Items.STONE)),
                            "...for stone");
                    h.assertTrue(views.get(0).progress() < 1.0, "the smelting only counts once the stone is back");
                    h.assertValueEqual(views.get(0).machines().size(), 1, "one machine works on the stone job");
                    h.assertValueEqual(views.get(0).machines().get(0).pos().pos(), h.absolutePos(sideFurnace), "the furnace the slim provider faces");
                    fuelled(h, sideFurnace, furnace.apply(sideFurnace));
                })
                .thenWaitUntil(() -> h.assertTrue(furnace.apply(topFurnace).getItem(0).is(Items.OAK_LOG),
                        "the log went in the top of the furnace above the block provider, not in its fuel slot"))
                .thenExecute(() -> fuelled(h, topFurnace, furnace.apply(topFurnace)))
                .thenWaitUntil(() -> {
                    h.assertValueEqual(crafter.queueSize(), 0, "both jobs finished");
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.STONE)), 1L, "stone taken out of the side furnace");
                    h.assertValueEqual(n.count(ItemResource.of(Items.CHARCOAL)), 1L, "charcoal taken out of the furnace above");
                })
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.COAL)), 0L, "both coal went in as fuel");
                    h.assertTrue(furnace.apply(sideFurnace).getItem(2).isEmpty() && furnace.apply(topFurnace).getItem(2).isEmpty(),
                            "both result slots emptied");
                })
                .thenSucceed();
    }

    /**
     * The Crafting Status Terminal shows the machine a job waits on: out of fuel at first, then cooking with
     * a time left, and the job's progress moves as the furnace cooks and as the results come back.
     */
    private static void craftingStatusShowsMachine(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        BlockPos furnacePos = new BlockPos(1, 2, 1);
        h.setBlock(furnacePos, Blocks.FURNACE);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        ItemStack pattern = new ItemStack(ModItems.ENCODED_PATTERN.get());
        pattern.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE))));
        h.getBlockEntity(new BlockPos(1, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class).logic().patterns().setItem(0, pattern);

        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 3, false);
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.STONE), 3, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "plan for stone");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));

        var furnace = h.getBlockEntity(furnacePos, net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.class);
        java.util.function.Supplier<dev.ironvault.menu.CraftingStatusMenu.JobView> view = () -> {
            var views = dev.ironvault.menu.CraftingStatusMenu.views(network(h, new BlockPos(0, 1, 0)));
            h.assertValueEqual(views.size(), 1, "one job");
            return views.get(0);
        };
        java.util.function.Function<dev.ironvault.menu.CraftingStatusMenu.JobView, dev.ironvault.crafting.MachineStatus> machine = job -> {
            h.assertValueEqual(job.machines().size(), 1, "one machine");
            return job.machines().get(0);
        };
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(furnace.getItem(0).getCount(), 3, "all three cobblestone in the furnace"))
                .thenExecute(() -> {
                    var job = view.get();
                    h.assertValueEqual(job.status(), dev.ironvault.crafting.CraftingJob.STATUS_WAITING_RESULTS, "the job waits for the furnace");
                    var m = machine.apply(job);
                    h.assertValueEqual(m.pos().pos(), h.absolutePos(furnacePos), "where the furnace is");
                    h.assertValueEqual(m.pos().dimension(), h.getLevel().dimension(), "...in this dimension");
                    h.assertValueEqual(m.state(), dev.ironvault.crafting.MachineStatus.NO_FUEL, "the furnace has no fuel");
                    h.assertValueEqual(m.queued(), 3L, "three to cook");
                    h.assertValueEqual(m.ticksLeft(), -1, "no time left while it can't cook");
                    h.assertTrue(job.progress() == 0, "nothing back yet");
                    furnace.setItem(1, new ItemStack(Items.COAL));
                })
                .thenWaitUntil(() -> {
                    var job = view.get();
                    var m = machine.apply(job);
                    h.assertValueEqual(m.state(), dev.ironvault.crafting.MachineStatus.WORKING, "the furnace is cooking");
                    h.assertTrue(m.progress() > 0 && m.ticksLeft() > 0 && m.ticksLeft() < 600, "it shows how far along it is: " + m);
                    h.assertTrue(m.fuelCount() == 0 && m.fuelShort() == false, "one coal cooks all three: " + m);
                    h.assertTrue(job.progress() > 0 && job.progress() < 1.0 / 3, "the job moves as the first one cooks: " + job.progress());
                })
                .thenWaitUntil(() -> h.assertTrue(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)) >= 1, "the first stone is back"))
                .thenExecute(() -> {
                    var job = view.get();
                    h.assertTrue(job.progress() >= 1.0 / 3 - 0.001, "a third done once one stone is back: " + job.progress());
                    h.assertValueEqual(machine.apply(job).queued(), 2L, "two left to cook");
                })
                .thenSucceed();
    }

    /**
     * Reported bug: a Slim Pattern Provider mounted on a machine, next to a cable, showed a cable in its space
     * that wasn't there (one could be placed into it). A part without a cable draws only itself and the cable
     * next to it draws no arm toward it, but they're still on one network; adding a cable brings the arm back.
     */
    private static void cableDrawsNoArmToLonePart(GameTestHelper h) {
        BlockPos cablePos = new BlockPos(1, 2, 1);
        BlockPos busPos = new BlockPos(1, 1, 1);
        h.setBlock(new BlockPos(1, 0, 1), Blocks.FURNACE);
        h.setBlock(cablePos, ModBlocks.CABLE.get());
        lonePart(h, busPos, Direction.DOWN, PartType.PATTERN_PROVIDER);
        java.util.function.BooleanSupplier arm = () -> dev.ironvault.bus.CableBusBlock.isConnected(h.getBlockState(cablePos), Direction.DOWN);
        h.assertTrue(!arm.getAsBoolean(), "the cable above draws no arm down to a provider without a cable");
        h.assertTrue(network(h, cablePos) != network(h, busPos), "...and they aren't joined: the provider only touches the furnace");
        CableBusBlockEntity bus = h.getBlockEntity(busPos, CableBusBlockEntity.class);
        bus.setCore(true);
        h.assertTrue(arm.getAsBoolean(), "a cable added to the provider's space brings the arm back");
        h.assertTrue(network(h, cablePos) == network(h, busPos), "...and joins them");
        bus.setCore(false);
        h.assertTrue(!arm.getAsBoolean(), "...and taking it out removes it");
        h.assertTrue(network(h, cablePos) != network(h, busPos), "...and parts them again");
        h.succeed();
    }

    private static void fuelled(GameTestHelper h, BlockPos pos, net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
        h.assertTrue(h.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT) || furnace.getItem(1).is(Items.COAL),
                "coal went in the fuel slot at " + pos);
    }

    /**
     * The Crafting Status Terminal lists every job (running first, then the queue) and cancelling a queued job
     * puts its ingredients back in storage while the running one carries on.
     */
    private static void craftingStatusListsAndCancels(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 10);
        BlockPos termPos = new BlockPos(0, 2, 0);
        h.setBlock(termPos, ModBlocks.CRAFTING_STATUS_TERMINAL.get());
        var terminal = h.getBlockEntity(termPos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        StorageNetwork network = network(h, new BlockPos(0, 1, 0));
        ItemResource chest = ItemResource.of(Items.CHEST);
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(
                dev.ironvault.crafting.CraftingPlan.plan(chest, 2, network.resourceSnapshot(), network.patterns()), network, null));
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(
                dev.ironvault.crafting.CraftingPlan.plan(chest, 1, network.resourceSnapshot(), network.patterns()), network, null));
        h.assertValueEqual(network.count(ItemResource.of(Items.OAK_LOG)), 4L, "both jobs took their logs");

        var views = dev.ironvault.menu.CraftingStatusMenu.views(network);
        h.assertValueEqual(views.size(), 2, "two jobs listed");
        h.assertTrue(views.get(0).target().equals(chest) && views.get(0).amount() == 2 && views.get(0).queue() == 0,
                "the running job first");
        h.assertValueEqual(views.get(0).steps(), 2, "planks, then chests");
        h.assertTrue(views.get(1).amount() == 1 && views.get(1).queue() == 1, "then the queued job, first in line");

        // A plain mock player: the menu sends its list only to a real (server) player
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new dev.ironvault.menu.CraftingStatusMenu(1, player.getInventory(), terminal);
        menu.refresh();
        h.assertTrue(menu.clickMenuButton(player, 1), "cancel the queued job");
        h.assertValueEqual(crafter.queueSize(), 1, "one job left");
        h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.OAK_LOG)), 6L, "its logs went back to storage");
        h.assertTrue(!menu.clickMenuButton(player, 1), "a job already cancelled can't be cancelled again");
        h.assertTrue(!menu.clickMenuButton(player, 7), "nor a row that isn't there");
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.CHEST)), 2L, "the running job still finishes");
            h.assertValueEqual(crafter.queueSize(), 0, "no jobs left");
            h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 6L, "the cancelled job's logs stay in storage");
        });
    }

    /**
     * The Pattern Access Terminal shows the Autocrafter's and the provider's pattern slots; shift-clicking a
     * pattern puts it in the first holder of its kind, and a holder that's gone can't be filled.
     */
    @SuppressWarnings("removal")
    private static void patternAccessTerminal(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 0);
        BlockPos providerPos = new BlockPos(1, 1, 1);
        h.setBlock(providerPos, ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(1, 1, 2), Blocks.FURNACE);
        var provider = h.getBlockEntity(providerPos, dev.ironvault.crafting.PatternProviderBlockEntity.class);
        StorageNetwork network = network(h, new BlockPos(0, 1, 0));

        var holders = dev.ironvault.menu.PatternHolder.collect(network);
        h.assertValueEqual(holders.size(), 2, "an Autocrafter and a provider");
        h.assertTrue(!holders.get(0).processing() && holders.get(1).processing(), "the Autocrafter first, then the provider");
        h.assertValueEqual(holders.get(1).name().getString(), Blocks.FURNACE.getName().getString(), "the provider is named after its machine");

        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        var menu = new dev.ironvault.menu.PatternAccessMenu(1, player.getInventory(), null, holders);
        h.assertTrue(menu.holderSlot(0, 1).getItem().is(ModItems.ENCODED_PATTERN.get()), "the Autocrafter's patterns are shown");
        int hotbar = menu.slots.size() - 9;

        ItemStack smelt = new ItemStack(ModItems.ENCODED_PATTERN.get());
        smelt.set(dev.ironvault.setup.ModComponents.PATTERN.get(), dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE))));
        player.getInventory().setItem(0, smelt);
        menu.quickMoveStack(player, hotbar);
        h.assertTrue(player.getInventory().getItem(0).isEmpty(), "the processing pattern left the inventory");
        h.assertTrue(provider.logic().patterns().getItem(0).is(ModItems.ENCODED_PATTERN.get()), "...into the provider, not the Autocrafter");

        Item A = Items.AIR;
        player.getInventory().setItem(1, pattern(Items.STICK, 4, Items.OAK_PLANKS, A, A, Items.OAK_PLANKS, A, A, A, A, A));
        menu.quickMoveStack(player, hotbar + 1);
        h.assertTrue(crafter.getPatterns().getItem(2).is(ModItems.ENCODED_PATTERN.get()), "a crafting pattern goes to the Autocrafter's first free slot");
        h.assertTrue(network(h, new BlockPos(0, 1, 0)).patterns().containsKey(ItemResource.of(Items.STICK)), "and is craftable right away");

        h.setBlock(providerPos, Blocks.AIR);
        h.assertTrue(menu.holderSlot(1, 0).getItem().isEmpty(), "a removed provider's slots read empty");
        h.assertTrue(!menu.holderSlot(1, 1).mayPlace(smelt), "and take nothing");
        h.succeed();
    }

    /**
     * A Universal Terminal opens on its last tab, switches between the four modes and remembers the tab.
     * (A mock player can't receive the open-screen packet, so this opens the menus the way openFor does.)
     */
    @SuppressWarnings("removal")
    private static void universalTerminalTabs(GameTestHelper h) {
        craftingSetup(h, 0);
        BlockPos pos = new BlockPos(0, 2, 0);
        h.setBlock(pos, ModBlocks.UNIVERSAL_TERMINAL.get());
        var terminal = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        h.assertTrue(terminal.encoder() != null, "it encodes patterns too");
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 3, 1.5)));
        java.util.function.Consumer<dev.ironvault.menu.TerminalHost> open = host -> player.containerMenu = host.createShownMenu(1,
                player.getInventory(), host.shownKind() == dev.ironvault.menu.TerminalKind.ACCESS
                        ? dev.ironvault.menu.PatternHolder.collect(host.getNetwork()) : java.util.List.of());
        java.util.function.Predicate<dev.ironvault.menu.TerminalKind> switchTo = tab -> {
            dev.ironvault.menu.TerminalHost host = dev.ironvault.menu.TerminalHost.tabSwitchTarget(player, tab);
            if (host == null) return false;
            host.setTab(tab);
            open.accept(host);
            return true;
        };

        try {
            open.accept(terminal);
            h.assertTrue(player.containerMenu instanceof dev.ironvault.menu.CraftingTerminalMenu, "opens on the Crafting tab");
            h.assertValueEqual(((dev.ironvault.menu.TerminalMenu) player.containerMenu).universalTab(), dev.ironvault.menu.TerminalKind.CRAFTING, "...as a tab");
            h.assertTrue(switchTo.test(dev.ironvault.menu.TerminalKind.STATUS), "switch to Crafting Status");
            h.assertTrue(player.containerMenu instanceof dev.ironvault.menu.CraftingStatusMenu, "the status screen is open");
            h.assertTrue(switchTo.test(dev.ironvault.menu.TerminalKind.ACCESS), "switch to Pattern Access");
            h.assertTrue(player.containerMenu instanceof dev.ironvault.menu.PatternAccessMenu access && access.holders().size() == 1,
                    "the access screen lists the Autocrafter");
            h.assertTrue(!switchTo.test(dev.ironvault.menu.TerminalKind.BASIC), "a plain terminal is not a tab");
            h.assertTrue(switchTo.test(dev.ironvault.menu.TerminalKind.PATTERN), "switch to Pattern Encoding");
            h.assertTrue(player.containerMenu instanceof dev.ironvault.menu.PatternTerminalMenu, "the encoding screen is open");
            h.assertValueEqual(terminal.tab(), dev.ironvault.menu.TerminalKind.PATTERN, "the terminal remembers the tab");
            player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 3, 20)));
            h.assertTrue(!switchTo.test(dev.ironvault.menu.TerminalKind.STATUS), "out of reach: no switching");
            player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 3, 1.5)));

            // The tab survives a save
            var registries = h.getLevel().registryAccess();
            net.minecraft.nbt.CompoundTag saved = terminal.saveWithoutMetadata(registries);
            h.setBlock(pos, Blocks.AIR);
            h.setBlock(pos, ModBlocks.UNIVERSAL_TERMINAL.get());
            var restored = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
            restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));
            h.assertValueEqual(restored.tab(), dev.ironvault.menu.TerminalKind.PATTERN, "tab restored");

            // Other terminals don't switch
            BlockPos plain = new BlockPos(1, 2, 0);
            h.setBlock(plain, ModBlocks.CRAFTING_TERMINAL.get());
            open.accept(h.getBlockEntity(plain, dev.ironvault.block.entity.TerminalBlockEntity.class));
            h.assertTrue(((dev.ironvault.menu.TerminalMenu) player.containerMenu).universalTab() == null, "a Crafting Terminal is not a tab");
            h.assertTrue(!switchTo.test(dev.ironvault.menu.TerminalKind.STATUS), "and has no tabs to switch to");
        } finally {
            // The mock player can't take menu updates: close the menu before it ticks
            player.containerMenu = player.inventoryMenu;
            player.discard();
        }
        h.succeed();
    }


    /** A made-up recipe graph shaped like a late-game modpack chain: layers of parts, each made from parts a few layers down. */
    private record RecipeGraph(ItemResource target, java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, Long> stock,
                               java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns) {
    }

    private static ItemStack part(int id, int count) {
        ItemStack s = new ItemStack(Items.PAPER, count);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("part " + id));
        return s;
    }

    private static RecipeGraph recipeGraph(long seed, int layers, int width, int raw) {
        java.util.Random rnd = new java.util.Random(seed);
        java.util.List<java.util.List<ItemStack>> byLayer = new java.util.ArrayList<>();
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, Long> stock = new java.util.HashMap<>();
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns = new java.util.HashMap<>();
        int id = 0;
        java.util.List<ItemStack> base = new java.util.ArrayList<>();
        for (int i = 0; i < raw; i++) {
            ItemStack s = part(id++, 1);
            base.add(s);
            stock.put(ItemResource.of(s), 1_000_000_000_000L);
        }
        byLayer.add(base);
        for (int k = 1; k <= layers + 1; k++) {
            java.util.List<ItemStack> layer = new java.util.ArrayList<>();
            int count = k == layers + 1 ? 1 : width;
            for (int w = 0; w < count; w++) {
                ItemStack out = part(id++, 1 + rnd.nextInt(4));
                java.util.List<ItemStack> inputs = new java.util.ArrayList<>();
                int n = k == layers + 1 ? 6 : 2 + rnd.nextInt(4);
                for (int j = 0; j < n; j++) {
                    java.util.List<ItemStack> from = byLayer.get(Math.max(0, k - 1 - rnd.nextInt(3)));
                    inputs.add(from.get(rnd.nextInt(from.size())).copyWithCount(1 + rnd.nextInt(4)));
                }
                var pattern = dev.ironvault.crafting.PatternData.processing(inputs, java.util.List.of(out));
                patterns.computeIfAbsent(pattern.outputResource(), r -> new java.util.ArrayList<>()).add(pattern);
                layer.add(out.copyWithCount(1));
            }
            byLayer.add(layer);
        }
        return new RecipeGraph(ItemResource.of(byLayer.getLast().getFirst()), stock, patterns);
    }

    /** Runs a plan's steps on paper: every step must find its ingredients in what was reserved or made before it. */
    private static boolean replays(dev.ironvault.crafting.CraftingPlan plan) {
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, Long> have = new java.util.HashMap<>(plan.reserve);
        for (var step : plan.steps) {
            for (var in : step.pattern().ingredients().entrySet()) {
                long left = have.getOrDefault(in.getKey(), 0L) - (long) step.crafts() * in.getValue();
                if (left < 0) return false;
                have.put(in.getKey(), left);
            }
            have.merge(step.pattern().mainOutput(), (long) step.crafts() * step.pattern().mainAmount(), Long::sum);
        }
        return have.getOrDefault(plan.target, 0L) >= plan.amount;
    }

    /** A 20-layer graph of 800 parts plans quickly, one step per part, and the steps work in order. */
    private static void plannerScales(GameTestHelper h) {
        RecipeGraph g = recipeGraph(7, 20, 40, 30);
        long start = System.nanoTime();
        var plan = dev.ironvault.crafting.CraftingPlan.plan(g.target(), 64, g.stock(), g.patterns());
        long ms = (System.nanoTime() - start) / 1_000_000;
        h.assertTrue(plan.isPossible(), "plan is possible");
        h.assertTrue(ms < 2_000, "planned in " + ms + " ms");
        java.util.Set<ItemResource> made = new java.util.HashSet<>();
        for (var step : plan.steps) h.assertTrue(made.add(step.pattern().outputResource()), "one step per item");
        h.assertTrue(replays(plan), "steps run in order with what was reserved");
        h.assertTrue(plan.memoryItems() > 0, "intermediates need memory");
        h.succeed();
    }

    /** Ingots from blocks and blocks from ingots: either way round, the plan uses what's stored instead of looping. */
    private static void plannerAvoidsLoops(GameTestHelper h) {
        Item I = Items.IRON_INGOT, A = Items.AIR;
        var toBlock = dev.ironvault.crafting.PatternItem.data(pattern(Items.IRON_BLOCK, 1, I, I, I, I, I, I, I, I, I));
        var toIngots = dev.ironvault.crafting.PatternItem.data(pattern(Items.IRON_INGOT, 9, Items.IRON_BLOCK, A, A, A, A, A, A, A, A));
        java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, java.util.List<dev.ironvault.crafting.PatternData>> patterns = new java.util.HashMap<>();
        patterns.put(ItemResource.of(Items.IRON_BLOCK), java.util.List.of(toBlock));
        patterns.put(ItemResource.of(Items.IRON_INGOT), java.util.List.of(toIngots));
        var blocks = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.IRON_BLOCK), 2,
                java.util.Map.<net.neoforged.neoforge.transfer.resource.Resource, Long>of(ItemResource.of(Items.IRON_INGOT), 18L), patterns);
        h.assertTrue(blocks.isPossible(), "blocks from stored ingots");
        h.assertValueEqual(blocks.reserve.get(ItemResource.of(Items.IRON_INGOT)), 18L, "18 ingots used");
        var ingots = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.IRON_INGOT), 18,
                java.util.Map.<net.neoforged.neoforge.transfer.resource.Resource, Long>of(ItemResource.of(Items.IRON_BLOCK), 2L), patterns);
        h.assertTrue(ingots.isPossible(), "ingots from stored blocks");
        h.assertValueEqual(ingots.reserve.get(ItemResource.of(Items.IRON_BLOCK)), 2L, "2 blocks used");
        var none = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.IRON_BLOCK), 1, java.util.Map.of(), patterns);
        h.assertTrue(!none.isPossible(), "nothing stored: not possible");
        h.assertValueEqual(none.missing.get(ItemResource.of(Items.IRON_INGOT)), 9L, "9 ingots missing");
        h.succeed();
    }

    /** Planks crafted for chests wait in crafting memory, not in the job, and are used from there. */
    private static void craftingMemoryHoldsIntermediates(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 10);
        StorageNetwork network = network(h, new BlockPos(0, 1, 0));
        ItemResource planks = ItemResource.of(Items.OAK_PLANKS);
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CHEST), 2, network.resourceSnapshot(), network.patterns());
        h.assertValueEqual(plan.memoryItems(), 16L, "16 planks held at once");
        h.assertValueEqual(plan.memoryTypes(), 1, "one kind");
        var job = dev.ironvault.crafting.CraftingJob.start(plan, network, null);
        var memory = crafter.memory();
        job.tick(h.getLevel(), network, 4, memory);
        h.assertValueEqual(memory.amount(planks), 16L, "planks in memory after the first step");
        h.assertTrue(job.bufferStacks().stream().noneMatch(s -> s.is(Items.OAK_PLANKS)), "no planks in the job itself");
        job.tick(h.getLevel(), network, 2, memory);
        h.assertTrue(memory.isEmpty(), "chests used the planks from memory");
        h.assertTrue(job.flush(network, memory), "job flushed");
        h.assertValueEqual(network.count(ItemResource.of(Items.CHEST)), 2L, "chests in storage");
        h.succeed();
    }

    /** Disks add memory; only empty ones go in, and one can't come out while the jobs here need it. */
    private static void craftingMemoryDisks(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 200);
        StorageNetwork network = network(h, new BlockPos(0, 1, 0));
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.CHEST), 100, network.resourceSnapshot(), network.patterns());
        h.assertValueEqual(plan.memoryItems(), 800L, "800 planks at once");
        h.assertTrue(!crafter.hasMemoryFor(plan.memoryItems(), plan.memoryTypes(), plan.memoryFluid(), plan.memoryFluidTypes()), "built-in memory is too small");
        var server = h.getLevel().getServer();
        // A disk with items on it is refused
        ItemStack used = new ItemStack(ModItems.IRON_DISK.get());
        java.util.UUID id = java.util.UUID.randomUUID();
        used.set(dev.ironvault.setup.ModComponents.DISK_ID.get(), id);
        dev.ironvault.storage.DiskSavedData.get(server).getOrCreate(id).insert(ItemResource.of(Items.DIRT), 1, 4096, 64, false);
        h.assertTrue(!dev.ironvault.crafting.AutocrafterBlockEntity.acceptsDisk(used, server), "disk with items refused");
        h.assertTrue(dev.ironvault.crafting.AutocrafterBlockEntity.acceptsDisk(new ItemStack(ModItems.IRON_FLUID_DISK.get()), server),
                "empty fluid disk taken");
        h.assertTrue(dev.ironvault.crafting.AutocrafterBlockEntity.acceptsDisk(new ItemStack(ModItems.IRON_DISK.get()), server), "empty disk taken");
        crafter.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        h.assertTrue(crafter.hasMemoryFor(plan.memoryItems(), plan.memoryTypes(), plan.memoryFluid(), plan.memoryFluidTypes()), "4,608 items with the disk");
        h.assertTrue(crafter.canRemoveDisk(0), "removable while idle");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, network, null));
        h.assertTrue(!crafter.canRemoveDisk(0), "locked while a job needs it");
        net.minecraft.world.entity.player.Player viewer = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var window = (dev.ironvault.crafting.AutocrafterMenu) crafter.createMenu(1, viewer.getInventory(), viewer);
        h.assertTrue(!window.getSlot(dev.ironvault.crafting.AutocrafterMenu.DISK_START).mayPickup(viewer), "...and can't be picked up in the window");
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.CHEST)), 100L, "100 chests crafted");
            h.assertValueEqual(crafter.queueSize(), 0, "job finished");
            h.assertTrue(crafter.memory().isEmpty(), "memory empty afterwards");
            h.assertTrue(crafter.canRemoveDisk(0), "disk free again");
        });
    }

    /** Players can take items out of crafting memory (to the cursor or inventory) but not put any in. */
    private static void craftingMemoryIsReadOnly(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 0);
        ItemResource planks = ItemResource.of(Items.OAK_PLANKS);
        crafter.memory().insert(planks, 100, false);
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = (dev.ironvault.crafting.AutocrafterMenu) crafter.createMenu(1, player.getInventory(), player);
        menu.broadcastChanges();
        int take = dev.ironvault.crafting.AutocrafterMenu.MEMORY_BUTTONS;
        h.assertTrue(menu.clickMenuButton(player, take + dev.ironvault.crafting.AutocrafterMenu.TAKE_STACK), "took a stack");
        h.assertTrue(menu.getCarried().is(Items.OAK_PLANKS) && menu.getCarried().getCount() == 64, "64 planks on the cursor");
        h.assertValueEqual(crafter.memory().amount(planks), 36L, "36 left");
        menu.setCarried(new ItemStack(Items.DIRT, 5));
        h.assertTrue(!menu.clickMenuButton(player, take + dev.ironvault.crafting.AutocrafterMenu.TAKE_STACK), "nothing goes in");
        h.assertTrue(crafter.memory().amount(ItemResource.of(Items.DIRT)) == 0, "no dirt in memory");
        menu.setCarried(ItemStack.EMPTY);
        h.assertTrue(menu.clickMenuButton(player, take + dev.ironvault.crafting.AutocrafterMenu.TAKE_TO_INVENTORY), "shift-click");
        h.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 36, "rest in the inventory");
        h.assertTrue(crafter.memory().isEmpty(), "memory empty");
        h.succeed();
    }

    static ItemStack encoded(dev.ironvault.crafting.PatternData data) {
        ItemStack stack = new ItemStack(ModItems.ENCODED_PATTERN.get());
        stack.set(dev.ironvault.setup.ModComponents.PATTERN.get(), data);
        return stack;
    }

    static net.neoforged.neoforge.transfer.fluid.FluidResource lava() {
        return net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA);
    }

    /**
     * A job that runs on fluids: a "melter" (cauldron A) turns 1 B of lava into 1 B of water, and a
     * "freezer" (cauldron B) turns 1 B of water into an ice block. The providers pour lava and water into
     * the cauldrons, the water is drained back out of cauldron A and held in crafting memory until it is
     * poured into cauldron B, and the ice goes to storage.
     */
    private static void fluidPatternChain(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        BlockPos melter = new BlockPos(0, 1, 2);
        BlockPos freezer = new BlockPos(2, 1, 2);
        h.setBlock(melter, Blocks.CAULDRON);
        h.setBlock(freezer, Blocks.CAULDRON);
        var disks = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks();
        disks.setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        disks.setItem(1, new ItemStack(ModItems.IRON_FLUID_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var melt = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        var freeze = h.getBlockEntity(new BlockPos(2, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        net.neoforged.neoforge.fluids.FluidStack bucketOfLava = lava().toStack(1000);
        net.neoforged.neoforge.fluids.FluidStack bucketOfWater = water().toStack(1000);
        melt.logic().patterns().setItem(0, encoded(dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(), java.util.List.of(bucketOfLava), java.util.List.of(), java.util.List.of(bucketOfWater))));
        freeze.logic().patterns().setItem(0, encoded(dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(), java.util.List.of(bucketOfWater), java.util.List.of(new ItemStack(Items.ICE)), java.util.List.of())));

        StorageNetwork storage = network(h, new BlockPos(0, 1, 0));
        h.assertValueEqual(storage.insertFluid(lava(), 1000, false), 1000L, "1 B of lava stored");
        h.assertTrue(storage.patterns().containsKey(water()), "water is craftable");
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.ICE), 1, storage.resourceSnapshot(), storage.patterns());
        h.assertTrue(plan.isPossible(), "plan: lava -> water -> ice");
        h.assertValueEqual(plan.reserve.get(lava()), 1000L, "1 B of lava reserved");
        h.assertValueEqual(plan.memoryFluid(), 1000L, "1 B of water held between steps");
        h.assertTrue(crafter.hasMemoryFor(plan.memoryItems(), plan.memoryTypes(), plan.memoryFluid(), plan.memoryFluidTypes()),
                "built-in fluid memory is enough");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, storage, null));

        h.startSequence()
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.LAVA_CAULDRON, melter))
                .thenExecute(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).countFluid(lava()), 0L, "the lava left storage");
                    // "Melt": the cauldron now holds water, which the provider drains back out
                    h.setBlock(melter, Blocks.WATER_CAULDRON.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
                })
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.WATER_CAULDRON, freezer))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.CAULDRON, melter);
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).countFluid(water()), 0L, "the water never went to storage");
                    h.assertValueEqual(crafter.memory().amount(water()), 0L, "memory poured it all into the freezer");
                    // "Freeze": the water becomes ice, which comes back through the provider
                    h.setBlock(freezer, Blocks.CAULDRON);
                    try (var tx = Transaction.openRoot()) {
                        freeze.logic().itemHandler().insert(ItemResource.of(Items.ICE), 1, tx);
                        tx.commit();
                    }
                })
                .thenWaitUntil(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.count(ItemResource.of(Items.ICE)), 1L, "ice in storage");
                    h.assertValueEqual(crafter.queueSize(), 0, "job finished");
                })
                .thenExecute(() -> {
                    StorageNetwork n = network(h, new BlockPos(0, 1, 0));
                    h.assertValueEqual(n.countFluid(water()), 0L, "no water left over");
                    h.assertValueEqual(n.countFluid(lava()), 0L, "no lava left over");
                    h.assertTrue(crafter.memory().isEmpty(), "memory empty");
                })
                .thenSucceed();
    }

    /**
     * Fluids in the encoder's grid: a water bucket clicked into a processing slot sets 1 B of water (twice
     * makes 2 B), right-click with the bucket sets the bucket item, the pattern keeps the fluid, loading it
     * brings the fluid back, and crafting mode clears fluids.
     */
    private static void encoderFluidSlots(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.PATTERN_TERMINAL.get());
        var terminal = h.getBlockEntity(pos, dev.ironvault.block.entity.TerminalBlockEntity.class);
        dev.ironvault.crafting.PatternEncoder encoder = terminal.encoder();
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new dev.ironvault.menu.PatternTerminalMenu(1, player.getInventory(), terminal, encoder);
        int in = dev.ironvault.menu.PatternTerminalMenu.INPUT_START;
        int out = dev.ironvault.menu.PatternTerminalMenu.OUTPUT_START;
        var pickup = net.minecraft.world.inventory.ContainerInput.PICKUP;

        // Crafting mode: a water bucket is just an item
        menu.setCarried(new ItemStack(Items.WATER_BUCKET));
        menu.clicked(in, 0, pickup, player);
        h.assertTrue(encoder.inputs.getItem(0).is(Items.WATER_BUCKET), "crafting mode: the bucket item");

        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_PROCESSING);
        menu.clicked(in, 0, pickup, player);
        h.assertValueEqual(dev.ironvault.crafting.GhostFluid.fluid(encoder.inputs.getItem(0)).getAmount(), 1000, "left-click: 1 B of water");
        menu.clicked(in, 0, pickup, player);
        h.assertValueEqual(dev.ironvault.crafting.GhostFluid.fluid(encoder.inputs.getItem(0)).getAmount(), 2000, "again: 2 B");
        h.assertTrue(menu.getCarried().is(Items.WATER_BUCKET), "the bucket stays full");
        menu.clicked(in + 1, 1, pickup, player);
        h.assertTrue(encoder.inputs.getItem(1).is(Items.WATER_BUCKET), "right-click: the bucket item");
        menu.setCarried(new ItemStack(Items.LAVA_BUCKET));
        menu.clicked(out, 0, pickup, player);
        menu.setCarried(new ItemStack(Items.OBSIDIAN));
        menu.clicked(out + 1, 0, pickup, player);
        menu.setCarried(ItemStack.EMPTY);

        encoder.patterns.setItem(dev.ironvault.crafting.PatternEncoder.BLANK, new ItemStack(ModItems.BLANK_PATTERN.get()));
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_ENCODE);
        ItemStack encodedStack = encoder.patterns.getItem(dev.ironvault.crafting.PatternEncoder.ENCODED);
        dev.ironvault.crafting.PatternData data = dev.ironvault.crafting.PatternItem.data(encodedStack);
        h.assertTrue(data != null && data.processing(), "encoded");
        h.assertValueEqual(data.ingredients().get(water()), 2000L, "2 B of water in");
        h.assertValueEqual(data.ingredients().get(ItemResource.of(Items.WATER_BUCKET)), 1L, "and a water bucket");
        h.assertTrue(data.mainOutput().equals(lava()) && data.mainAmount() == 1000, "main output: 1 B of lava");
        h.assertValueEqual(data.results().get(ItemResource.of(Items.OBSIDIAN)), 1L, "obsidian as a byproduct");
        h.assertTrue(encodedStack.getHoverName().getString().contains("Lava"), "named after the lava: " + encodedStack.getHoverName().getString());

        // Survives a save, and loads back into the grid
        var registries = h.getLevel().registryAccess();
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var tag = dev.ironvault.crafting.PatternData.CODEC.encodeStart(ops, data).getOrThrow();
        h.assertTrue(dev.ironvault.crafting.PatternData.CODEC.parse(ops, tag).getOrThrow().equals(data), "pattern round-trips");
        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_CLEAR);
        encoder.load(data);
        h.assertValueEqual(dev.ironvault.crafting.GhostFluid.fluid(encoder.inputs.getItem(0)).getAmount(), 2000, "fluid input loaded");
        h.assertTrue(dev.ironvault.crafting.GhostFluid.isFluid(encoder.outputs.getItem(0)), "fluid output loaded");
        h.assertTrue(encoder.outputs.getItem(1).is(Items.OBSIDIAN), "byproduct loaded");
        h.assertTrue(encoder.pattern().equals(data), "the grid describes the same pattern");

        menu.clickMenuButton(player, dev.ironvault.menu.PatternTerminalMenu.BUTTON_CRAFTING);
        h.assertTrue(encoder.inputs.getItem(0).isEmpty() && encoder.outputs.getItem(0).isEmpty(), "crafting mode drops fluids");
        h.assertTrue(encoder.inputs.getItem(1).is(Items.WATER_BUCKET), "items stay");
        h.succeed();
    }

    /** Each finished item reaches storage as soon as it is made, not when the whole job ends. */
    private static void resultsReachStorageAsMade(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var provider = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ChestBlockEntity chest = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);
        provider.logic().patterns().setItem(0, encoded(dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE)))));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(Items.COBBLESTONE), 3, false);
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.STONE), 3, net.resourceSnapshot(), net.patterns());
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, net, null));
        java.util.function.Consumer<Integer> smelt = n -> {
            try (var tx = Transaction.openRoot()) {
                provider.logic().itemHandler().insert(ItemResource.of(Items.STONE), n, tx);
                tx.commit();
            }
        };
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(chest, Items.COBBLESTONE), 3, "3 batches pushed"))
                .thenExecute(() -> smelt.accept(1))
                .thenWaitUntil(() -> h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 1L, "first stone in storage"))
                .thenExecute(() -> {
                    h.assertValueEqual(crafter.queueSize(), 1, "while the job still runs");
                    smelt.accept(2);
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.STONE)), 3L, "all 3 in storage");
                    h.assertValueEqual(crafter.queueSize(), 0, "job finished");
                })
                .thenSucceed();
    }

    /**
     * The Advanced Autocrafter works on independent steps side by side. A diamond (a made-up "machine"
     * recipe) needs stone bricks, crafted from stone that a furnace-like machine makes, and planks. While the
     * stone is in the machine, the bricks step waits, but the planks get crafted anyway; an ordinary
     * Autocrafter would wait for the bricks first.
     */
    private static void advancedAutocrafterParallel(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.ADVANCED_AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(0, 1, 2), Blocks.CHEST);
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(2, 1, 2), Blocks.CHEST);
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        var crafter = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        h.assertTrue(crafter.isAdvanced() && crafter.lanes() == 4, "advanced: 4 lanes");
        h.assertValueEqual(crafter.memory().capacity(), dev.ironvault.crafting.AutocrafterBlockEntity.ADVANCED_CAPACITY, "bigger built-in memory");
        var smelter = h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        var press = h.getBlockEntity(new BlockPos(2, 1, 1), dev.ironvault.crafting.PatternProviderBlockEntity.class);
        ChestBlockEntity pressChest = h.getBlockEntity(new BlockPos(2, 1, 2), ChestBlockEntity.class);
        smelter.logic().patterns().setItem(0, encoded(dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.COBBLESTONE)), java.util.List.of(new ItemStack(Items.STONE)))));
        press.logic().patterns().setItem(0, encoded(dev.ironvault.crafting.PatternData.processing(
                java.util.List.of(new ItemStack(Items.STONE_BRICKS, 4), new ItemStack(Items.OAK_PLANKS, 4)),
                java.util.List.of(new ItemStack(Items.DIAMOND)))));
        Item S = Items.STONE, A = Items.AIR;
        crafter.getPatterns().setItem(0, pattern(Items.STONE_BRICKS, 4, S, S, A, S, S, A, A, A, A));
        crafter.getPatterns().setItem(1, pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG, A, A, A, A, A, A, A, A));

        StorageNetwork storage = network(h, new BlockPos(0, 1, 0));
        storage.insert(ItemResource.of(Items.COBBLESTONE), 4, false);
        storage.insert(ItemResource.of(Items.OAK_LOG), 1, false);
        var plan = dev.ironvault.crafting.CraftingPlan.plan(ItemResource.of(Items.DIAMOND), 1, storage.resourceSnapshot(), storage.patterns());
        h.assertTrue(plan.isPossible(), "plan possible");
        int bricks = -1, planks = -1;
        for (int i = 0; i < plan.steps.size(); i++) {
            var out = plan.steps.get(i).pattern().mainOutput();
            if (out.equals(ItemResource.of(Items.STONE_BRICKS))) bricks = i;
            if (out.equals(ItemResource.of(Items.OAK_PLANKS))) planks = i;
        }
        h.assertTrue(bricks >= 0 && planks > bricks, "the planks step comes after the bricks step (" + bricks + ", " + planks + ")");
        crafter.addJob(dev.ironvault.crafting.CraftingJob.start(plan, storage, null));
        ChestBlockEntity furnace = h.getBlockEntity(new BlockPos(0, 1, 2), ChestBlockEntity.class);

        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(furnace, Items.COBBLESTONE), 4, "cobblestone in the machine"))
                .thenWaitUntil(() -> h.assertValueEqual(crafter.memory().amount(ItemResource.of(Items.OAK_PLANKS)), 4L,
                        "planks crafted while the bricks wait for stone"))
                .thenExecute(() -> {
                    h.assertValueEqual(crafter.memory().amount(ItemResource.of(Items.STONE_BRICKS)), 0L, "no bricks yet");
                    furnace.clearContent();
                    try (var tx = Transaction.openRoot()) {
                        smelter.logic().itemHandler().insert(ItemResource.of(Items.STONE), 4, tx);
                        tx.commit();
                    }
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(count(pressChest, Items.STONE_BRICKS), 4, "bricks pressed");
                    h.assertValueEqual(count(pressChest, Items.OAK_PLANKS), 4, "with the planks");
                })
                .thenExecute(() -> {
                    pressChest.clearContent();
                    try (var tx = Transaction.openRoot()) {
                        press.logic().itemHandler().insert(ItemResource.of(Items.DIAMOND), 1, tx);
                        tx.commit();
                    }
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(network(h, new BlockPos(0, 1, 0)).count(ItemResource.of(Items.DIAMOND)), 1L, "diamond made");
                    h.assertValueEqual(crafter.queueSize(), 0, "job finished");
                })
                .thenExecute(() -> h.assertTrue(crafter.memory().isEmpty(), "memory empty"))
                .thenSucceed();
    }

    /** The Stellar disk tier: 1,048,576 items of up to 512 kinds, or as many buckets of 128 fluids. */
    private static void stellarDisk(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        powered(h, new BlockPos(1, 1, 1));
        var disks = h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks();
        disks.setItem(0, new ItemStack(ModItems.STELLAR_DISK.get()));
        disks.setItem(1, new ItemStack(ModItems.STELLAR_FLUID_DISK.get()));
        StorageNetwork storage = network(h, new BlockPos(1, 1, 0));
        h.assertValueEqual(storage.insert(ItemResource.of(Items.COBBLESTONE), 2_000_000, false), 1_048_576L, "a million items");
        h.assertValueEqual(storage.insertFluid(water(), 2_000_000_000L, false), 1_048_576_000L, "a million buckets");
        h.succeed();
    }

    private static dev.ironvault.wireless.WirelessHubBlockEntity hub(GameTestHelper h, BlockPos rel, boolean advanced) {
        h.setBlock(rel, advanced ? ModBlocks.ADVANCED_WIRELESS_HUB.get() : ModBlocks.WIRELESS_HUB.get());
        return h.getBlockEntity(rel, dev.ironvault.wireless.WirelessHubBlockEntity.class);
    }

    private static dev.ironvault.wireless.WirelessClientBlockEntity client(GameTestHelper h, BlockPos rel, boolean advanced) {
        h.setBlock(rel, advanced ? ModBlocks.ADVANCED_WIRELESS_CLIENT.get() : ModBlocks.WIRELESS_CLIENT.get());
        return h.getBlockEntity(rel, dev.ironvault.wireless.WirelessClientBlockEntity.class);
    }

    /** A linked client joins its network to the hub's, as if by cable; unlinking or breaking it splits them again. */
    private static void wirelessHubJoinsNetworks(GameTestHelper h) {
        BlockPos hubAt = new BlockPos(0, 1, 0);
        var hub = hub(h, hubAt, false);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(0, 1, 1));
        h.getBlockEntity(new BlockPos(1, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        // The remote network: a client with a cable, not touching the main one
        BlockPos clientAt = new BlockPos(4, 1, 3);
        var client = client(h, clientAt, false);
        h.setBlock(new BlockPos(4, 1, 4), ModBlocks.CABLE.get());
        h.assertTrue(network(h, clientAt) != network(h, hubAt), "unlinked: separate networks");

        client.setHub(hub.globalPos());
        h.assertTrue(hub.clients().contains(client.globalPos()), "the hub lists the client");
        h.assertValueEqual(client.status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.CONNECTED, "client status");
        StorageNetwork remote = network(h, new BlockPos(4, 1, 4));
        h.assertTrue(remote == network(h, hubAt), "linked: one network");
        h.assertValueEqual(remote.insert(ItemResource.of(Items.COBBLESTONE), 10, false), 10L, "remote end stores into the main network");
        h.assertValueEqual(network(h, hubAt).count(ItemResource.of(Items.COBBLESTONE)), 10L, "main network has it");

        hub.unlink(client.globalPos());
        h.assertTrue(client.hub() == null, "unlinking from the hub clears the client's link");
        h.assertTrue(network(h, clientAt) != network(h, hubAt), "unlinked again: separate networks");

        client.setHub(hub.globalPos());
        h.assertTrue(network(h, clientAt) == network(h, hubAt), "relinked");
        h.setBlock(clientAt, Blocks.AIR);
        h.assertTrue(hub.clients().isEmpty(), "a broken client leaves the hub's list");
        h.succeed();
    }

    /** A hub serves 8 clients; the 9th waits until a Link Upgrade adds places. */
    private static void wirelessHubCapacity(GameTestHelper h) {
        BlockPos hubAt = new BlockPos(0, 1, 0);
        var hub = hub(h, hubAt, false);
        java.util.List<dev.ironvault.wireless.WirelessClientBlockEntity> clients = new java.util.ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                var c = client(h, new BlockPos(x * 2, 1, 2 + z * 2), false);
                c.setHub(hub.globalPos());
                clients.add(c);
            }
        }
        h.assertValueEqual(hub.clients().size(), 9, "all nine listed");
        h.assertValueEqual(network(h, hubAt).size(), 1 + 8, "hub plus eight clients");
        h.assertValueEqual(clients.get(8).status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.HUB_FULL, "ninth waits");
        hub.getUpgrades().setItem(0, new ItemStack(ModItems.LINK_UPGRADE.get()));
        h.assertValueEqual(hub.capacity(), 16, "a Link Upgrade adds eight places");
        h.assertValueEqual(network(h, hubAt).size(), 1 + 9, "ninth joins");
        h.assertValueEqual(clients.get(8).status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.CONNECTED, "ninth connected");
        h.assertTrue(!hub.getUpgrades().canPlaceItem(1, new ItemStack(ModItems.DIMENSIONAL_UPGRADE.get())), "hubs take no Dimensional Upgrade");
        h.succeed();
    }

    /** Advanced Hub to Advanced Client works across dimensions; a basic client in another dimension does not join. */
    /**
     * A Wireless Hub or Client that is not advanced never links across dimensions, even when the other end
     * sits at the same coordinates and well within range: basic hub with a basic or Advanced Client, and an
     * Advanced Hub with a basic client.
     */
    private static void basicWirelessStaysInItsDimension(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel nether = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "the test server has a Nether");
        BlockPos hubAt = new BlockPos(0, 1, 0);
        powered(h, new BlockPos(0, 1, 1));
        // The same x and z in the Nether: with four Range Upgrades (320 blocks) it would be in reach if dimensions were ignored.
        BlockPos abs = h.absolutePos(hubAt);
        BlockPos far = new BlockPos(abs.getX(), 100, abs.getZ());
        int cx = far.getX() >> 4;
        int cz = far.getZ() >> 4;
        nether.setChunkForced(cx, cz, true);
        try {
            for (boolean advancedHub : new boolean[] {false, true}) {
                var hub = hub(h, hubAt, advancedHub);
                for (int i = 0; i < dev.ironvault.item.UpgradeItem.SLOTS; i++) hub.getUpgrades().setItem(i, new ItemStack(ModItems.RANGE_UPGRADE.get()));
                h.assertTrue(hub.range() * hub.range() >= abs.distSqr(far), "in range, if distance alone counted");
                for (boolean advancedClient : new boolean[] {false, true}) {
                    if (advancedHub && advancedClient) continue;
                    nether.setBlock(far, (advancedClient ? ModBlocks.ADVANCED_WIRELESS_CLIENT.get() : ModBlocks.WIRELESS_CLIENT.get()).defaultBlockState(), 3);
                    var client = (dev.ironvault.wireless.WirelessClientBlockEntity) nether.getBlockEntity(far);
                    client.setHub(hub.globalPos());
                    String pair = (advancedHub ? "Advanced Hub" : "Hub") + " with " + (advancedClient ? "Advanced Client" : "Client");
                    h.assertTrue(hub.lists(client.globalPos()), pair + ": the hub lists the client");
                    h.assertFalse(hub.reaches(client), pair + ": does not reach another dimension");
                    h.assertValueEqual(client.status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.OTHER_DIMENSION, pair);
                    StorageNetwork remote = NetworkManager.get(nether, far);
                    h.assertTrue(remote != network(h, hubAt) && !network(h, hubAt).contains(nether, far), pair + ": networks stay apart");
                    nether.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        } finally {
            nether.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
            nether.setChunkForced(cx, cz, false);
        }
        h.succeed();
    }

    /** Whether a block-owned chunk-loading ticket (the kind Advanced Wireless devices use) holds this chunk. */
    private static boolean blockTicketAt(net.minecraft.server.level.ServerLevel level, int chunkX, int chunkZ) {
        var storage = level.getDataStorage().computeIfAbsent(net.minecraft.world.level.TicketStorage.TYPE);
        return storage.getTickets(net.minecraft.world.level.ChunkPos.pack(chunkX, chunkZ)).stream()
                .anyMatch(t -> t.getType() == net.neoforged.neoforge.common.NeoForgeMod.BLOCK_TICKET.value());
    }

    /**
     * A linked Advanced Client keeps its own chunk and the chunks its cabled network reaches loaded (here a
     * cable run into the next chunk, ending at a chest one chunk further on); the Advanced Hub keeps its own.
     * Unlinking lets the chunks go, and so does breaking the device. The client sits in chunks of its own,
     * away from the test area, so the counts are exact.
     */
    private static void advancedWirelessLoadsChunks(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        BlockPos hubAt = new BlockPos(0, 1, 0);
        var hub = hub(h, hubAt, true);
        powered(h, new BlockPos(0, 1, 1));
        int baseX = -40 * 16;
        BlockPos far = new BlockPos(baseX + 8, 100, 8);
        for (int c = -40; c <= -37; c++) level.setChunkForced(c, 0, true);
        try {
            level.setBlock(far, ModBlocks.ADVANCED_WIRELESS_CLIENT.get().defaultBlockState(), 3);
            for (int x = baseX + 9; x < baseX + 32; x++) level.setBlock(new BlockPos(x, 100, 8), ModBlocks.CABLE.get().defaultBlockState(), 3);
            level.setBlock(new BlockPos(baseX + 32, 100, 8), Blocks.CHEST.defaultBlockState(), 3);
            var client = (dev.ironvault.wireless.WirelessClientBlockEntity) level.getBlockEntity(far);
            client.setHub(hub.globalPos());
            int hubChunkX = h.absolutePos(hubAt).getX() >> 4;
            int hubChunkZ = h.absolutePos(hubAt).getZ() >> 4;
            // Newly forced chunks start ticking once their neighbours have generated.
            h.startSequence()
                    .thenWaitUntil(() -> h.assertTrue(level.shouldTickBlocksAt(net.minecraft.world.level.ChunkPos.pack(far)), "client's chunk ticking"))
                    .thenWaitUntil(() -> h.assertValueEqual(client.chunkLoader().count(), 3, "client: its chunk, the cable's, and the chest's"))
                    .thenExecute(() -> {
                        h.assertValueEqual(client.status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.CONNECTED, "linked");
                        for (int c = -40; c <= -38; c++) h.assertTrue(blockTicketAt(level, c, 0), "chunk " + c + ",0 held");
                        h.assertFalse(blockTicketAt(level, -37, 0), "nothing of the network in chunk -37,0");
                        h.assertTrue(hub.chunkLoader().count() >= 1 && blockTicketAt(level, hubChunkX, hubChunkZ), "hub holds its own chunk");
                        client.setHub(null);
                    })
                    .thenWaitUntil(() -> h.assertValueEqual(client.chunkLoader().count(), 0, "unlinked: nothing held"))
                    .thenWaitUntil(() -> h.assertValueEqual(hub.chunkLoader().count(), 0, "hub without clients: nothing held"))
                    .thenExecute(() -> {
                        for (int c = -40; c <= -38; c++) h.assertFalse(blockTicketAt(level, c, 0), "chunk " + c + ",0 released");
                        // Link again, then break the client: its chunks go with it.
                        client.setHub(hub.globalPos());
                    })
                    .thenWaitUntil(() -> h.assertValueEqual(client.chunkLoader().count(), 3, "linked again"))
                    .thenExecute(() -> {
                        level.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                        for (int c = -40; c <= -38; c++) h.assertFalse(blockTicketAt(level, c, 0), "broken: chunk " + c + ",0 released");
                        cleanUpChunkTest(level, baseX);
                    })
                    .thenSucceed();
        } catch (RuntimeException e) {
            cleanUpChunkTest(level, baseX);
            throw e;
        }
    }

    private static void cleanUpChunkTest(net.minecraft.server.level.ServerLevel level, int baseX) {
        for (int x = baseX + 8; x <= baseX + 32; x++) level.setBlock(new BlockPos(x, 100, 8), Blocks.AIR.defaultBlockState(), 3);
        for (int c = -40; c <= -37; c++) level.setChunkForced(c, 0, false);
    }

    private static void advancedWirelessCrossesDimensions(GameTestHelper h) {
        var server = h.getLevel().getServer();
        net.minecraft.server.level.ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "the test server has a Nether");
        BlockPos hubAt = new BlockPos(0, 1, 0);
        var hub = hub(h, hubAt, true);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(0, 1, 1));
        h.getBlockEntity(new BlockPos(1, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        BlockPos far = new BlockPos(8, 100, 8);
        nether.setChunkForced(0, 0, true);
        try {
            nether.setBlock(far, ModBlocks.ADVANCED_WIRELESS_CLIENT.get().defaultBlockState(), 3);
            var client = (dev.ironvault.wireless.WirelessClientBlockEntity) nether.getBlockEntity(far);
            client.setHub(hub.globalPos());
            h.assertValueEqual(client.status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.CONNECTED, "advanced pair: connected");
            StorageNetwork remote = NetworkManager.get(nether, far);
            h.assertTrue(remote != null && remote == network(h, hubAt), "one network across dimensions");
            h.assertValueEqual(remote.insert(ItemResource.of(Items.NETHERRACK), 5, false), 5L, "stored from the Nether");
            h.assertValueEqual(network(h, hubAt).count(ItemResource.of(Items.NETHERRACK)), 5L, "arrives in the Overworld");

            nether.setBlock(far, ModBlocks.WIRELESS_CLIENT.get().defaultBlockState(), 3);
            var basic = (dev.ironvault.wireless.WirelessClientBlockEntity) nether.getBlockEntity(far);
            basic.setHub(hub.globalPos());
            h.assertValueEqual(basic.status(), dev.ironvault.wireless.WirelessClientBlockEntity.Status.OTHER_DIMENSION, "basic client: no");
            h.assertTrue(NetworkManager.get(nether, far) != network(h, hubAt), "basic client stays apart");
        } finally {
            nether.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
            nether.setChunkForced(0, 0, false);
        }
        h.succeed();
    }

    /** Ferrite smelts from the shared tags, and Vault Circuits take any c:ingots/ferrite. */
    private static void ferriteSmeltsAndCrafts(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getServer().getRecipeManager();
        for (Item from : new Item[] {ModItems.RAW_FERRITE.get(), ModItems.FERRITE_ORE.get(), ModItems.DEEPSLATE_FERRITE_ORE.get()}) {
            for (var type : java.util.List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                var input = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(from));
                var found = recipes.getRecipeFor(type, input, level);
                h.assertTrue(found.isPresent() && found.get().value().assemble(input).is(ModItems.FERRITE_INGOT.get()),
                        from + " cooks into a Ferrite Ingot");
            }
        }
        var ingots = net.minecraft.tags.ItemTags.create(Identifier.fromNamespaceAndPath("c", "ingots/ferrite"));
        h.assertTrue(new ItemStack(ModItems.FERRITE_INGOT.get()).is(ingots), "ingot is in c:ingots/ferrite");
        java.util.List<ItemStack> grid = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 1 || i == 7 ? new ItemStack(Items.REDSTONE) : i == 3 || i == 5 ? new ItemStack(Items.IRON_INGOT)
                    : i == 4 ? new ItemStack(ModItems.FERRITE_INGOT.get()) : ItemStack.EMPTY);
        }
        var input = CraftingInput.of(3, 3, grid);
        var circuit = recipes.getRecipeFor(RecipeType.CRAFTING, input, level);
        h.assertTrue(circuit.isPresent() && circuit.get().value().assemble(input).is(ModItems.VAULT_CIRCUIT.get()), "Vault Circuit from ferrite");
        // Cable: copper, Ferrite Ingot, copper in a row makes 8; three copper ingots no longer do.
        var cableRow = CraftingInput.of(3, 1, java.util.List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(ModItems.FERRITE_INGOT.get()),
                new ItemStack(Items.COPPER_INGOT)));
        var cable = recipes.getRecipeFor(RecipeType.CRAFTING, cableRow, level);
        h.assertTrue(cable.isPresent(), "Cable from copper and ferrite");
        ItemStack cables = cable.get().value().assemble(cableRow);
        h.assertTrue(cables.is(ModItems.CABLE.get()) && cables.getCount() == 8, "makes 8 Cables");
        var copperRow = CraftingInput.of(3, 1, java.util.List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.COPPER_INGOT),
                new ItemStack(Items.COPPER_INGOT)));
        h.assertFalse(recipes.getRecipeFor(RecipeType.CRAFTING, copperRow, level).map(r -> r.value().assemble(copperRow).is(ModItems.CABLE.get()))
                .orElse(false), "three copper ingots make no Cable");
        h.succeed();
    }

    /** The biome modifier adds both Ferrite ore features to Overworld biomes. */
    private static void ferriteGeneratesInOverworld(GameTestHelper h) {
        var biome = h.getLevel().getBiome(h.absolutePos(BlockPos.ZERO));
        var features = biome.value().getGenerationSettings().features();
        int step = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
        h.assertTrue(features.size() > step, "biome has an ores step");
        java.util.Set<String> ids = new java.util.HashSet<>();
        features.get(step).forEach(f -> f.unwrapKey().ifPresent(k -> ids.add(k.identifier().toString())));
        h.assertTrue(ids.contains("ironvault:ore_ferrite") && ids.contains("ironvault:ore_ferrite_small"),
                "ferrite ore features in " + biome.unwrapKey().map(k -> k.identifier().toString()).orElse("?"));
        h.succeed();
    }

    // ------------------------------------------------------------------ upgrades, the Upgrade Kit, sneak-use, generators on cables

    private static net.minecraft.world.InteractionResult sneakUse(GameTestHelper h, net.minecraft.world.entity.player.Player player, ItemStack stack, BlockPos rel) {
        player.setShiftKeyDown(true);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        BlockPos clicked = h.absolutePos(rel);
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(clicked).add(0, 0.5, 0), Direction.UP, clicked, false);
        return stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
    }

    /**
     * Stack Upgrades open rows of nine pattern slots on an Advanced Autocrafter (and in the Pattern Access
     * Terminal); Speed Upgrades multiply its crafts per operation. A regular Autocrafter takes neither.
     */
    private static void advancedAutocrafterUpgrades(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.ADVANCED_AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.AUTOCRAFTER.get());
        var adv = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        var regular = h.getBlockEntity(new BlockPos(3, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        Item A = Items.AIR;
        ItemStack planks = pattern(Items.OAK_PLANKS, 4, Items.OAK_LOG, A, A, A, A, A, A, A, A);
        var patterns = adv.getPatterns();
        h.assertValueEqual(adv.unlockedPatterns(), 9, "one row without upgrades");
        h.assertTrue(patterns.canPlaceItem(8, planks) && !patterns.canPlaceItem(9, planks), "only the first row takes patterns");
        h.assertTrue(!regular.getUpgrades().canPlaceItem(0, new ItemStack(ModItems.STACK_UPGRADE.get())), "a regular Autocrafter takes no Stack Upgrades");
        h.assertTrue(regular.getUpgrades().canPlaceItem(1, new ItemStack(ModItems.SPEED_UPGRADE.get()))
                && !regular.getUpgrades().canPlaceItem(2, new ItemStack(ModItems.SPEED_UPGRADE.get())), "but two Speed Upgrades");
        regular.getUpgrades().setItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get()));
        regular.getUpgrades().setItem(1, new ItemStack(ModItems.SPEED_UPGRADE.get()));
        h.assertValueEqual(regular.craftsPerOperation(), 6, "each adds its 2 crafts an operation again");
        h.assertTrue(adv.getUpgrades().canPlaceItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get())), "any card slot takes either card");
        // Saves from before one card per slot kept up to four in one slot: they come apart into one card per slot
        net.minecraft.world.SimpleContainer old = new net.minecraft.world.SimpleContainer(dev.ironvault.crafting.AutocrafterBlockEntity.UPGRADE_SLOTS);
        old.setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get(), 4));
        old.setItem(1, new ItemStack(ModItems.SPEED_UPGRADE.get(), 3));
        dev.ironvault.item.UpgradeItem.spread(old);
        h.assertValueEqual(dev.ironvault.item.UpgradeItem.count(old, dev.ironvault.item.UpgradeItem.Type.STACK), 4, "four Stack Upgrades kept");
        h.assertValueEqual(dev.ironvault.item.UpgradeItem.count(old, dev.ironvault.item.UpgradeItem.Type.SPEED), 3, "three Speed Upgrades kept");
        for (int i = 0; i < old.getContainerSize(); i++) h.assertTrue(old.getItem(i).getCount() <= 1, "one card per slot");

        // Through the window: shift-clicking six Stack Upgrades puts four in; the memory stack takes and gives back disks
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = (dev.ironvault.crafting.AutocrafterMenu) adv.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu.isAdvanced(), "advanced layout");
        int hotbar = menu.slots.size() - 9;
        player.getInventory().setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get(), 6));
        menu.quickMoveStack(player, hotbar);
        h.assertValueEqual(dev.ironvault.item.UpgradeItem.count(adv.getUpgrades(), dev.ironvault.item.UpgradeItem.Type.STACK), 4, "four Stack Upgrades at most, one per slot");
        h.assertValueEqual(player.getInventory().getItem(0).getCount(), 2, "two left over");
        h.assertValueEqual(adv.unlockedPatterns(), 45, "five rows with four Stack Upgrades");
        menu.setCarried(new ItemStack(ModItems.IRON_DISK.get()));
        h.assertTrue(menu.clickMenuButton(player, dev.ironvault.crafting.AutocrafterMenu.BUTTON_DISK_PUT), "disk put on the memory stack");
        h.assertTrue(menu.getCarried().isEmpty() && adv.getDisks().getItem(0).is(ModItems.IRON_DISK.get()), "disk in the first disk slot");
        h.assertTrue(menu.clickMenuButton(player, dev.ironvault.crafting.AutocrafterMenu.BUTTON_DISK_TAKE), "disk taken off the stack");
        h.assertTrue(menu.getCarried().is(ModItems.IRON_DISK.get()) && adv.getDisks().isEmpty(), "disk back on the cursor");

        adv.getUpgrades().clearContent();
        adv.getUpgrades().setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get()));
        adv.getUpgrades().setItem(1, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(adv.unlockedPatterns(), 27, "three rows with two");
        h.assertTrue(patterns.canPlaceItem(26, planks) && !patterns.canPlaceItem(27, planks), "rows four and five stay locked");
        patterns.setItem(20, planks);
        h.assertTrue(network(h, new BlockPos(0, 1, 0)).patterns().containsKey(ItemResource.of(Items.OAK_PLANKS)), "a third-row pattern is craftable");
        var advRows = dev.ironvault.menu.PatternHolder.collect(network(h, new BlockPos(0, 1, 0))).stream()
                .filter(holder -> holder.pos().equals(h.absolutePos(new BlockPos(1, 1, 0)))).toList();
        h.assertValueEqual(advRows.size(), 3, "Pattern Access shows a row per unlocked row");
        h.assertTrue(!advRows.get(0).continued() && advRows.get(1).continued() && advRows.get(2).row() == 2
                && advRows.get(2).name().getString().equals(advRows.get(0).name().getString()),
                "...as one machine: rows two and three go on under the first, with its name");

        h.assertValueEqual(adv.craftsPerOperation(), 8, "8 crafts per operation without Speed Upgrades");
        for (int i = 2; i < 5; i++) adv.getUpgrades().setItem(i, new ItemStack(ModItems.SPEED_UPGRADE.get()));
        h.assertValueEqual(adv.craftsPerOperation(), 4096, "each Speed Upgrade makes it 8 times as fast");
        adv.getUpgrades().setItem(5, new ItemStack(ModItems.SPEED_UPGRADE.get()));
        h.assertValueEqual(adv.craftsPerOperation(), 32768, "all four: 32,768 an operation");

        adv.getUpgrades().setItem(0, ItemStack.EMPTY);
        adv.getUpgrades().setItem(1, ItemStack.EMPTY);
        h.assertTrue(patterns.getItem(20).is(ModItems.ENCODED_PATTERN.get()), "a locked row keeps its pattern");
        h.assertTrue(adv.patternList().isEmpty(), "...but doesn't use it");
        h.succeed();
    }

    /** Sneak-using the kit turns an Autocrafter into an Advanced one, keeping its block entity, patterns and disks. */
    private static void upgradeKitKeepsContents(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 0);
        crafter.getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        ItemStack kit = new ItemStack(ModItems.AUTOCRAFTER_UPGRADE_KIT.get(), 2);
        h.assertValueEqual(sneakUse(h, player, kit, new BlockPos(1, 1, 0)), net.minecraft.world.InteractionResult.SUCCESS, "kit used");
        h.assertBlockPresent(ModBlocks.ADVANCED_AUTOCRAFTER.get(), new BlockPos(1, 1, 0));
        var after = h.getBlockEntity(new BlockPos(1, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        h.assertTrue(after == crafter && after.isAdvanced(), "same block entity, now advanced");
        h.assertTrue(after.getPatterns().getItem(1).is(ModItems.ENCODED_PATTERN.get()), "patterns kept");
        h.assertTrue(after.getDisks().getItem(0).is(ModItems.IRON_DISK.get()), "disk kept");
        h.assertValueEqual(kit.getCount(), 1, "one kit used up");
        h.assertTrue(network(h, new BlockPos(0, 1, 0)).patterns().containsKey(ItemResource.of(Items.CHEST)), "still crafts chests");
        h.assertValueEqual(sneakUse(h, player, kit, new BlockPos(1, 1, 0)), net.minecraft.world.InteractionResult.FAIL, "already advanced");
        h.assertValueEqual(kit.getCount(), 1, "no kit used the second time");
        h.succeed();
    }

    /** Sneak-use puts a disk into a drive and cards into an Advanced Autocrafter; aimed at anything else, a disk does nothing. */
    private static void sneakUseInsertsDisksAndCards(GameTestHelper h) {
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        powered(h, new BlockPos(1, 1, 0));
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.ADVANCED_AUTOCRAFTER.get());
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.AUTOCRAFTER.get());
        h.setBlock(new BlockPos(3, 1, 0), Blocks.STONE);
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        ItemStack disk = new ItemStack(ModItems.IRON_DISK.get());
        h.assertValueEqual(sneakUse(h, player, disk, new BlockPos(0, 1, 0)), net.minecraft.world.InteractionResult.SUCCESS, "disk inserted");
        h.assertTrue(disk.isEmpty(), "disk left the hand");
        h.assertTrue(h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().getItem(0).is(ModItems.IRON_DISK.get()), "disk in the drive");

        ItemStack cards = new ItemStack(ModItems.SPEED_UPGRADE.get(), 6);
        for (int i = 0; i < 5; i++) sneakUse(h, player, cards, new BlockPos(2, 1, 0));
        var adv = h.getBlockEntity(new BlockPos(2, 1, 0), dev.ironvault.crafting.AutocrafterBlockEntity.class);
        h.assertValueEqual(dev.ironvault.item.UpgradeItem.count(adv.getUpgrades(), dev.ironvault.item.UpgradeItem.Type.SPEED), 4, "four Speed Upgrades went in");
        h.assertValueEqual(cards.getCount(), 2, "the fifth was refused");
        ItemStack stackCard = new ItemStack(ModItems.STACK_UPGRADE.get());
        h.assertValueEqual(sneakUse(h, player, stackCard, new BlockPos(1, 1, 1)), net.minecraft.world.InteractionResult.FAIL, "a regular Autocrafter refuses Stack Upgrades");
        h.assertValueEqual(stackCard.getCount(), 1, "card kept");
        for (int i = 0; i < 3; i++) sneakUse(h, player, cards, new BlockPos(1, 1, 1));
        h.assertValueEqual(cards.getCount(), 0, "it takes two Speed Upgrades");
        h.assertValueEqual(dev.ironvault.item.UpgradeItem.count(h.getBlockEntity(new BlockPos(1, 1, 1), dev.ironvault.crafting.AutocrafterBlockEntity.class).getUpgrades(),
                dev.ironvault.item.UpgradeItem.Type.SPEED), 2, "both in");

        ItemStack second = new ItemStack(ModItems.IRON_DISK.get());
        h.assertValueEqual(sneakUse(h, player, second, new BlockPos(3, 1, 0)), net.minecraft.world.InteractionResult.FAIL, "aimed at stone: nothing happens");
        h.assertValueEqual(second.getCount(), 1, "disk not taken apart");
        h.assertValueEqual(sneakUse(h, player, second, new BlockPos(1, 1, 1)), net.minecraft.world.InteractionResult.SUCCESS, "empty disk into an Autocrafter's memory");
        h.succeed();
    }

    /** A generator next to a cable charges the network's Power Cell through it, and the cable reaches out to it. */
    private static void generatorChargesCellThroughCable(GameTestHelper h) {
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(0, 1, 0), 0);
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(3, 1, 0), ModBlocks.COAL_GENERATOR.get());
        h.setBlock(new BlockPos(2, 2, 0), ModBlocks.SOLAR_PANEL.get());
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.SOLAR_PANEL.get());
        h.getBlockEntity(new BlockPos(3, 1, 0), CoalGeneratorBlockEntity.class).getFuel().setItem(0, new ItemStack(Items.COAL, 1));
        BlockState cable = h.getBlockState(new BlockPos(2, 1, 0));
        h.assertTrue(dev.ironvault.bus.CableBusBlock.isConnected(cable, Direction.EAST), "the cable reaches out to the generator");
        h.assertTrue(dev.ironvault.bus.CableBusBlock.isConnected(cable, Direction.UP), "...and to the solar panel on top of it");
        h.assertTrue(!dev.ironvault.bus.CableBusBlock.isConnected(cable, Direction.SOUTH), "...but draws no arm over a low panel beside it");
        h.succeedWhen(() -> h.assertTrue(cell.getEnergy() >= 1_000, "cell charged through the cable, has " + cell.getEnergy()));
    }

    /** A Potato Battery charges a Power Cell under it and one through a cable, in the dark, and the cable under it reaches up. */
    private static void potatoBatteryChargesCell(GameTestHelper h) {
        PowerCellBlockEntity cell = powerCell(h, new BlockPos(0, 1, 0), 0);
        h.setBlock(new BlockPos(0, 2, 0), ModBlocks.POTATO_BATTERY.get());
        h.setBlock(new BlockPos(0, 3, 0), Blocks.STONE);   // no sky needed
        PowerCellBlockEntity far = powerCell(h, new BlockPos(3, 1, 0), 0);
        h.setBlock(new BlockPos(2, 1, 0), ModBlocks.CABLE.get());
        h.setBlock(new BlockPos(2, 2, 0), ModBlocks.POTATO_BATTERY.get());
        h.assertTrue(dev.ironvault.bus.CableBusBlock.isConnected(h.getBlockState(new BlockPos(2, 1, 0)), Direction.UP),
                "the cable reaches up to the battery on it");
        h.succeedWhen(() -> {
            h.assertTrue(cell.getEnergy() >= 40, "the cell under the battery charged, has " + cell.getEnergy());
            h.assertTrue(far.getEnergy() >= 40, "the cell on the cable charged, has " + far.getEnergy());
        });
    }

    private static dev.ironvault.crafting.JobRequesterBlockEntity requester(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, ModBlocks.JOB_REQUESTER.get());
        return h.getBlockEntity(rel, dev.ironvault.crafting.JobRequesterBlockEntity.class);
    }

    /**
     * A Job Requester keeps planks in stock in batches, one job at a time, but leaves the logs it was told to keep:
     * 10 logs, keep 6, batches of 8 planks (2 logs) make two batches and then wait.
     */
    private static void jobRequesterKeepsStock(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 10);
        var requester = requester(h, new BlockPos(1, 2, 0));
        requester.setTarget(0, new ItemStack(Items.OAK_PLANKS));
        requester.edit(0, 8, 20, 6);
        requester.toggle(0);
        h.assertTrue(requester.settings(0).enabled(), "ticked");
        int[] most = {0};
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 2, 0)));
        h.onEachTick(() -> {
            most[0] = Math.max(most[0], crafter.queueSize());
            for (var job : crafter.jobs()) {
                h.assertTrue(job.source() != null && job.source().pos().equals(here) && job.source().row() == 0, "job tagged with its requester");
                h.assertValueEqual(job.amount, 8, "a batch of 8");
                // The tag survives a save
                var saved = dev.ironvault.crafting.CraftingJob.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, job).getOrThrow();
                var loaded = dev.ironvault.crafting.CraftingJob.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow();
                h.assertValueEqual(loaded.source(), job.source(), "source saved");
            }
        });
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.OAK_PLANKS)), 16L, "two batches of planks");
            h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 6L, "six logs kept");
            h.assertValueEqual(requester.status(0), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_KEEPING, "waiting to keep the logs");
            var shortOf = requester.views(n).get(0).shortOf();
            h.assertTrue(shortOf.size() == 1 && shortOf.get(0).resource().equals(ItemResource.of(Items.OAK_LOG)) && shortOf.get(0).amount() >= 1,
                    "lists the logs it is keeping back, got " + shortOf);
            h.assertValueEqual(crafter.queueSize(), 0, "nothing running");
            h.assertValueEqual(most[0], 1, "one job at a time");
        });
    }

    /** A job that can't start for want of ingredients lists what it is short of, and stops listing once it can run. */
    private static void jobRequesterListsShortfalls(GameTestHelper h) {
        craftingSetup(h, 1);
        var requester = requester(h, new BlockPos(1, 2, 0));
        requester.setTarget(0, new ItemStack(Items.CHEST));
        requester.edit(0, 1, 1, 0);
        requester.toggle(0);
        boolean[] stocked = {false};
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            if (!stocked[0]) {
                h.assertValueEqual(requester.status(0), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_MISSING, "missing ingredients");
                var shortOf = requester.views(n).get(0).shortOf();
                // A chest is 8 planks, 2 logs; storage has 1
                h.assertTrue(shortOf.size() == 1 && shortOf.get(0).resource().equals(ItemResource.of(Items.OAK_LOG))
                        && shortOf.get(0).amount() == 1, "short of 1 log, got " + shortOf);
                n.insert(ItemResource.of(Items.OAK_LOG), 1, false);
                stocked[0] = true;
                h.fail("now with enough logs");
            }
            h.assertValueEqual(n.count(ItemResource.of(Items.CHEST)), 1L, "the chest got made");
            h.assertTrue(requester.views(n).get(0).shortOf().isEmpty(), "nothing listed as short any more");
        });
    }

    /** Below the stop level it tops up to exactly the stop level (a smaller last batch), then stops asking. */
    private static void jobRequesterStopsAtMax(GameTestHelper h) {
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = craftingSetup(h, 10);
        var requester = requester(h, new BlockPos(1, 2, 0));
        network(h, new BlockPos(0, 1, 0)).insert(ItemResource.of(Items.CHEST), 1, false);
        requester.setTarget(0, new ItemStack(Items.CHEST));
        requester.edit(0, 2, 4, 0);
        requester.toggle(0);
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(n.count(ItemResource.of(Items.CHEST)), 4L, "topped up to 4: a batch of 2, then 1");
            h.assertValueEqual(requester.status(0), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_STOCKED, "stocked");
            h.assertValueEqual(crafter.queueSize(), 0, "nothing running");
            // 3 chests = 24 planks = 6 logs
            h.assertValueEqual(n.count(ItemResource.of(Items.OAK_LOG)), 4L, "logs used for 3 chests");
        });
    }

    /** New jobs start switched off with a stack per batch; Stack Upgrades open rows; problems are reported. */
    private static void jobRequesterSettings(GameTestHelper h) {
        craftingSetup(h, 0);
        var requester = requester(h, new BlockPos(1, 2, 0));
        h.assertValueEqual(requester.unlockedJobs(), 8, "one row to start");
        requester.upgrades().setItem(0, new ItemStack(ModItems.STACK_UPGRADE.get()));
        requester.upgrades().setItem(1, new ItemStack(ModItems.STACK_UPGRADE.get()));
        h.assertValueEqual(requester.unlockedJobs(), 24, "three rows with two Stack Upgrades");
        requester.setTarget(3, new ItemStack(Items.ENDER_PEARL));
        var s = requester.settings(3);
        h.assertTrue(!s.enabled() && s.batch() == 16 && s.max() == 64 && s.keep() == 0, "fresh settings for pearls: " + s);
        requester.edit(3, 0, -5, 2_000_000_000);
        s = requester.settings(3);
        h.assertTrue(s.batch() == 1 && s.max() == 1 && s.keep() == dev.ironvault.crafting.JobRequesterBlockEntity.MAX_AMOUNT, "clamped: " + s);
        requester.toggle(3);                                     // no pattern makes pearls
        requester.setTarget(4, new ItemStack(Items.CHEST));
        requester.toggle(4);                                     // no logs to make chests from
        requester.setTarget(5, new ItemStack(Items.CHEST));      // left unticked
        requester.setTarget(6, dev.ironvault.crafting.GhostFluid.stack(water(), 1000)); // a fluid job
        var f = requester.settings(6);
        h.assertTrue(f.batch() == 1000 && f.max() == 16_000, "fluid jobs count in mB: " + f);
        h.assertTrue(dev.ironvault.crafting.JobRequesterBlockEntity.resource(requester.targets().getItem(6)).equals(water()), "the job is for water");
        requester.toggle(6);                                     // no pattern makes water
        requester.setTarget(9, new ItemStack(Items.OAK_PLANKS));
        requester.toggle(9);
        requester.setTarget(9, new ItemStack(Items.STICK));      // a new item starts over, switched off
        h.assertTrue(!requester.settings(9).enabled(), "a new item starts unticked");
        h.succeedWhen(() -> {
            h.assertValueEqual(requester.status(3), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_NO_PATTERN, "pearls: no pattern");
            h.assertValueEqual(requester.status(4), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_MISSING, "chests: no logs");
            h.assertValueEqual(requester.status(5), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_OFF, "unticked: off");
            h.assertValueEqual(requester.status(6), dev.ironvault.crafting.JobRequesterBlockEntity.STATUS_NO_PATTERN, "water: no pattern");
        });
    }
}
