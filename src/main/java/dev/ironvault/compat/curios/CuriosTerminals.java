package dev.ironvault.compat.curios;

import dev.ironvault.item.TerminalSlot;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Wireless terminals in Curios slots (Iron Vault's "terminal" slot, or any other slot a pack lets them into). Only
 * {@link #loaded()} may be called without Curios installed: the rest touches Curios' classes.
 */
public final class CuriosTerminals {
    private static @Nullable Boolean loaded;

    private CuriosTerminals() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            ModList list = ModList.get();
            loaded = list != null && list.isLoaded("curios");
        }
        return loaded;
    }

    /** The first Curios slot holding a stack that passes {@code test}, or null. */
    public static @Nullable TerminalSlot find(Player player, Predicate<ItemStack> test) {
        ICuriosItemHandler curios = CuriosApi.getCuriosInventoryOrNull(player);
        if (curios == null) return null;
        return curios.findFirstCurio(test).map(result -> {
            SlotContext context = result.slotContext();
            return (TerminalSlot) new CurioSlot(context.identifier(), context.index());
        }).orElse(null);
    }

    /** One Curios slot: its type (such as "terminal") and its place among that type's slots. */
    public record CurioSlot(String type, int index) implements TerminalSlot {
        @Override
        public ItemStack stack(Player player) {
            ICuriosItemHandler curios = CuriosApi.getCuriosInventoryOrNull(player);
            if (curios == null) return ItemStack.EMPTY;
            return curios.getStacksHandler(type)
                    .map(handler -> index < handler.getSlots() ? handler.getStacks().getStackInSlot(index) : ItemStack.EMPTY)
                    .orElse(ItemStack.EMPTY);
        }
    }
}
