package dev.ironvault.gametest;

import dev.ironvault.compat.curios.CuriosTerminals;
import dev.ironvault.item.TerminalSlot;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.menu.ItemUpgradeContainer;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Wireless terminals in a Curios slot. Only registered when Curios is installed (./gradlew runGameTestServer
 * -PwithCurios). It uses a plain mock player: Curios fails on the game tests' mock server players (it can't sync their
 * slots), which also makes the tests that use those fail in a run with Curios.
 */
final class CuriosTests {
    private CuriosTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("curios_terminal_slot", () -> CuriosTests::terminalSlot);
    }

    private static ItemStack linkedTerminal(GameTestHelper h, ItemStack... cards) {
        ItemStack terminal = new ItemStack(ModItems.WIRELESS_TERMINAL.get());
        terminal.set(ModComponents.WIRELESS_LINK.get(), GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0))));
        terminal.set(ModComponents.UPGRADES.get(), ItemContainerContents.fromItems(List.of(cards)));
        return terminal;
    }

    /**
     * The "terminal" slot takes both wireless terminals and nothing else; a linked terminal there is the one the Open
     * Wireless Terminal key opens (unless one in the inventory comes first), its cards work from there, and its card
     * slots write back to the item in the Curios slot.
     */
    static void terminalSlot(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        ICuriosItemHandler curios = CuriosApi.getCuriosInventoryOrNull(player);
        h.assertTrue(curios != null, "the mock player has a Curios inventory");
        curios.reset();   // what Curios does when a player joins: give it the slots the datapacks list for players
        h.assertTrue(curios.getStacksHandler("terminal").isPresent(), "players have a terminal slot");
        SlotContext slot = new SlotContext("terminal", player, 0, false, true);
        h.assertTrue(CuriosApi.isStackValid(slot, new ItemStack(ModItems.WIRELESS_TERMINAL.get())), "it takes a Wireless Terminal");
        h.assertTrue(CuriosApi.isStackValid(slot, new ItemStack(ModItems.WIRELESS_CRAFTING_TERMINAL.get())), "and a Wireless Crafting Terminal");
        h.assertTrue(!CuriosApi.isStackValid(slot, new ItemStack(Items.STONE)), "but not anything else");

        ItemStack worn = linkedTerminal(h, new ItemStack(ModItems.MAGNET_CARD.get()));
        curios.setEquippedCurio("terminal", 0, worn);
        player.getInventory().setItem(3, new ItemStack(ModItems.WIRELESS_TERMINAL.get()));   // unlinked
        TerminalSlot found = WirelessTerminalItem.findTerminal(player);
        h.assertTrue(found instanceof CuriosTerminals.CurioSlot, "the key opens the linked terminal in the Curios slot, not the unlinked one");
        h.assertTrue(found.stack(player).has(ModComponents.WIRELESS_LINK.get()), "...which is the one in the slot");
        h.assertValueEqual(found.inventorySlot(), -1, "it isn't an inventory slot");
        h.assertTrue(WirelessCards.find(player, UpgradeItem.Type.MAGNET) == found.stack(player), "its Magnet Card works from there");
        h.assertTrue(WirelessCards.find(player, UpgradeItem.Type.RESTOCK).isEmpty(), "no Restock Card anywhere");

        // Its card slots, as the terminal's screen edits them, are saved on the item in the Curios slot
        ItemUpgradeContainer cards = new ItemUpgradeContainer(player, found);
        cards.setItem(1, new ItemStack(ModItems.RESTOCK_CARD.get()));
        cards.setChanged();
        h.assertTrue(WirelessCards.hasCard(curios.getStacksHandler("terminal").get().getStacks().getStackInSlot(0), UpgradeItem.Type.RESTOCK),
                "a card put in through its screen is on the terminal in the slot");

        // A linked terminal in the inventory still comes first
        player.getInventory().setItem(5, linkedTerminal(h));
        TerminalSlot first = WirelessTerminalItem.findTerminal(player);
        h.assertTrue(first != null && first.inventorySlot() == 5, "a linked terminal in the inventory comes before the Curios slot");
        h.succeed();
    }
}
