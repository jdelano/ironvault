package dev.ironvault.menu;

import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.setup.ModMenus;
import java.util.Optional;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Terminal with a 3x3 crafting grid. After each craft, emptied grid slots are refilled from
 * the network, so shift-clicking the result crafts as many as your storage allows.
 */
public class CraftingTerminalMenu extends GridMenu {
    /** Height of the crafting section under the item grid. */
    public static final int SECTION_H = 54;
    /** Positions within the crafting section, relative to {@link TerminalLayout#sectionX()} and {@link TerminalLayout#sectionY()}. */
    public static final int CRAFT_X = 23;
    public static final int CLEAR_X = CRAFT_X + 56;
    public static final int ARROW_X = CRAFT_X + 67;
    public static final int RESULT_X = CRAFT_X + 110;
    public static final int RESULT_DY = 18;
    public static final int RESULT_SLOT = 0;

    private final CraftingContainer craftSlots = new TransientCraftingContainer(this, 3, 3);
    private final ResultContainer resultSlots = new ResultContainer();
    private final Player player;

    public static CraftingTerminalMenu client(int id, Inventory inventory, net.minecraft.network.RegistryFriendlyByteBuf buf) {
        CraftingTerminalMenu menu = new CraftingTerminalMenu(id, inventory, null,
                buf.readBoolean() ? new net.minecraft.world.SimpleContainer(dev.ironvault.item.WirelessTerminalItem.SLOTS) : null);
        menu.setUniversalTab(TerminalKind.readTab(buf));
        return menu;
    }

    public CraftingTerminalMenu(int id, Inventory inventory, @Nullable GridHost host, @Nullable Container upgrades) {
        super(ModMenus.CRAFTING_TERMINAL.get(), id, inventory, host);
        this.player = inventory.player;
        int sx = defaultLayout().sectionX();
        int sy = defaultLayout().sectionY();
        addSlot(new RefillResultSlot(player, craftSlots, resultSlots, 0, sx + RESULT_X, sy + RESULT_DY));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new Slot(craftSlots, col + row * 3, sx + CRAFT_X + col * 18, sy + row * 18));
            }
        }
        addPlayerSlots();
        addUpgradeSlots(upgrades);
    }

    @Override
    public int sectionHeight() {
        return SECTION_H;
    }

    @Override
    public void applyLayout(TerminalLayout layout) {
        super.applyLayout(layout);
        Slot result = slots.get(RESULT_SLOT);
        result.x = layout.sectionX() + RESULT_X;
        result.y = layout.sectionY() + RESULT_DY;
        for (int i = 0; i < 9; i++) {
            Slot s = slots.get(1 + i);
            s.x = layout.sectionX() + CRAFT_X + (i % 3) * 18;
            s.y = layout.sectionY() + (i / 3) * 18;
        }
    }

    @Override
    public void slotsChanged(Container container) {
        if (container == craftSlots && player instanceof ServerPlayer serverPlayer) {
            updateResult(serverPlayer);
        }
    }

    private void updateResult(ServerPlayer serverPlayer) {
        ServerLevel level = serverPlayer.level();
        CraftingInput input = craftSlots.asCraftInput();
        ItemStack result = ItemStack.EMPTY;
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        if (recipe.isPresent() && resultSlots.setRecipeUsed(serverPlayer, recipe.get())) {
            ItemStack assembled = recipe.get().value().assemble(input);
            if (assembled.isItemEnabled(level.enabledFeatures())) result = assembled;
        }
        resultSlots.setItem(0, result);
        setRemoteSlot(0, result);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), 0, result));
    }

    @Override
    public void handleAction(ServerPlayer player, ItemResource resource, int action) {
        if (action == GridActionPayload.CLEAR_CRAFTING_GRID) {
            returnGrid(player);
            markDirty();
            broadcastChanges();
            return;
        }
        super.handleAction(player, resource, action);
    }

    /** Sends everything in the crafting grid back to the network (or the player's inventory). */
    private void returnGrid(Player player) {
        StorageNetwork network = network();
        for (int i = 0; i < craftSlots.getContainerSize(); i++) {
            ItemStack stack = craftSlots.removeItemNoUpdate(i);
            if (stack.isEmpty()) continue;
            ItemStack rest = network == null ? stack : network.insertStack(stack);
            if (rest.isEmpty()) continue;
            if (!player.isAlive() || (player instanceof ServerPlayer sp && sp.hasDisconnected())) {
                player.drop(rest, false);
            } else {
                player.getInventory().placeItemBackInInventory(rest);
            }
        }
        slotsChanged(craftSlots);
    }

    /**
     * Fills the grid for a recipe: first returns whatever is in the grid, then takes one of the first
     * available option for each slot, from the network or else the player's inventory.
     */
    public void fillGrid(ServerPlayer player, java.util.List<java.util.List<ItemStack>> options) {
        returnGrid(player);
        StorageNetwork network = network();
        for (int i = 0; i < Math.min(options.size(), craftSlots.getContainerSize()); i++) {
            for (ItemStack option : options.get(i)) {
                if (option.isEmpty()) continue;
                ItemStack got = network == null ? ItemStack.EMPTY : network.extractStack(ItemResource.of(option), 1);
                if (got.isEmpty()) got = takeFromInventory(player, option);
                if (!got.isEmpty()) {
                    craftSlots.setItem(i, got);
                    break;
                }
            }
        }
        slotsChanged(craftSlots);
        markDirty();
        broadcastChanges();
    }

    private static ItemStack takeFromInventory(Player player, ItemStack wanted) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (ItemStack.isSameItemSameComponents(s, wanted)) return s.split(1);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) returnGrid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex == RESULT_SLOT) {
            Slot slot = slots.get(slotIndex);
            if (!slot.hasItem()) return ItemStack.EMPTY;
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            stack.getItem().onCraftedBy(stack, player);
            if (!moveItemStackTo(stack, playerSlotStart(), playerSlotStart() + 36, true)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, original);
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
            player.drop(stack, false);
            return original;
        }
        if (slotIndex > RESULT_SLOT && slotIndex <= 9) {
            Slot slot = slots.get(slotIndex);
            if (!slot.hasItem() || player.level().isClientSide()) return ItemStack.EMPTY;
            StorageNetwork network = network();
            ItemStack rest = network == null ? slot.getItem().copy() : network.insertStack(slot.getItem());
            if (!rest.isEmpty()) moveItemStackTo(rest, playerSlotStart(), playerSlotStart() + 36, false);
            slot.set(rest);
            markDirty();
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, slotIndex);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != resultSlots && super.canTakeItemForPickAll(carried, target);
    }

    /** Result slot that tops the grid back up from the network after crafting. */
    private class RefillResultSlot extends ResultSlot {
        RefillResultSlot(Player player, CraftingContainer craftSlots, ResultContainer container, int id, int x, int y) {
            super(player, craftSlots, container, id, x, y);
        }

        @Override
        public void onTake(Player player, ItemStack carried) {
            ItemStack[] before = new ItemStack[craftSlots.getContainerSize()];
            for (int i = 0; i < before.length; i++) before[i] = craftSlots.getItem(i).copy();
            super.onTake(player, carried);
            if (player.level().isClientSide()) return;
            StorageNetwork network = network();
            if (network == null) return;
            for (int i = 0; i < before.length; i++) {
                if (before[i].isEmpty() || !craftSlots.getItem(i).isEmpty()) continue;
                ItemStack refill = network.extractStack(ItemResource.of(before[i]), 1);
                if (!refill.isEmpty()) craftSlots.setItem(i, refill);
            }
            markDirty();
        }
    }
}
