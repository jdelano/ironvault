package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.network;
import static dev.ironvault.gametest.IronvaultGameTests.pattern;
import static dev.ironvault.gametest.IronvaultGameTests.powered;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.CraftingPlan;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.Reusables;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/** Ingredients a recipe gives back unchanged (Mystical Agriculture's Master Infusion Crystal): a job needs one, not one per craft. */
final class ReuseTests {
    private ReuseTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("reusable_ingredient_planned_once", () -> ReuseTests::plannedOnce);
        // The real thing: only with Mystical Agriculture (./gradlew runGameTestServer -PwithMysticalAgriculture)
        if (ModList.get() != null && ModList.get().isLoaded("mysticalagriculture")) {
            tests.register("master_infusion_crystal_reused", () -> ReuseTests::masterInfusionCrystal);
        }
    }

    private static PatternData crafting(Item output, int count, Item... grid) {
        List<ItemStack> inputs = new ArrayList<>();
        for (Item item : grid) inputs.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        return new PatternData(inputs, new ItemStack(output, count));
    }

    private static void add(Map<Resource, List<PatternData>> patterns, PatternData p) {
        patterns.computeIfAbsent(p.mainOutput(), k -> new ArrayList<>()).add(p);
    }

    /**
     * On paper, with a diamond standing in for a crystal the recipe gives back: ten crafts need one diamond; two steps
     * that both reuse it still need one; a step that uses diamonds up needs its own on top. With a real recipe, an
     * ingredient that comes back changed (cake's milk buckets come back empty) isn't reusable.
     */
    private static void plannedOnce(GameTestHelper h) {
        Item A = Items.AIR, D = Items.DIAMOND, S = Items.COBBLESTONE, G = Items.GRAVEL;
        Resource diamond = ItemResource.of(D);
        PatternData bricks = crafting(Items.STONE_BRICKS, 1, S, S, A, S, D, A, A, A, A);
        PatternData slabs = crafting(Items.STONE_BRICK_SLAB, 1, Items.STONE_BRICKS, D, A, A, A, A, A, A, A);
        PatternData chiseled = crafting(Items.CHISELED_STONE_BRICKS, 1, G, D, A, A, A, A, A, A, A);
        Map<Resource, List<PatternData>> patterns = new HashMap<>();
        add(patterns, bricks);
        add(patterns, slabs);
        add(patterns, chiseled);
        Map<Resource, Long> stock = new HashMap<>(Map.of(ItemResource.of(S), 1000L, diamond, 1L, ItemResource.of(G), 100L));
        java.util.function.Function<PatternData, Set<Resource>> reusable = p -> p == chiseled ? Set.of() : Set.of(diamond);

        CraftingPlan ten = CraftingPlan.plan(ItemResource.of(Items.STONE_BRICKS), 10, stock, patterns, p -> Map.of(), reusable);
        h.assertTrue(ten.isPossible(), "ten crafts with one diamond: " + ten.missing);
        h.assertValueEqual(ten.reserve.get(diamond), 1L, "one diamond for ten crafts");
        CraftingPlan before = CraftingPlan.plan(ItemResource.of(Items.STONE_BRICKS), 10, stock, patterns);
        h.assertValueEqual(before.missing.get(diamond), 9L, "without knowing it comes back, ten crafts need ten");

        CraftingPlan chain = CraftingPlan.plan(ItemResource.of(Items.STONE_BRICK_SLAB), 5, stock, patterns, p -> Map.of(), reusable);
        h.assertTrue(chain.isPossible(), "two steps reusing the diamond: " + chain.missing);
        h.assertValueEqual(chain.reserve.get(diamond), 1L, "they share one diamond");

        stock.put(diamond, 4L);
        CraftingPlan used = CraftingPlan.plan(ItemResource.of(Items.CHISELED_STONE_BRICKS), 3, stock, patterns, p -> Map.of(), reusable);
        h.assertValueEqual(used.reserve.get(diamond), 3L, "a step that uses diamonds up needs one per craft");

        // A real recipe: the cake gives its milk buckets back as empty buckets, which can't be milk again
        Item M = Items.MILK_BUCKET, U = Items.SUGAR, E = Items.EGG, W = Items.WHEAT;
        PatternData cake = crafting(Items.CAKE, 1, M, M, M, U, E, U, W, W, W);
        h.assertTrue(cake.findRecipe(h.getLevel()).isPresent(), "the cake pattern matches the cake recipe");
        h.assertTrue(Reusables.of(cake, h.getLevel()).isEmpty(), "milk buckets come back changed, so they aren't reusable");
        h.succeed();
    }

    private static Item ma(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mysticalagriculture", id));
    }

    /**
     * Mystical Agriculture's Prudentium Essence (four Inferium Essence around an infusion crystal): with a Master
     * Infusion Crystal, which comes back after every craft, eight essences need one crystal, and it's back in storage
     * when the job is done.
     */
    private static void masterInfusionCrystal(GameTestHelper h) {
        Item inferium = ma("inferium_essence"), prudentium = ma("prudentium_essence"), crystal = ma("master_infusion_crystal");
        h.assertTrue(inferium != Items.AIR && prudentium != Items.AIR && crystal != Items.AIR, "Mystical Agriculture's items are there");
        h.setBlock(new BlockPos(0, 1, 0), ModBlocks.DISK_DRIVE.get());
        h.setBlock(new BlockPos(1, 1, 0), ModBlocks.AUTOCRAFTER.get());
        powered(h, new BlockPos(2, 1, 0));
        h.getBlockEntity(new BlockPos(0, 1, 0), DiskDriveBlockEntity.class).getDisks().setItem(0, new ItemStack(ModItems.IRON_DISK.get()));
        AutocrafterBlockEntity crafter = h.getBlockEntity(new BlockPos(1, 1, 0), AutocrafterBlockEntity.class);
        Item A = Items.AIR, I = inferium;
        crafter.getPatterns().setItem(0, pattern(prudentium, 1, A, I, A, I, crystal, I, A, I, A));
        StorageNetwork net = network(h, new BlockPos(0, 1, 0));
        net.insert(ItemResource.of(inferium), 32, false);
        net.insert(ItemResource.of(crystal), 1, false);
        PatternData data = crafter.getPatterns().getItem(0).get(ModComponents.PATTERN.get());
        h.assertTrue(data.findRecipe(h.getLevel()).isPresent(), "the pattern matches Mystical Agriculture's recipe");
        h.assertTrue(Reusables.of(data, h.getLevel()).contains(ItemResource.of(crystal)), "the recipe gives the crystal back");
        CraftingPlan plan = net.plan(ItemResource.of(prudentium), 8, net.resourceSnapshot(), net.patterns());
        h.assertTrue(plan.isPossible(), "eight essences with one crystal: missing " + plan.missing);
        h.assertValueEqual(plan.reserve.get(ItemResource.of(crystal)), 1L, "one crystal for eight crafts");
        crafter.addJob(CraftingJob.start(plan, net, null));
        h.succeedWhen(() -> {
            StorageNetwork n = network(h, new BlockPos(0, 1, 0));
            h.assertValueEqual(crafter.queueSize(), 0, "the job finished");
            h.assertValueEqual(n.count(ItemResource.of(prudentium)), 8L, "eight Prudentium Essence");
            h.assertValueEqual(n.count(ItemResource.of(inferium)), 0L, "all 32 Inferium Essence used");
            h.assertValueEqual(n.count(ItemResource.of(crystal)), 1L, "the crystal is back in storage");
        });
    }
}
