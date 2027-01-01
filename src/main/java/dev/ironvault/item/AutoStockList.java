package dev.ironvault.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * What a wireless terminal's Auto-stock Card keeps in the player's inventory: up to {@link #SIZE} items, each with the
 * amount to keep, and whether it also sends what's over those amounts to the network. Kept on the terminal.
 */
public record AutoStockList(ItemContainerContents items, List<Integer> amounts, boolean returnExtras) {
    public static final int SIZE = 18;
    /** The most of one item it keeps: a whole inventory of full stacks. */
    public static final int MAX_AMOUNT = 36 * 64;
    public static final AutoStockList EMPTY = new AutoStockList(ItemContainerContents.EMPTY, List.of(), false);

    public static final Codec<AutoStockList> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemContainerContents.CODEC.optionalFieldOf("items", ItemContainerContents.EMPTY).forGetter(AutoStockList::items),
            Codec.INT.listOf().optionalFieldOf("amounts", List.of()).forGetter(AutoStockList::amounts),
            Codec.BOOL.optionalFieldOf("return_extras", false).forGetter(AutoStockList::returnExtras)
    ).apply(i, AutoStockList::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, AutoStockList> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, AutoStockList::items,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), AutoStockList::amounts,
            ByteBufCodecs.BOOL, AutoStockList::returnExtras,
            AutoStockList::new);

    public AutoStockList {
        amounts = List.copyOf(amounts);
    }

    /** The item in entry {@code i} (one of it), or empty. */
    public ItemStack item(int i) {
        return i >= 0 && i < SIZE ? itemList().get(i) : ItemStack.EMPTY;
    }

    /** Every entry's item, {@link #SIZE} of them (empty where there's none). */
    public List<ItemStack> itemList() {
        net.minecraft.core.NonNullList<ItemStack> list = net.minecraft.core.NonNullList.withSize(SIZE, ItemStack.EMPTY);
        items.copyInto(list);
        return list;
    }

    /** How many of entry {@code i}'s item to keep (0 where there's no item). */
    public int amount(int i) {
        return i >= 0 && i < amounts.size() ? amounts.get(i) : 0;
    }

    public boolean isEmpty() {
        for (ItemStack stack : itemList()) if (!stack.isEmpty()) return false;
        return true;
    }

    /** A list from every entry's item and amount. */
    public static AutoStockList of(List<ItemStack> items, int[] amounts, boolean returnExtras) {
        List<ItemStack> copies = new ArrayList<>(SIZE);
        List<Integer> kept = new ArrayList<>(SIZE);
        for (int k = 0; k < SIZE; k++) {
            ItemStack stack = k < items.size() ? items.get(k) : ItemStack.EMPTY;
            copies.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            kept.add(stack.isEmpty() || k >= amounts.length ? 0 : Math.clamp(amounts[k], 0, MAX_AMOUNT));
        }
        return new AutoStockList(ItemContainerContents.fromItems(copies), kept, returnExtras);
    }
}
