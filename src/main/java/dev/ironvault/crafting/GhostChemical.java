package dev.ironvault.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.ChemicalResource;
import dev.ironvault.storage.Chemicals;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * An amount of a Mekanism chemical in a ghost slot (a pattern's grid, a filter, an Interface entry), the way
 * {@link GhostFluid} stands for a fluid: a hidden marker item ({@link Marker}) carrying this component.
 */
public record GhostChemical(ChemicalResource chemical, int amount) {
    public static final Codec<GhostChemical> CODEC = RecordCodecBuilder.create(i -> i.group(
            ChemicalResource.CODEC.fieldOf("chemical").forGetter(GhostChemical::chemical),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(GhostChemical::amount)
    ).apply(i, GhostChemical::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GhostChemical> STREAM_CODEC = StreamCodec.composite(
            ChemicalResource.STREAM_CODEC, GhostChemical::chemical,
            ByteBufCodecs.VAR_INT, GhostChemical::amount,
            GhostChemical::new);

    public static ItemStack stack(ChemicalResource chemical, int amount) {
        if (chemical.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(ModItems.CHEMICAL_GHOST.get());
        stack.set(ModComponents.GHOST_CHEMICAL.get(), new GhostChemical(chemical, Math.min(amount, GhostFluid.MAX_AMOUNT)));
        return stack;
    }

    public static boolean isChemical(ItemStack stack) {
        return stack.has(ModComponents.GHOST_CHEMICAL.get());
    }

    /** The chemical a ghost stack lists, or empty. */
    public static ChemicalResource resource(ItemStack stack) {
        GhostChemical ghost = stack.get(ModComponents.GHOST_CHEMICAL.get());
        return ghost == null ? ChemicalResource.EMPTY : ghost.chemical;
    }

    public static int amount(ItemStack stack) {
        GhostChemical ghost = stack.get(ModComponents.GHOST_CHEMICAL.get());
        return ghost == null ? 0 : ghost.amount;
    }

    /** The chemical in a Mekanism tank item, as a ghost of one bucket; empty when it holds none. */
    public static ItemStack fromContainer(ItemStack carried) {
        ChemicalResource contained = Chemicals.contained(carried);
        return contained.isEmpty() ? ItemStack.EMPTY : stack(contained, 1000);
    }

    /** The marker item: named after its chemical, with the amount underneath. Never in the creative tab or JEI. */
    public static class Marker extends Item {
        public Marker(Properties properties) {
            super(properties);
        }

        @Override
        public Component getName(ItemStack stack) {
            GhostChemical ghost = stack.get(ModComponents.GHOST_CHEMICAL.get());
            return ghost == null ? super.getName(stack) : ghost.chemical.name();
        }

        @Override
        @SuppressWarnings("deprecation")
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            GhostChemical ghost = stack.get(ModComponents.GHOST_CHEMICAL.get());
            if (ghost != null) builder.accept(Component.literal(Resources.fluidAmount(ghost.amount)).withStyle(ChatFormatting.GRAY));
        }
    }
}
