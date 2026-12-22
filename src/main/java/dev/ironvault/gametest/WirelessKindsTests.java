package dev.ironvault.gametest;

import static dev.ironvault.gametest.IronvaultGameTests.wirelessPlayer;

import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.item.TerminalSlot;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessTerminalItem;
import dev.ironvault.menu.CraftingStatusMenu;
import dev.ironvault.menu.CraftingTerminalMenu;
import dev.ironvault.menu.PatternAccessMenu;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.menu.TerminalHost;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.menu.TerminalMenu;
import dev.ironvault.menu.WirelessCardsMenu;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The wireless Pattern Encoding, Pattern Access, Crafting Status and Universal Terminals, and the card screen every wireless terminal has. */
final class WirelessKindsTests {
    private WirelessKindsTests() {
    }

    static void register(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("wireless_terminal_kinds", () -> WirelessKindsTests::kinds);
        tests.register("wireless_cards_screen", () -> WirelessKindsTests::cardsScreen);
        tests.register("wireless_admin_terminals", () -> WirelessKindsTests::adminOnly);
    }

    /** Puts a linked wireless terminal of another kind in the player's slot 4, where {@link IronvaultGameTests#wirelessPlayer} put one. */
    private static ItemStack swap(ServerPlayer player, Item kind) {
        ItemStack old = player.getInventory().getItem(4);
        ItemStack terminal = new ItemStack(kind);
        terminal.set(ModComponents.WIRELESS_LINK.get(), old.get(ModComponents.WIRELESS_LINK.get()));
        player.getInventory().setItem(4, terminal);
        return terminal;
    }

    /**
     * Each kind opens its own screen: Pattern Encoding with the card slots (its grid and patterns kept on the item),
     * Pattern Access, Crafting Status, and Universal with its tabs and no card needed.
     */
    private static void kinds(GameTestHelper h) {
        ServerPlayer player = wirelessPlayer(h);
        TerminalSlot slot = TerminalSlot.inventory(4);
        h.assertTrue(WirelessTerminalItem.host(player, slot) == null, "a plain Wireless Terminal opens its grid, not another screen");

        swap(player, ModItems.WIRELESS_PATTERN_TERMINAL.get());
        TerminalHost pattern = WirelessTerminalItem.host(player, slot);
        h.assertTrue(pattern != null && pattern.kind() == TerminalKind.PATTERN, "a Wireless Pattern Encoding Terminal");
        var encoding = pattern.createShownMenu(1, player.getInventory(), List.of());
        h.assertTrue(encoding instanceof PatternTerminalMenu menu && menu.hasSidePanel()
                && menu.sideSlotCount() == WirelessTerminalItem.SLOTS && menu.universalTab() == null,
                "opens the Pattern Encoding screen with the card slots, not as a tab");
        var menu = (PatternTerminalMenu) encoding;
        menu.clicked(menu.playerSlotStart() + 27 + 4, 0, ContainerInput.PICKUP, player);
        h.assertTrue(menu.getCarried().isEmpty() && player.getInventory().getItem(4).is(ModItems.WIRELESS_PATTERN_TERMINAL.get()),
                "the terminal can't be moved while its screen is open");
        pattern.encoder().patterns.setItem(PatternEncoder.BLANK, new ItemStack(ModItems.BLANK_PATTERN.get(), 5));
        pattern.encoder().inputs.setItem(0, new ItemStack(Items.OAK_LOG));
        TerminalHost again = WirelessTerminalItem.host(player, slot);
        h.assertValueEqual(again.encoder().patterns.getItem(PatternEncoder.BLANK).getCount(), 5, "blank patterns are kept on the item");
        h.assertTrue(again.encoder().inputs.getItem(0).is(Items.OAK_LOG), "so is the grid");

        swap(player, ModItems.WIRELESS_PATTERN_ACCESS_TERMINAL.get());
        TerminalHost access = WirelessTerminalItem.host(player, slot);
        h.assertTrue(access != null && access.kind() == TerminalKind.ACCESS
                && access.createShownMenu(1, player.getInventory(), List.of()) instanceof PatternAccessMenu a && a.universalTab() == null,
                "a Wireless Pattern Access Terminal opens the Pattern Access screen");

        swap(player, ModItems.WIRELESS_CRAFTING_STATUS_TERMINAL.get());
        TerminalHost status = WirelessTerminalItem.host(player, slot);
        h.assertTrue(status != null && status.kind() == TerminalKind.STATUS
                && status.createShownMenu(1, player.getInventory(), List.of()) instanceof CraftingStatusMenu,
                "a Wireless Crafting Status Terminal opens the Crafting Status screen");

        ItemStack universalItem = swap(player, ModItems.WIRELESS_UNIVERSAL_TERMINAL.get());
        TerminalHost universal = WirelessTerminalItem.host(player, slot);
        h.assertTrue(universal != null && universal.kind() == TerminalKind.UNIVERSAL, "a Wireless Universal Terminal, without a Universal Card");
        var crafting = universal.createShownMenu(1, player.getInventory(), List.of());
        h.assertTrue(crafting instanceof CraftingTerminalMenu c && c.hasSidePanel() && c.universalTab() == TerminalKind.CRAFTING,
                "opens on the Crafting tab, with the card slots");
        universal.setTab(TerminalKind.STATUS);
        h.assertValueEqual(universalItem.get(ModComponents.TERMINAL_TAB.get()), TerminalKind.STATUS, "its tab is kept on the item");
        var statusTab = WirelessTerminalItem.host(player, slot).createShownMenu(1, player.getInventory(), List.of());
        h.assertTrue(statusTab instanceof CraftingStatusMenu s && ((TerminalMenu) s).universalTab() == TerminalKind.STATUS,
                "and it reopens on that tab");
        h.succeed();
    }

