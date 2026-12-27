package dev.ironvault.compat.mekanism;

import dev.ironvault.storage.ChemicalHandler;
import dev.ironvault.storage.ChemicalResource;
import dev.ironvault.storage.Chemicals;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jspecify.annotations.Nullable;

/**
 * The Mekanism side of {@link Chemicals}: only loaded with Mekanism installed. It uses Mekanism's API package and
 * looks its chemical capability up by name, so nothing here reaches into Mekanism's internals.
 */
public final class MekanismChemicals implements Chemicals.Bridge {
    private static final Identifier CAPABILITY = Identifier.fromNamespaceAndPath("mekanism", "chemical_handler");
    public static final BlockCapability<IChemicalHandler, @Nullable Direction> BLOCK = BlockCapability.createSided(CAPABILITY, IChemicalHandler.class);
    public static final ItemCapability<IChemicalHandler, @Nullable Void> ITEM = ItemCapability.createVoid(CAPABILITY, IChemicalHandler.class);

    private MekanismChemicals() {
    }

    public static void install() {
        Chemicals.install(new MekanismChemicals());
    }

    public static Chemical chemical(ChemicalResource resource) {
        return MekanismAPI.CHEMICAL_REGISTRY.getValue(resource.id());
    }

    public static ChemicalResource resource(ChemicalStack stack) {
        if (stack.isEmpty()) return ChemicalResource.EMPTY;
        return stack.getChemicalHolder().unwrapKey().map(k -> ChemicalResource.of(k.identifier())).orElse(ChemicalResource.EMPTY);
    }

    public static ChemicalStack stack(ChemicalResource resource, long amount) {
        if (resource.isEmpty() || amount <= 0) return ChemicalStack.EMPTY;
        return MekanismAPI.CHEMICAL_REGISTRY.get(resource.id()).map(h -> new ChemicalStack(h, amount)).orElse(ChemicalStack.EMPTY);
    }

    @Override
    public Component name(ChemicalResource chemical) {
        return MekanismAPI.CHEMICAL_REGISTRY.get(chemical.id()).map(h -> h.value().getTextComponent())
                .orElseGet(() -> Component.literal(chemical.id().toString()));
    }

    @Override
    public boolean inTag(ChemicalResource chemical, Identifier tag) {
        TagKey<Chemical> key = TagKey.create(MekanismAPI.CHEMICAL_REGISTRY_NAME, tag);
        return MekanismAPI.CHEMICAL_REGISTRY.get(chemical.id()).map(h -> h.is(key)).orElse(false);
    }

    @Override
    public @Nullable ChemicalHandler block(Level level, BlockPos pos, @Nullable Direction side) {
        IChemicalHandler handler = level.getCapability(BLOCK, pos, side);
        return handler == null ? null : new Wrapped(handler);
    }

    @Override
    public @Nullable ChemicalHandler item(ItemStack stack) {
        IChemicalHandler handler = stack.getCapability(ITEM);
        return handler == null ? null : new Wrapped(handler);
    }

    /** A Mekanism chemical handler seen as Iron Vault's. */
    record Wrapped(IChemicalHandler handler) implements ChemicalHandler {
        @Override
        public int tanks() {
            return handler.getChemicalTanks();
        }

        @Override
        public ChemicalResource resource(int tank) {
            return MekanismChemicals.resource(handler.getChemicalInTank(tank));
        }

        @Override
        public long amount(int tank) {
            return handler.getChemicalInTank(tank).getAmount();
        }

        @Override
        public long insert(ChemicalResource chemical, long amount, boolean simulate) {
            ChemicalStack offer = stack(chemical, amount);
            if (offer.isEmpty()) return 0;
            ChemicalStack left = handler.insertChemical(offer, Action.get(!simulate));
            return amount - left.getAmount();
        }

        @Override
        public long extract(ChemicalResource chemical, long amount, boolean simulate) {
            ChemicalStack want = stack(chemical, amount);
            if (want.isEmpty()) return 0;
            ChemicalStack got = handler.extractChemical(want, Action.get(!simulate));
            return got.isEmpty() || !MekanismChemicals.resource(got).equals(chemical) ? 0 : got.getAmount();
        }
    }
}