    /**
     * Sneak-using any wireless terminal opens its cards: they're the terminal's own card slots, cards shift-click in from
     * the inventory and are saved on the terminal, and the terminal itself can't be moved meanwhile.
     */
    private static void cardsScreen(GameTestHelper h) {
        ServerPlayer player = wirelessPlayer(h);
        ItemStack terminal = swap(player, ModItems.WIRELESS_CRAFTING_STATUS_TERMINAL.get());
        WirelessCardsMenu cards = new WirelessCardsMenu(1, player.getInventory(), TerminalSlot.inventory(4),
                (WirelessTerminalItem) ModItems.WIRELESS_CRAFTING_STATUS_TERMINAL.get());
        int inventoryStart = WirelessTerminalItem.SLOTS;
        player.getInventory().setItem(9, new ItemStack(ModItems.RANGE_UPGRADE.get(), 2));
        cards.quickMoveStack(player, inventoryStart);   // inventory slot 9 is the first row
        h.assertValueEqual(UpgradeItem.count(dev.ironvault.menu.ItemUpgradeContainer.read(terminal), UpgradeItem.Type.RANGE), 2,
                "the Range Upgrades went onto the terminal");
        h.assertValueEqual(WirelessTerminalItem.bonusRange(cards.cards()), 2 * WirelessTerminalItem.RANGE_PER_UPGRADE, "128 blocks more range");
        cards.clicked(inventoryStart + 27 + 4, 0, ContainerInput.PICKUP, player);
        h.assertTrue(cards.getCarried().isEmpty() && player.getInventory().getItem(4) == terminal, "the terminal stays put");
        h.assertTrue(cards.stillValid(player), "open while the terminal is there");
        player.getInventory().setItem(4, ItemStack.EMPTY);
        h.assertTrue(!cards.stillValid(player), "and closes when it's gone");
        h.succeed();
    }

    /** Patterns and jobs are for the network's admins: a player trusted only as a user is turned away. */
    private static void adminOnly(GameTestHelper h) {
        ServerPlayer player = wirelessPlayer(h);
        var server = h.getLevel().getServer();
        java.util.UUID owner = java.util.UUID.randomUUID();
        h.setBlock(new BlockPos(0, 1, 1), ModBlocks.NETWORK_LOCK.get());
        dev.ironvault.security.NetworkAccess.setOwner(h.getBlockEntity(new BlockPos(0, 1, 1), dev.ironvault.security.NetworkLockBlockEntity.class), owner);
        var trust = dev.ironvault.security.TrustData.get(server);
        trust.trust(owner, player.getUUID(), dev.ironvault.security.TrustData.Role.USER);
        TerminalSlot slot = TerminalSlot.inventory(4);
        for (Item kind : List.of(ModItems.WIRELESS_PATTERN_TERMINAL.get(), ModItems.WIRELESS_PATTERN_ACCESS_TERMINAL.get(),
                ModItems.WIRELESS_CRAFTING_STATUS_TERMINAL.get())) {
            swap(player, kind);
            h.assertTrue(!((WirelessTerminalItem) kind).open(player, slot), kind + " is turned away for a user");
        }
        trust.trust(owner, player.getUUID(), dev.ironvault.security.TrustData.Role.ADMIN);
        h.assertTrue(dev.ironvault.security.NetworkAccess.canUse(player, IronvaultGameTests.network(h, new BlockPos(0, 1, 0))),
                "an admin may use them");
        h.succeed();
    }
}
